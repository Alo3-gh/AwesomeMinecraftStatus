package com.awesomestatus.service;

import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpdateCheckerTest {

	@Test
	void parseLatestReleaseJson_readsTagAndUrl() {
		String json = """
				{
				  "tag_name": "v1.2.0",
				  "html_url": "https://github.com/XXanderWP/AwesomeMinecraftStatusFabric/releases/tag/v1.2.0",
				  "draft": false,
				  "prerelease": false
				}
				""";
		Optional<UpdateChecker.UpdateInfo> info = UpdateChecker.parseLatestReleaseJson(new StringReader(json));
		assertTrue(info.isPresent());
		assertEquals("1.2.0", info.get().version());
		assertEquals(
				"https://github.com/XXanderWP/AwesomeMinecraftStatusFabric/releases/tag/v1.2.0",
				info.get().htmlUrl()
		);
	}

	@Test
	void parseLatestReleaseJson_skipsDraftAndPrerelease() {
		assertTrue(UpdateChecker.parseLatestReleaseJson(new StringReader("""
				{"tag_name":"v9.0.0","draft":true,"prerelease":false}
				""")).isEmpty());
		assertTrue(UpdateChecker.parseLatestReleaseJson(new StringReader("""
				{"tag_name":"v9.0.0","draft":false,"prerelease":true}
				""")).isEmpty());
	}

	@Test
	void checkNow_detectsNewerReleaseViaMockApi() throws Exception {
		String body = """
				{
				  "tag_name": "v9.9.9",
				  "html_url": "https://example.com/release",
				  "draft": false,
				  "prerelease": false
				}
				""";
		try (LocalJsonServer server = LocalJsonServer.start(body)) {
			UpdateChecker checker = new UpdateChecker("1.0.0", server.url());
			Optional<UpdateChecker.UpdateInfo> update = checker.checkNow();
			assertTrue(update.isPresent());
			assertEquals("9.9.9", update.get().version());
			assertEquals("https://example.com/release", update.get().htmlUrl());
			assertTrue(checker.latestUpdate().isPresent());
		}
	}

	@Test
	void checkNow_ignoresSameOrOlderRelease() throws Exception {
		String body = """
				{
				  "tag_name": "v1.0.0",
				  "html_url": "https://example.com/release",
				  "draft": false,
				  "prerelease": false
				}
				""";
		try (LocalJsonServer server = LocalJsonServer.start(body)) {
			UpdateChecker checker = new UpdateChecker("1.0.0", server.url());
			assertTrue(checker.checkNow().isEmpty());
			assertTrue(checker.latestUpdate().isEmpty());
		}
	}

	/** Minimal JDK HTTP server returning a fixed JSON body. */
	private static final class LocalJsonServer implements AutoCloseable {
		private final com.sun.net.httpserver.HttpServer httpServer;

		private LocalJsonServer(com.sun.net.httpserver.HttpServer httpServer) {
			this.httpServer = httpServer;
		}

		static LocalJsonServer start(String body) throws Exception {
			com.sun.net.httpserver.HttpServer server =
					com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
			byte[] bytes = body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
			server.createContext("/", exchange -> {
				exchange.getResponseHeaders().add("Content-Type", "application/json");
				exchange.sendResponseHeaders(200, bytes.length);
				exchange.getResponseBody().write(bytes);
				exchange.close();
			});
			server.start();
			return new LocalJsonServer(server);
		}

		String url() {
			return "http://127.0.0.1:" + httpServer.getAddress().getPort() + "/";
		}

		@Override
		public void close() {
			httpServer.stop(0);
		}
	}
}
