package com.awesomestatus.service;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionTrackerTest {

	@Test
	void tracksSessionSecondsFromJoin() {
		AtomicLong clock = new AtomicLong(1_000_000L);
		SessionTracker tracker = new SessionTracker(clock::get);
		UUID uuid = UUID.randomUUID();

		tracker.onJoin(uuid);
		clock.addAndGet(65_000L);

		assertTrue(tracker.sessionSeconds(uuid).isPresent());
		assertEquals(65L, tracker.sessionSeconds(uuid).getAsLong());

		tracker.onLeave(uuid);
		assertTrue(tracker.sessionSeconds(uuid).isEmpty());
		assertFalse(tracker.isTracked(uuid));
	}

	@Test
	void clearRemovesAllSessions() {
		AtomicLong clock = new AtomicLong(0L);
		SessionTracker tracker = new SessionTracker(clock::get);
		UUID uuid = UUID.randomUUID();
		tracker.onJoin(uuid);
		tracker.clear();
		assertTrue(tracker.sessionSeconds(uuid).isEmpty());
	}
}
