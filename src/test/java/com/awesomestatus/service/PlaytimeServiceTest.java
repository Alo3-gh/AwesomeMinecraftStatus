package com.awesomestatus.service;

import com.mojang.authlib.GameProfile;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.storage.LevelResource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlaytimeServiceTest {

	@TempDir
	Path tempDir;

	@Mock
	MinecraftServer server;

	@Mock
	PlayerList playerList;

	private final PlaytimeService service = new PlaytimeService();
	private final SessionTracker sessions = new SessionTracker();

	@Test
	void playtimeInfo_convertsTicksAndFormatsDuration() {
		UUID uuid = UUID.randomUUID();
		PlaytimeService.PlaytimeInfo info = new PlaytimeService.PlaytimeInfo(
				uuid, "Alex", false, 1_875_680L, true, OptionalLong.empty());

		assertEquals(93_784L, info.playtimeSeconds());
		assertEquals("1d 2h 3m 4s", info.playtimeFormatted());
		assertTrue(info.sessionFormatted().isEmpty());
	}

	@Test
	void playtimeInfo_zeroTicks() {
		PlaytimeService.PlaytimeInfo info = new PlaytimeService.PlaytimeInfo(
				UUID.randomUUID(), null, false, 0L, false, OptionalLong.empty());
		assertEquals(0L, info.playtimeSeconds());
		assertEquals("0d 0h 0m 0s", info.playtimeFormatted());
	}

	@Test
	void readPlaytimeFromStatsFile_readsValidJson() throws Exception {
		UUID uuid = UUID.randomUUID();
		Files.writeString(tempDir.resolve(uuid + ".json"), """
				{
				  "stats": {
				    "minecraft:custom": {
				      "minecraft:play_time": 2400
				    }
				  }
				}
				""", StandardCharsets.UTF_8);
		when(server.getWorldPath(LevelResource.PLAYER_STATS_DIR)).thenReturn(tempDir);

		Optional<Long> ticks = service.readPlaytimeFromStatsFile(server, uuid);

		assertTrue(ticks.isPresent());
		assertEquals(2400L, ticks.get());
	}

	@Test
	void readPlaytimeFromStatsFile_missingFile_returnsEmpty() {
		when(server.getWorldPath(LevelResource.PLAYER_STATS_DIR)).thenReturn(tempDir);
		assertTrue(service.readPlaytimeFromStatsFile(server, UUID.randomUUID()).isEmpty());
	}

	@Test
	void readPlaytimeFromStatsFile_incompleteJson_returnsEmpty() throws Exception {
		UUID uuid = UUID.randomUUID();
		when(server.getWorldPath(LevelResource.PLAYER_STATS_DIR)).thenReturn(tempDir);

		Files.writeString(tempDir.resolve(uuid + ".json"), "{\"no_stats\":true}", StandardCharsets.UTF_8);
		assertTrue(service.readPlaytimeFromStatsFile(server, uuid).isEmpty());

		UUID uuid2 = UUID.randomUUID();
		Files.writeString(tempDir.resolve(uuid2 + ".json"),
				"{\"stats\":{}}", StandardCharsets.UTF_8);
		assertTrue(service.readPlaytimeFromStatsFile(server, uuid2).isEmpty());

		UUID uuid3 = UUID.randomUUID();
		Files.writeString(tempDir.resolve(uuid3 + ".json"),
				"{\"stats\":{\"minecraft:custom\":{}}}", StandardCharsets.UTF_8);
		assertTrue(service.readPlaytimeFromStatsFile(server, uuid3).isEmpty());
	}

	@Test
	void readPlaytimeFromStatsFile_invalidJson_returnsEmpty() throws Exception {
		UUID uuid = UUID.randomUUID();
		Files.writeString(tempDir.resolve(uuid + ".json"), "not-json", StandardCharsets.UTF_8);
		when(server.getWorldPath(LevelResource.PLAYER_STATS_DIR)).thenReturn(tempDir);

		assertTrue(service.readPlaytimeFromStatsFile(server, uuid).isEmpty());
	}

	@Test
	void onlinePlaytime_marksPlayerOnlineWithSession() {
		UUID uuid = UUID.randomUUID();
		PlaytimeService.PlaytimeInfo info = service.onlinePlaytime(uuid, "Steve", 400L, OptionalLong.of(12L));

		assertTrue(info.found());
		assertTrue(info.online());
		assertEquals("Steve", info.name());
		assertEquals(400L, info.playtimeTicks());
		assertEquals(20L, info.playtimeSeconds());
		assertEquals(12L, info.sessionSeconds().getAsLong());
		assertEquals("0d 0h 0m 12s", info.sessionFormatted().orElseThrow());
	}

	@Test
	void resolveOnServerThread_offlineWithStatsFile() throws Exception {
		UUID uuid = UUID.randomUUID();
		when(server.getPlayerList()).thenReturn(playerList);
		when(playerList.getPlayer(uuid)).thenReturn(null);
		when(server.getProfileCache()).thenReturn(null);
		when(server.getWorldPath(LevelResource.PLAYER_STATS_DIR)).thenReturn(tempDir);
		Files.writeString(tempDir.resolve(uuid + ".json"), """
				{"stats":{"minecraft:custom":{"minecraft:play_time":1000}}}
				""", StandardCharsets.UTF_8);

		PlaytimeService.PlaytimeInfo info = service.resolveOnServerThread(server, sessions, uuid);

		assertTrue(info.found());
		assertFalse(info.online());
		assertNull(info.name());
		assertEquals(1000L, info.playtimeTicks());
		assertTrue(info.sessionSeconds().isEmpty());
	}

	@Test
	void resolveOnServerThread_offlineWithCachedName() throws Exception {
		UUID uuid = UUID.randomUUID();
		GameProfileCache cache = mock(GameProfileCache.class);
		when(server.getPlayerList()).thenReturn(playerList);
		when(playerList.getPlayer(uuid)).thenReturn(null);
		when(server.getProfileCache()).thenReturn(cache);
		when(cache.get(uuid)).thenReturn(Optional.of(new GameProfile(uuid, "Cached")));
		when(server.getWorldPath(LevelResource.PLAYER_STATS_DIR)).thenReturn(tempDir);
		Files.writeString(tempDir.resolve(uuid + ".json"), """
				{"stats":{"minecraft:custom":{"minecraft:play_time":20}}}
				""", StandardCharsets.UTF_8);

		PlaytimeService.PlaytimeInfo info = service.resolveOnServerThread(server, sessions, uuid);

		assertEquals("Cached", info.name());
		assertTrue(info.found());
	}

	@Test
	void resolveOnServerThread_notFound() {
		UUID uuid = UUID.randomUUID();
		when(server.getPlayerList()).thenReturn(playerList);
		when(playerList.getPlayer(uuid)).thenReturn(null);
		when(server.getProfileCache()).thenReturn(null);
		when(server.getWorldPath(LevelResource.PLAYER_STATS_DIR)).thenReturn(tempDir);

		PlaytimeService.PlaytimeInfo info = service.resolveOnServerThread(server, sessions, uuid);

		assertFalse(info.found());
		assertEquals(0L, info.playtimeTicks());
	}

	@Test
	void resolve_delegatesThroughServerAccessor() {
		UUID uuid = UUID.randomUUID();
		ServerAccessor accessor = mock(ServerAccessor.class);
		PlaytimeService.PlaytimeInfo expected = new PlaytimeService.PlaytimeInfo(
				uuid, "A", true, 10L, true, OptionalLong.of(3L));
		when(accessor.runOnServer(any())).thenReturn(expected);

		assertEquals(expected, service.resolve(accessor, sessions, uuid));
	}

	@Test
	void listOfflinePlayers_skipsOnlineAndInvalid() throws Exception {
		UUID offline = UUID.randomUUID();
		UUID online = UUID.randomUUID();
		when(server.getWorldPath(LevelResource.PLAYER_STATS_DIR)).thenReturn(tempDir);
		when(server.getProfileCache()).thenReturn(null);
		Files.writeString(tempDir.resolve(offline + ".json"), """
				{"stats":{"minecraft:custom":{"minecraft:play_time":80}}}
				""", StandardCharsets.UTF_8);
		Files.writeString(tempDir.resolve(online + ".json"), """
				{"stats":{"minecraft:custom":{"minecraft:play_time":80}}}
				""", StandardCharsets.UTF_8);
		Files.writeString(tempDir.resolve("not-a-uuid.json"), """
				{"stats":{"minecraft:custom":{"minecraft:play_time":80}}}
				""", StandardCharsets.UTF_8);

		List<PlaytimeService.OfflinePlayerInfo> offlinePlayers =
				service.listOfflinePlayers(server, Set.of(online));

		assertEquals(1, offlinePlayers.size());
		assertEquals(offline, offlinePlayers.get(0).uuid());
		assertEquals(4L, offlinePlayers.get(0).playtimeSeconds());
	}
}
