package com.awesomestatus.http;

import com.awesomestatus.service.PlaytimeService;
import com.awesomestatus.service.ServerAccessor;
import com.awesomestatus.service.SessionTracker;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

/**
 * {@code GET /playtime?uid=<uuid>} — total playtime and current session (if online).
 */
public final class PlaytimeHandler implements HttpHandler {
	private final ServerAccessor serverAccessor;
	private final PlaytimeService playtimeService;
	private final SessionTracker sessionTracker;

	public PlaytimeHandler(ServerAccessor serverAccessor, PlaytimeService playtimeService, SessionTracker sessionTracker) {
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

		Map<String, String> params = HttpResponses.queryParams(exchange);
		String uid = params.get("uid");
		if (uid == null || uid.isBlank()) {
			HttpResponses.sendError(exchange, 400, "missing_uid", "Query parameter 'uid' (player UUID) is required");
			return;
		}

		UUID uuid;
		try {
			uuid = UUID.fromString(uid.trim());
		} catch (IllegalArgumentException e) {
			HttpResponses.sendError(exchange, 400, "invalid_uid", "Parameter 'uid' must be a valid UUID");
			return;
		}

		try {
			PlaytimeService.PlaytimeInfo info = playtimeService.resolve(serverAccessor, sessionTracker, uuid);
			if (!info.found()) {
				HttpResponses.sendError(exchange, 404, "player_not_found",
						"No playtime data found for UUID " + uuid);
				return;
			}

			JsonObject body = toJson(info);
			HttpResponses.sendJson(exchange, 200, body);
		} catch (Exception e) {
			HttpResponses.sendError(exchange, 500, "internal_error", e.getMessage() == null ? "Unknown error" : e.getMessage());
		}
	}

	/** Builds playtime response JSON (package-visible for unit tests). */
	static JsonObject toJson(PlaytimeService.PlaytimeInfo info) {
		JsonObject body = new JsonObject();
		body.addProperty("uuid", info.uuid().toString());
		if (info.name() != null) {
			body.addProperty("name", info.name());
		} else {
			body.add("name", JsonNull.INSTANCE);
		}
		body.addProperty("online", info.online());
		body.addProperty("playtime_ticks", info.playtimeTicks());
		body.addProperty("playtime_seconds", info.playtimeSeconds());
		body.addProperty("playtime_formatted", info.playtimeFormatted());
		if (info.sessionSeconds().isPresent()) {
			body.addProperty("session_seconds", info.sessionSeconds().getAsLong());
			body.addProperty("session_formatted", info.sessionFormatted().orElseThrow());
		} else {
			body.add("session_seconds", JsonNull.INSTANCE);
			body.add("session_formatted", JsonNull.INSTANCE);
		}
		return body;
	}
}
