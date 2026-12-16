package com.awesomestatus.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VersionCompareTest {

	@Test
	void normalizeStripsPrefixAndSuffix() {
		assertEquals("1.2.3", VersionCompare.normalize("v1.2.3"));
		assertEquals("1.2.3", VersionCompare.normalize("V1.2.3-beta"));
		assertEquals("1.2.3", VersionCompare.normalize("1.2.3+build.1"));
		assertEquals("", VersionCompare.normalize(null));
	}

	@Test
	void compareOrdersSemverParts() {
		assertTrue(VersionCompare.compare("1.2.0", "1.1.9") > 0);
		assertTrue(VersionCompare.compare("1.1.0", "1.1.0") == 0);
		assertTrue(VersionCompare.compare("1.0.0", "1.0.1") < 0);
		assertTrue(VersionCompare.compare("1.2", "1.2.0") == 0);
		assertTrue(VersionCompare.compare("v2.0.0", "1.9.9") > 0);
	}

	@Test
	void isNewerDetectsUpdate() {
		assertTrue(VersionCompare.isNewer("1.2.0", "1.1.0"));
		assertFalse(VersionCompare.isNewer("1.1.0", "1.1.0"));
		assertFalse(VersionCompare.isNewer("1.0.9", "1.1.0"));
	}
}
