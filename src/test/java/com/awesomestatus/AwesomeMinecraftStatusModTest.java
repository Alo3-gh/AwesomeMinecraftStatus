package com.awesomestatus;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class AwesomeMinecraftStatusModTest {

	@Test
	void constants_matchPublicContract() {
		assertEquals("awesome_minecraft_status", AwesomeMinecraftStatusMod.MOD_ID);
		assertEquals(1313, AwesomeMinecraftStatusMod.HTTP_PORT);
		assertNotNull(AwesomeMinecraftStatusMod.LOGGER);
	}
}
