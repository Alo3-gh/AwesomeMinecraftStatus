package com.awesomestatus.http;

import com.awesomestatus.service.PlaytimeService;
import com.awesomestatus.service.ServerAccessor;
import com.awesomestatus.service.SessionTracker;
import com.sun.net.httpserver.HttpServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.storage.LevelResource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HttpHandlersIntegrationTest {

	@TempDir
	Path tempDir;

	@Mock
	ServerAccessor serverAccessor;

	@Mock
	MinecraftServer minecraftServer;

	@Mock
	PlayerList playerList;

	PlaytimeService playtimeService;
	SessionTracker sessionTracker;
	HttpServer httpServer;
	HttpClient client;
	int port;

	@BeforeEach
	void startServer() throws IOException {
		playtimeService = spy(new PlaytimeService());
		sessionTracker = new SessionTracker();
		httpServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		httpServer.createContext("/health", new HealthHandler());
		httpServer.createContext("/", new RootHandler());
		httpServer.createContext("/online", new OnlineHandler(serverAccessor, playtimeService, sessionTracker));
		httpServer.createContext("/playtime", new PlaytimeHandler(serverAccessor, playtimeService, sessionTracker));
		httpServer.setExecutor(Executors.newCachedThreadPool());
		httpServer.start();
		port = httpServer.getAddress().getPort();
		client = HttpClient.newHttpClient();
	}

	@AfterEach
	void stopServer() {
		if (httpServer != null) {
			httpServer.stop(0);
		}
	}

	private HttpResponse<String> get(String path) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).GET().build();
		return client.send(request, HttpResponse.BodyHandlers.ofString());
	}

	private HttpResponse<String> post(String path) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
				.POST(HttpRequest.BodyPublishers.noBody())
				.build();
		return client.send(request, HttpResponse.BodyHandlers.ofString());
	}

	@Test
	void health_returnsOk() throws Exception {
		HttpResponse<String> response = get("/health");
		assertEquals(200, response.statusCode());
		assertTrue(response.body().contains("\"status\":\"ok\""));
	}

	@Test
	void health_rejectsPost() throws Exception {
		HttpResponse<String> response = post("/health");
		assertEquals(405, response.statusCode());
		assertTrue(response.body().contains("method_not_allowed"));
	}

	@Test
	void root_returnsEndpointIndex() throws Exception {
		HttpResponse<String> response = get("/");
		assertEquals(200, response.statusCode());
		assertTrue(response.body().contains("awesome_minecraft_status"));
		assertTrue(response.body().contains("/playtime?uid="));
	}

	@Test
	void root_rejectsPost() throws Exception {
		assertEquals(405, post("/").statusCode());
	}

	@Test
	void online_unavailableWhenServerMissing() throws Exception {
		when(serverAccessor.getServer()).thenReturn(Optional.empty());
		HttpResponse<String> response = get("/online");
		assertEquals(503, response.statusCode());
		assertTrue(response.body().contains("server_unavailable"));
	}

	@Test
	void online_rejectsNonGet() throws Exception {
		assertEquals(405, post("/online").statusCode());
	}

	@Test
	void online_returnsEmptyLists() throws Exception {
		when(serverAccessor.getServer()).thenReturn(Optional.of(minecraftServer));
		when(serverAccessor.runOnServer(any())).thenAnswer(invocation -> {
			ServerAccessor.ServerTask<?> task = invocation.getArgument(0);
			return task.run(minecraftServer);
		});
		when(minecraftServer.getPlayerList()).thenReturn(playerList);
		when(minecraftServer.getMaxPlayers()).thenReturn(20);
		when(playerList.getPlayers()).thenReturn(List.of());
		when(minecraftServer.getWorldPath(LevelResource.PLAYER_STATS_DIR)).thenReturn(tempDir);

		HttpResponse<String> response = get("/online");

		assertEquals(200, response.statusCode());
		assertTrue(response.body().contains("\"online\":0"));
		assertTrue(response.body().contains("\"max\":20"));
		assertTrue(response.body().contains("\"offline\":0"));
		assertTrue(response.body().contains("\"players\":[]"));
		assertTrue(response.body().contains("\"offline_players\":[]"));
	}

	@Test
	void online_internalError() throws Exception {
		when(serverAccessor.getServer()).thenReturn(Optional.of(minecraftServer));
		when(serverAccessor.runOnServer(any())).thenThrow(new RuntimeException("boom"));

		HttpResponse<String> response = get("/online");

		assertEquals(500, response.statusCode());
		assertTrue(response.body().contains("internal_error"));
		assertTrue(response.body().contains("boom"));
	}

	@Test
	void playtime_missingUid() throws Exception {
		when(serverAccessor.getServer()).thenReturn(Optional.of(minecraftServer));
		HttpResponse<String> response = get("/playtime");
		assertEquals(400, response.statusCode());
		assertTrue(response.body().contains("missing_uid"));
	}

	@Test
	void playtime_invalidUid() throws Exception {
		when(serverAccessor.getServer()).thenReturn(Optional.of(minecraftServer));
		HttpResponse<String> response = get("/playtime?uid=not-a-uuid");
		assertEquals(400, response.statusCode());
		assertTrue(response.body().contains("invalid_uid"));
	}

	@Test
	void playtime_serverUnavailable() throws Exception {
		when(serverAccessor.getServer()).thenReturn(Optional.empty());
		HttpResponse<String> response = get("/playtime?uid=" + UUID.randomUUID());
		assertEquals(503, response.statusCode());
	}

	@Test
	void playtime_rejectsNonGet() throws Exception {
		assertEquals(405, post("/playtime").statusCode());
	}

	@Test
	void playtime_notFound() throws Exception {
		UUID uuid = UUID.randomUUID();
		when(serverAccessor.getServer()).thenReturn(Optional.of(minecraftServer));
		doReturn(new PlaytimeService.PlaytimeInfo(uuid, null, false, 0L, false, OptionalLong.empty()))
				.when(playtimeService).resolve(serverAccessor, sessionTracker, uuid);

		HttpResponse<String> response = get("/playtime?uid=" + uuid);

		assertEquals(404, response.statusCode());
		assertTrue(response.body().contains("player_not_found"));
	}

	@Test
	void playtime_successWithSession() throws Exception {
		UUID uuid = UUID.randomUUID();
		when(serverAccessor.getServer()).thenReturn(Optional.of(minecraftServer));
		doReturn(new PlaytimeService.PlaytimeInfo(uuid, "Steve", true, 40L, true, OptionalLong.of(90L)))
				.when(playtimeService).resolve(serverAccessor, sessionTracker, uuid);

		HttpResponse<String> response = get("/playtime?uid=" + uuid);

		assertEquals(200, response.statusCode());
		assertTrue(response.body().contains("\"name\":\"Steve\""));
		assertTrue(response.body().contains("\"playtime_ticks\":40"));
		assertTrue(response.body().contains("\"playtime_formatted\":\"0d 0h 0m 2s\""));
		assertTrue(response.body().contains("\"session_seconds\":90"));
		assertTrue(response.body().contains("\"session_formatted\":\"0d 0h 1m 30s\""));
	}

	@Test
	void playtime_successWithNullNameOffline() throws Exception {
		UUID uuid = UUID.randomUUID();
		when(serverAccessor.getServer()).thenReturn(Optional.of(minecraftServer));
		doReturn(new PlaytimeService.PlaytimeInfo(uuid, null, false, 20L, true, OptionalLong.empty()))
				.when(playtimeService).resolve(serverAccessor, sessionTracker, uuid);

		HttpResponse<String> response = get("/playtime?uid=" + uuid);
		String body = response.body();

		org.junit.jupiter.api.Assertions.assertAll(
				() -> assertEquals(200, response.statusCode(), body),
				() -> assertTrue(body.contains(uuid.toString()), body),
				() -> assertTrue(body.contains("\"online\":false"), body),
				() -> assertTrue(body.contains("playtime_ticks"), body),
				() -> assertTrue(body.contains("session_seconds"), body)
		);
	}

	@Test
	void playtime_internalErrorWithNullMessage() throws Exception {
		UUID uuid = UUID.randomUUID();
		when(serverAccessor.getServer()).thenReturn(Optional.of(minecraftServer));
		doThrow(new RuntimeException()).when(playtimeService).resolve(serverAccessor, sessionTracker, uuid);

		HttpResponse<String> response = get("/playtime?uid=" + uuid);

		assertEquals(500, response.statusCode());
		assertTrue(response.body().contains("Unknown error"));
	}

	@Test
	void online_internalErrorWithNullMessage() throws Exception {
		when(serverAccessor.getServer()).thenReturn(Optional.of(minecraftServer));
		when(serverAccessor.runOnServer(any())).thenThrow(new RuntimeException());

		HttpResponse<String> response = get("/online");

		assertEquals(500, response.statusCode());
		assertTrue(response.body().contains("Unknown error"));
	}
}
