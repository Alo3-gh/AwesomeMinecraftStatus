package com.awesomestatus.service;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Thread-safe holder for the running {@link MinecraftServer} instance.
 * HTTP handlers run on the JDK HTTP server thread pool and must only call
 * {@link #runOnServer(ServerTask)} for game-state access.
 */
public final class ServerAccessor {
	private volatile MinecraftServer server;

	public void setServer(MinecraftServer server) {
		this.server = server;
	}

	public Optional<MinecraftServer> getServer() {
		return Optional.ofNullable(server);
	}

	/**
	 * Executes a task on the main server thread and waits for the result.
	 *
	 * @param task work that may touch Minecraft game state
	 * @param <T>  result type
	 * @return result of the task
	 * @throws IllegalStateException if the server is not running
	 */
	public <T> T runOnServer(ServerTask<T> task) {
		MinecraftServer current = server;
		if (current == null) {
			throw new IllegalStateException("Minecraft server is not available");
		}
		return current.submit(() -> task.run(current)).join();
	}

	public List<ServerPlayer> getOnlinePlayers() {
		return runOnServer(s -> List.copyOf(s.getPlayerList().getPlayers()));
	}

	public Optional<ServerPlayer> findOnlinePlayer(UUID uuid) {
		return runOnServer(s -> Optional.ofNullable(s.getPlayerList().getPlayer(uuid)));
	}

	public int getMaxPlayers() {
		return runOnServer(s -> s.getMaxPlayers());
	}

	@FunctionalInterface
	public interface ServerTask<T> {
		T run(MinecraftServer server);
	}
}
