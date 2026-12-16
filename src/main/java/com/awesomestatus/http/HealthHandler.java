package com.awesomestatus.http;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;

/**
 * {@code GET /health} — liveness probe.
 */
public final class HealthHandler implements HttpHandler {
	@Override
	public void handle(HttpExchange exchange) throws IOException {
		if (!HttpResponses.isGet(exchange)) {
			HttpResponses.sendError(exchange, 405, "method_not_allowed", "Use GET");
			return;
		}

		JsonObject body = new JsonObject();
		body.addProperty("status", "ok");
		HttpResponses.sendJson(exchange, 200, body);
	}
}
