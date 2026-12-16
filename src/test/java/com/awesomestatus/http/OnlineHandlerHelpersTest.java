package com.awesomestatus.http;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.util.OptionalLong;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OnlineHandlerHelpersTest {

	@Test
	void onlinePlayerEntry_includesSessionWhenPresent() {
		UUID uuid = UUID.randomUUID();
		JsonObject entry = OnlineHandler.onlinePlayerEntry(uuid, "Alex", 200L, OptionalLong.of(125L));

		assertEquals(uuid.toString(), entry.get("uuid").getAsString());
		assertEquals("Alex", entry.get("name").getAsString());
		assertEquals(200L, entry.get("playtime_ticks").getAsLong());
		assertEquals(10L, entry.get("playtime_seconds").getAsLong());
		assertEquals(125L, entry.get("session_seconds").getAsLong());
		assertEquals("0d 0h 2m 5s", entry.get("session_formatted").getAsString());
	}

	@Test
	void onlinePlayerEntry_nullSessionWhenMissing() {
		JsonObject entry = OnlineHandler.onlinePlayerEntry(UUID.randomUUID(), "Bob", 20L, OptionalLong.empty());
		assertTrue(entry.get("session_seconds").isJsonNull());
		assertTrue(entry.get("session_formatted").isJsonNull());
	}

	@Test
	void offlinePlayerEntry_hasNoSessionFields() {
		UUID uuid = UUID.randomUUID();
		JsonObject entry = OnlineHandler.offlinePlayerEntry(uuid, null, 40L);
		assertTrue(entry.get("name").isJsonNull());
		assertEquals(2L, entry.get("playtime_seconds").getAsLong());
		assertTrue(!entry.has("session_seconds"));
	}

	@Test
	void playersPayload_includesOfflineBlock() {
		JsonArray online = new JsonArray();
		online.add(OnlineHandler.onlinePlayerEntry(UUID.randomUUID(), "A", 20L, OptionalLong.of(5L)));
		JsonArray offline = new JsonArray();
		offline.add(OnlineHandler.offlinePlayerEntry(UUID.randomUUID(), "B", 40L));

		JsonObject payload = OnlineHandler.playersPayload(1, 40, 1, online, offline);

		assertEquals(1, payload.get("online").getAsInt());
		assertEquals(40, payload.get("max").getAsInt());
		assertEquals(1, payload.get("offline").getAsInt());
		assertEquals(1, payload.getAsJsonArray("players").size());
		assertEquals(1, payload.getAsJsonArray("offline_players").size());
	}
}
