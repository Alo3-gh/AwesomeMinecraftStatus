package com.awesomestatus.http;

import com.awesomestatus.service.PlaytimeService;
import com.awesomestatus.service.ServerAccessor;
import com.awesomestatus.service.SessionTracker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StatusHttpServerTest {

	@Mock
	ServerAccessor serverAccessor;

	@Test
	void startStop_exposesHealthAndRoot() throws Exception {
		int port;
		try (ServerSocket socket = new ServerSocket(0)) {
			port = socket.getLocalPort();
		}

		StatusHttpServer server = new StatusHttpServer(
				port, serverAccessor, new PlaytimeService(), new SessionTracker());
		assertEquals(port, server.getPort());

		server.start();
		try {
			HttpClient client = HttpClient.newHttpClient();
			HttpResponse<String> health = client.send(
					HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/health")).GET().build(),
					HttpResponse.BodyHandlers.ofString());
			assertEquals(200, health.statusCode());
			assertTrue(health.body().contains("ok"));

			when(serverAccessor.getServer()).thenReturn(Optional.empty());
			HttpResponse<String> online = client.send(
					HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/online")).GET().build(),
					HttpResponse.BodyHandlers.ofString());
			assertEquals(503, online.statusCode());
		} finally {
			server.stop();
			server.stop();
		}
	}
}
