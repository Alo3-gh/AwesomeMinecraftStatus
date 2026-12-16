package com.awesomestatus.http;

import com.awesomestatus.service.DurationFormat;
import com.awesomestatus.service.PlaytimeService;
import com.awesomestatus.service.ServerAccessor;
import com.awesomestatus.service.SessionTracker;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

/**
 * {@code GET /online} — online players (with session) and offline players (totals only).
 */
public final class OnlineHandler implements HttpHandler {
	private final ServerAccessor serverAccessor;
	private final PlaytimeService playtimeService;
	private final SessionTracker sessionTracker;

	public OnlineHandler(ServerAccessor serverAccessor, PlaytimeService playtimeService, SessionTracker sessionTracker) {
		this.serverAccessor = serverAccessor;
		this.playtimeService = playtimeService;
		this.sessionTracker = sessionTracker;
	}

	@Override
	public void handle(HttpExchange exchange) throws IOException {
		if (!HttpResponses.isGet(exchange)) {
			HttpResponses.sendError(exchange, 405, "method_not_allowed", "Use GET");
			return;
		}

		if (serverAccessor.getServer().isEmpty()) {
			HttpResponses.sendError(exchange, 503, "server_unavailable", "Minecraft server is not ready");
			return;
		}

		try {
			JsonObject body = serverAccessor.runOnServer(server -> {
				List<ServerPlayer> players = server.getPlayerList().getPlayers();
				Set<UUID> onlineUuids = new HashSet<>();
				JsonArray onlineList = new JsonArray();
				for (ServerPlayer player : players) {
					UUID uuid = player.getUUID();
					onlineUuids.add(uuid);
					OptionalLong session = sessionTracker.sessionSeconds(uuid);
					onlineList.add(onlinePlayerEntry(
							uuid,
							player.getGameProfile().getName(),
							playtimeService.getOnlinePlaytimeTicks(player),
							session));
				}

				JsonArray offlineList = new JsonArray();
				for (PlaytimeService.OfflinePlayerInfo offline : playtimeService.listOfflinePlayers(server, onlineUuids)) {
					offlineList.add(offlinePlayerEntry(offline.uuid(), offline.name(), offline.playtimeTicks()));
				}

				return playersPayload(players.size(), server.getMaxPlayers(), offlineList.size(), onlineList, offlineList);
			});
			HttpResponses.sendJson(exchange, 200, body);
		} catch (Exception e) {
			HttpResponses.sendError(exchange, 500, "internal_error", e.getMessage() == null ? "Unknown error" : e.getMessage());
		}
	}

	/** Online player JSON including current session length. */
	static JsonObject onlinePlayerEntry(UUID uuid, String name, long playtimeTicks, OptionalLong sessionSeconds) {
		JsonObject entry = new JsonObject();
		entry.addProperty("uuid", uuid.toString());
		entry.addProperty("name", name);
		entry.addProperty("playtime_ticks", playtimeTicks);
		entry.addProperty("playtime_seconds", playtimeTicks / 20L);
		if (sessionSeconds.isPresent()) {
			long seconds = sessionSeconds.getAsLong();
			entry.addProperty("session_seconds", seconds);
			entry.addProperty("session_formatted", DurationFormat.formatSeconds(seconds));
		} else {
			entry.add("session_seconds", JsonNull.INSTANCE);
			entry.add("session_formatted", JsonNull.INSTANCE);
		}
		return entry;
	}

	/** Offline player JSON without session fields. */
	static JsonObject offlinePlayerEntry(UUID uuid, String name, long playtimeTicks) {
		JsonObject entry = new JsonObject();
		entry.addProperty("uuid", uuid.toString());
		if (name != null) {
			entry.addProperty("name", name);
		} else {
			entry.add("name", JsonNull.INSTANCE);
		}
		entry.addProperty("playtime_ticks", playtimeTicks);
		entry.addProperty("playtime_seconds", playtimeTicks / 20L);
		return entry;
	}

	/** Top-level /online payload. */
	static JsonObject playersPayload(int online, int max, int offline, JsonArray players, JsonArray offlinePlayers) {
		JsonObject root = new JsonObject();
		root.addProperty("online", online);
		root.addProperty("max", max);
		root.addProperty("offline", offline);
		root.add("players", players);
		root.add("offline_players", offlinePlayers);
		return root;
	}
}
