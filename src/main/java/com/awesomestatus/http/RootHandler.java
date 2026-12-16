package com.awesomestatus.http;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;

/**
 * {@code GET /} — short API index.
 */
public final class RootHandler implements HttpHandler {
	@Override
	public void handle(HttpExchange exchange) throws IOException {
		if (!HttpResponses.isGet(exchange)) {
			HttpResponses.sendError(exchange, 405, "method_not_allowed", "Use GET");
			return;
		}

		JsonObject body = new JsonObject();
		body.addProperty("mod", "awesome_minecraft_status");
		body.addProperty("version", "1.1.0");
		body.addProperty("docs", "See README.md / skills/API.md");

		JsonObject endpoints = new JsonObject();
		endpoints.addProperty("health", "GET /health");
		endpoints.addProperty("online", "GET /online");
		endpoints.addProperty("playtime", "GET /playtime?uid=<uuid>");
		body.add("endpoints", endpoints);

		HttpResponses.sendJson(exchange, 200, body);
	}
}
