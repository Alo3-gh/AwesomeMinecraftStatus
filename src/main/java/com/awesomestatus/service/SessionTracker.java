package com.awesomestatus.service;

import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.LongSupplier;

/**
 * Tracks wall-clock join times for current online sessions.
 */
public final class SessionTracker {
	private final ConcurrentMap<UUID, Long> joinAtEpochMs = new ConcurrentHashMap<>();
	private final LongSupplier clockMs;

	public SessionTracker() {
		this(System::currentTimeMillis);
	}

	/** Package-visible for unit tests with a fake clock. */
	SessionTracker(LongSupplier clockMs) {
		this.clockMs = clockMs;
	}

	public void onJoin(UUID uuid) {
		joinAtEpochMs.put(uuid, clockMs.getAsLong());
	}

	public void onLeave(UUID uuid) {
		joinAtEpochMs.remove(uuid);
	}

	public void clear() {
		joinAtEpochMs.clear();
	}

	/**
	 * @return session length in whole seconds since last join, empty if not tracked
	 */
	public OptionalLong sessionSeconds(UUID uuid) {
		Long joined = joinAtEpochMs.get(uuid);
		if (joined == null) {
			return OptionalLong.empty();
		}
		long elapsedMs = Math.max(0L, clockMs.getAsLong() - joined);
		return OptionalLong.of(elapsedMs / 1000L);
	}

	public boolean isTracked(UUID uuid) {
		return joinAtEpochMs.containsKey(uuid);
	}
}
