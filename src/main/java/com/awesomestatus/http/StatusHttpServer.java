package com.awesomestatus.http;

import com.awesomestatus.service.PlaytimeService;
import com.awesomestatus.service.ServerAccessor;
import com.awesomestatus.service.SessionTracker;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/**
 * Embedded JDK {@link HttpServer} exposing status endpoints.
 */
public final class StatusHttpServer {
	private final int port;
	private final ServerAccessor serverAccessor;
	private final PlaytimeService playtimeService;
	private final SessionTracker sessionTracker;
	private HttpServer server;

	public StatusHttpServer(
			int port,
			ServerAccessor serverAccessor,
			PlaytimeService playtimeService,
			SessionTracker sessionTracker) {
		this.port = port;
		this.serverAccessor = serverAccessor;
		this.playtimeService = playtimeService;
		this.sessionTracker = sessionTracker;
	}

	/**
	 * Binds to {@code 0.0.0.0:port} and registers routes.
	 */
	public void start() throws IOException {
		server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
		server.createContext("/health", new HealthHandler());
		server.createContext("/online", new OnlineHandler(serverAccessor, playtimeService, sessionTracker));
		server.createContext("/playtime", new PlaytimeHandler(serverAccessor, playtimeService, sessionTracker));
		server.createContext("/", new RootHandler());
		server.setExecutor(Executors.newFixedThreadPool(4));
		server.start();
	}

	/**
	 * Stops accepting connections immediately.
	 */
	public void stop() {
		if (server != null) {
			server.stop(0);
			server = null;
		}
	}

	public int getPort() {
		return port;
	}
}
