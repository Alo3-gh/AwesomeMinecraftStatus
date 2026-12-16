package com.awesomestatus.service;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

/**
 * Resolves total playtime (vanilla {@code minecraft:play_time} in ticks).
 * Online players use live stats; offline players are read from world stats JSON.
 */
public final class PlaytimeService {
	private static final String STATS_CUSTOM = "minecraft:custom";
	private static final String STAT_PLAY_TIME = "minecraft:play_time";

	/**
	 * Playtime result for a UUID lookup.
	 *
	 * @param uuid            player UUID
	 * @param name            last known / current name, may be null if unknown
	 * @param online          whether the player is currently connected
	 * @param playtimeTicks   total play ticks (20 ticks = 1 second)
	 * @param found           whether any playtime data was found
	 * @param sessionSeconds  current session length in seconds if online and tracked, else empty
	 */
	public record PlaytimeInfo(
			UUID uuid,
			String name,
			boolean online,
			long playtimeTicks,
			boolean found,
			OptionalLong sessionSeconds
	) {
		public long playtimeSeconds() {
			return playtimeTicks / 20L;
		}

		public String playtimeFormatted() {
			return DurationFormat.formatSeconds(playtimeSeconds());
		}

		public Optional<String> sessionFormatted() {
			if (sessionSeconds.isEmpty()) {
				return Optional.empty();
			}
			return Optional.of(DurationFormat.formatSeconds(sessionSeconds.getAsLong()));
		}
	}

	/** Offline player summary without session fields. */
	public record OfflinePlayerInfo(UUID uuid, String name, long playtimeTicks) {
		public long playtimeSeconds() {
			return playtimeTicks / 20L;
		}
	}

	/**
	 * Returns live playtime ticks for an online player.
	 */
	public long getOnlinePlaytimeTicks(ServerPlayer player) {
		return player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME));
	}

	/**
	 * Looks up playtime for a UUID using the live server when possible.
	 */
	public PlaytimeInfo resolve(ServerAccessor accessor, SessionTracker sessions, UUID uuid) {
		return accessor.runOnServer(server -> resolveOnServerThread(server, sessions, uuid));
	}

	PlaytimeInfo resolveOnServerThread(MinecraftServer server, SessionTracker sessions, UUID uuid) {
		ServerPlayer online = server.getPlayerList().getPlayer(uuid);
		if (online != null) {
			return onlinePlaytime(
					uuid,
					online.getGameProfile().getName(),
					getOnlinePlaytimeTicks(online),
					sessions.sessionSeconds(uuid));
		}

		String cachedName = Optional.ofNullable(server.getProfileCache())
				.flatMap(cache -> cache.get(uuid))
				.map(profile -> profile.getName())
				.orElse(null);

		Optional<Long> ticksFromDisk = readPlaytimeFromStatsFile(server, uuid);
		if (ticksFromDisk.isPresent()) {
			return new PlaytimeInfo(uuid, cachedName, false, ticksFromDisk.get(), true, OptionalLong.empty());
		}

		return new PlaytimeInfo(uuid, cachedName, false, 0L, false, OptionalLong.empty());
	}

	/** Creates an online playtime result (package-visible for unit tests). */
	PlaytimeInfo onlinePlaytime(UUID uuid, String name, long ticks, OptionalLong sessionSeconds) {
		return new PlaytimeInfo(uuid, name, true, ticks, true, sessionSeconds);
	}

	/**
	 * Lists known offline players from {@code <world>/stats/*.json}, excluding online UUIDs.
	 */
	public List<OfflinePlayerInfo> listOfflinePlayers(MinecraftServer server, Set<UUID> onlineUuids) {
		Path statsDir = server.getWorldPath(LevelResource.PLAYER_STATS_DIR);
		if (!Files.isDirectory(statsDir)) {
			return List.of();
		}

		List<OfflinePlayerInfo> result = new ArrayList<>();
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(statsDir, "*.json")) {
			for (Path statsFile : stream) {
				String fileName = statsFile.getFileName().toString();
				String idPart = fileName.substring(0, fileName.length() - ".json".length());
				UUID uuid;
				try {
					uuid = UUID.fromString(idPart);
				} catch (IllegalArgumentException e) {
					continue;
				}
				if (onlineUuids.contains(uuid)) {
					continue;
				}
				Optional<Long> ticks = readPlaytimeFromStatsFile(server, uuid);
				if (ticks.isEmpty()) {
					continue;
				}
				String name = Optional.ofNullable(server.getProfileCache())
						.flatMap(cache -> cache.get(uuid))
						.map(profile -> profile.getName())
						.orElse(null);
				result.add(new OfflinePlayerInfo(uuid, name, ticks.get()));
			}
		} catch (IOException e) {
			return List.of();
		}
		return result;
	}

	/**
	 * Reads {@code minecraft:play_time} from {@code <world>/stats/<uuid>.json}.
	 */
	public Optional<Long> readPlaytimeFromStatsFile(MinecraftServer server, UUID uuid) {
		Path statsDir = server.getWorldPath(LevelResource.PLAYER_STATS_DIR);
		Path statsFile = statsDir.resolve(uuid.toString() + ".json");
		if (!Files.isRegularFile(statsFile)) {
			return Optional.empty();
		}

		try (Reader reader = Files.newBufferedReader(statsFile, StandardCharsets.UTF_8)) {
			JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
			if (!root.has("stats")) {
				return Optional.empty();
			}
			JsonObject stats = root.getAsJsonObject("stats");
			if (!stats.has(STATS_CUSTOM)) {
				return Optional.empty();
			}
			JsonObject custom = stats.getAsJsonObject(STATS_CUSTOM);
			if (!custom.has(STAT_PLAY_TIME)) {
				return Optional.empty();
			}
			return Optional.of(custom.get(STAT_PLAY_TIME).getAsLong());
		} catch (IOException | RuntimeException e) {
			return Optional.empty();
		}
	}
}
