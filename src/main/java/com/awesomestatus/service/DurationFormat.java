package com.awesomestatus.service;

/**
 * Formats a duration in whole seconds as {@code Dd Hh Mm Ss}.
 */
public final class DurationFormat {
	private DurationFormat() {
	}

	public static String formatSeconds(long totalSeconds) {
		long safe = Math.max(0L, totalSeconds);
		long days = safe / 86_400L;
		long hours = (safe % 86_400L) / 3_600L;
		long minutes = (safe % 3_600L) / 60L;
		long seconds = safe % 60L;
		return days + "d " + hours + "h " + minutes + "m " + seconds + "s";
	}
}
