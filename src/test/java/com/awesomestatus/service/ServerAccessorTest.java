package com.awesomestatus.service;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.PlayerList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServerAccessorTest {

	@Mock
	MinecraftServer server;

	@Mock
	PlayerList playerList;

	ServerAccessor accessor;

	@BeforeEach
	void setUp() {
		accessor = new ServerAccessor();
		lenient().when(server.submit(any(Supplier.class))).thenAnswer(invocation -> {
			Supplier<?> supplier = invocation.getArgument(0);
			try {
				return CompletableFuture.completedFuture(supplier.get());
			} catch (Exception e) {
				return CompletableFuture.failedFuture(e);
			}
		});
	}

	@Test
	void getServer_emptyUntilSet() {
		assertTrue(accessor.getServer().isEmpty());
		accessor.setServer(server);
		assertEquals(server, accessor.getServer().orElseThrow());
		accessor.setServer(null);
		assertTrue(accessor.getServer().isEmpty());
	}

	@Test
	void runOnServer_withoutServer_throws() {
		assertThrows(IllegalStateException.class, () -> accessor.runOnServer(s -> 1));
	}

	@Test
	void runOnServer_executesOnSubmit() {
		accessor.setServer(server);
		int result = accessor.runOnServer(s -> {
			assertEquals(server, s);
			return 42;
		});
		assertEquals(42, result);
	}

	@Test
	void getMaxPlayers_andOnlineHelpers() {
		UUID uuid = UUID.randomUUID();
		when(server.getPlayerList()).thenReturn(playerList);
		when(server.getMaxPlayers()).thenReturn(30);
		when(playerList.getPlayers()).thenReturn(List.of());
		when(playerList.getPlayer(uuid)).thenReturn(null);

		accessor.setServer(server);

		assertEquals(30, accessor.getMaxPlayers());
		assertEquals(0, accessor.getOnlinePlayers().size());
		assertTrue(accessor.findOnlinePlayer(uuid).isEmpty());
	}
}
