package com.awesomestatus.http;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HttpResponsesTest {

	HttpServer httpServer;
	HttpClient client;
	int port;

	@BeforeEach
	void start() throws IOException {
		httpServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		httpServer.setExecutor(Executors.newCachedThreadPool());
		httpServer.start();
		port = httpServer.getAddress().getPort();
		client = HttpClient.newHttpClient();
	}

	@AfterEach
	void stop() {
		if (httpServer != null) {
			httpServer.stop(0);
		}
	}

	@Test
	void queryParams_parsesMultipleValuesAndDecodes() throws Exception {
		AtomicReference<Map<String, String>> captured = new AtomicReference<>();
		httpServer.createContext("/q", exchange -> {
			captured.set(HttpResponses.queryParams(exchange));
			HttpResponses.sendJson(exchange, 200, Map.of("ok", true));
		});

		client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/q?uid=a%2Fb&name=John+Doe"))
				.GET().build(), HttpResponse.BodyHandlers.ofString());

		assertEquals("a/b", captured.get().get("uid"));
		assertEquals("John Doe", captured.get().get("name"));
	}

	@Test
	void queryParams_emptyOrBlank_returnsEmptyMap() throws Exception {
		AtomicReference<Map<String, String>> captured = new AtomicReference<>();
		httpServer.createContext("/empty", exchange -> {
			captured.set(HttpResponses.queryParams(exchange));
			HttpResponses.sendJson(exchange, 200, Map.of());
		});

		client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/empty"))
				.GET().build(), HttpResponse.BodyHandlers.ofString());
		assertTrue(captured.get().isEmpty());
	}

	@Test
	void queryParams_skipsMalformedSegments() {
		var exchange = mock(com.sun.net.httpserver.HttpExchange.class);
		URI uri = mock(URI.class);
		when(exchange.getRequestURI()).thenReturn(uri);
		when(uri.getRawQuery()).thenReturn("alone&=bad&ok=1&x=");

		Map<String, String> params = HttpResponses.queryParams(exchange);

		assertEquals("1", params.get("ok"));
		assertEquals("", params.get("x"));
		assertFalse(params.containsKey("alone"));
	}

	@Test
	void isGet_acceptsGetCaseInsensitive() throws Exception {
		AtomicReference<Boolean> getFlag = new AtomicReference<>();
		AtomicReference<Boolean> postFlag = new AtomicReference<>();
		httpServer.createContext("/m", exchange -> {
			if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
				getFlag.set(HttpResponses.isGet(exchange));
			} else {
				postFlag.set(HttpResponses.isGet(exchange));
			}
			HttpResponses.sendJson(exchange, 200, Map.of());
		});

		client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/m")).GET().build(),
				HttpResponse.BodyHandlers.ofString());
		client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/m"))
						.POST(HttpRequest.BodyPublishers.noBody()).build(),
				HttpResponse.BodyHandlers.ofString());

		assertTrue(getFlag.get());
		assertFalse(postFlag.get());
	}

	@Test
	void sendJson_andSendError_writeExpectedPayloads() throws Exception {
		httpServer.createContext("/json", exchange ->
				HttpResponses.sendJson(exchange, 201, Map.of("ok", true)));
		httpServer.createContext("/err", exchange ->
				HttpResponses.sendError(exchange, 400, "missing_uid", "need uid"));

		HttpResponse<String> json = client.send(
				HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/json")).GET().build(),
				HttpResponse.BodyHandlers.ofString());
		HttpResponse<String> err = client.send(
				HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/err")).GET().build(),
				HttpResponse.BodyHandlers.ofString());

		assertEquals(201, json.statusCode());
		assertTrue(json.body().contains("\"ok\":true"));
		assertEquals("application/json; charset=utf-8", json.headers().firstValue("Content-Type").orElseThrow());
		assertEquals("*", json.headers().firstValue("Access-Control-Allow-Origin").orElseThrow());

		assertEquals(400, err.statusCode());
		assertTrue(err.body().contains("\"error\":\"missing_uid\""));
		assertTrue(err.body().contains("\"message\":\"need uid\""));
	}

	@Test
	void privateConstructor_canBeInvokedForCoverage() throws Exception {
		Constructor<HttpResponses> ctor = HttpResponses.class.getDeclaredConstructor();
		ctor.setAccessible(true);
		ctor.newInstance();
	}
}
