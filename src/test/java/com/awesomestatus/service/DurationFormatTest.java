package com.awesomestatus.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DurationFormatTest {

	@Test
	void formatsCompositeDuration() {
		assertEquals("1d 2h 3m 4s", DurationFormat.formatSeconds(93784L));
		assertEquals("0d 0h 0m 0s", DurationFormat.formatSeconds(0L));
		assertEquals("0d 0h 0m 0s", DurationFormat.formatSeconds(-5L));
	}
}
