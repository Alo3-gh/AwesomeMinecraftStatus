package com.awesomestatus.http;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Shared HTTP response helpers for JSON APIs.
 */
public final class HttpResponses {
	public static final Gson GSON = new GsonBuilder().disableHtmlEscaping().serializeNulls().create();

	private HttpResponses() {
	}

	public static void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
		byte[] bytes = GSON.toJson(body).getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
		exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
		exchange.sendResponseHeaders(status, bytes.length);
		try (OutputStream os = exchange.getResponseBody()) {
			os.write(bytes);
		}
	}

	public static void sendError(HttpExchange exchange, int status, String error, String message) throws IOException {
		JsonObject body = new JsonObject();
		body.addProperty("error", error);
		body.addProperty("message", message);
		sendJson(exchange, status, body);
	}

	public static Map<String, String> queryParams(HttpExchange exchange) {
		String raw = exchange.getRequestURI().getRawQuery();
		if (raw == null || raw.isBlank()) {
			return Map.of();
		}
		java.util.HashMap<String, String> map = new java.util.HashMap<>();
		for (String part : raw.split("&")) {
			int eq = part.indexOf('=');
			if (eq <= 0) {
				continue;
			}
			String key = java.net.URLDecoder.decode(part.substring(0, eq), StandardCharsets.UTF_8);
			String value = java.net.URLDecoder.decode(part.substring(eq + 1), StandardCharsets.UTF_8);
			map.put(key, value);
		}
		return map;
	}

	public static boolean isGet(HttpExchange exchange) {
		return "GET".equalsIgnoreCase(exchange.getRequestMethod());
	}
}
