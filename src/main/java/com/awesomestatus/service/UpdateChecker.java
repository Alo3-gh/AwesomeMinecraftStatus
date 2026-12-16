package com.awesomestatus.service;

import com.awesomestatus.AwesomeMinecraftStatusMod;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Checks GitHub Releases for a newer mod version than the one currently loaded.
 */
public final class UpdateChecker {
	public static final String GITHUB_OWNER = "XXanderWP";
	public static final String GITHUB_REPO = "AwesomeMinecraftStatus";
	public static final String RELEASES_LATEST_URL =
			"https://api.github.com/repos/" + GITHUB_OWNER + "/" + GITHUB_REPO + "/releases/latest";
	public static final String RELEASES_PAGE_URL =
			"https://github.com/" + GITHUB_OWNER + "/" + GITHUB_REPO + "/releases";

	private static final Logger LOGGER = AwesomeMinecraftStatusMod.LOGGER;
	private static final String USER_AGENT = "AwesomeMinecraftStatus-UpdateChecker";
	private static final int CONNECT_TIMEOUT_MS = 8_000;
	private static final int READ_TIMEOUT_MS = 8_000;

	private final String currentVersion;
	private final String latestApiUrl;
	private final AtomicReference<Optional<UpdateInfo>> latestUpdate = new AtomicReference<>(Optional.empty());
	private final AtomicReference<Consumer<UpdateInfo>> onUpdateFound = new AtomicReference<>();

	public UpdateChecker() {
		this(readInstalledVersion(), RELEASES_LATEST_URL);
	}

	UpdateChecker(String currentVersion, String latestApiUrl) {
		this.currentVersion = currentVersion;
		this.latestApiUrl = latestApiUrl;
	}

	public String currentVersion() {
		return currentVersion;
	}

	/** Latest newer release if the check found one; empty until check finishes or if up to date. */
	public Optional<UpdateInfo> latestUpdate() {
		return latestUpdate.get();
	}

	/** Invoked on the checker thread when a newer release is discovered. */
	public void setOnUpdateFound(Consumer<UpdateInfo> listener) {
		onUpdateFound.set(listener);
	}

	/** Starts a background check against GitHub Releases. */
	public CompletableFuture<Optional<UpdateInfo>> checkAsync() {
		return CompletableFuture.supplyAsync(this::checkNow);
	}

	/**
	 * Fetches the latest GitHub release and caches it when newer than the installed version.
	 *
	 * @return the newer release, or empty if up to date / on failure
	 */
	public Optional<UpdateInfo> checkNow() {
		try {
			Optional<UpdateInfo> remote = fetchLatestRelease(latestApiUrl);
			if (remote.isEmpty()) {
				return Optional.empty();
			}
			UpdateInfo info = remote.get();
			if (!VersionCompare.isNewer(info.version(), currentVersion)) {
				LOGGER.info("Update check: up to date (installed {}, latest {})", currentVersion, info.version());
				latestUpdate.set(Optional.empty());
				return Optional.empty();
			}
			LOGGER.info("Update check: new version {} available (installed {})", info.version(), currentVersion);
			latestUpdate.set(Optional.of(info));
			Consumer<UpdateInfo> listener = onUpdateFound.get();
			if (listener != null) {
				listener.accept(info);
			}
			return Optional.of(info);
		} catch (Exception e) {
			LOGGER.warn("Update check failed: {}", e.toString());
			return Optional.empty();
		}
	}

	static Optional<UpdateInfo> fetchLatestRelease(String apiUrl) throws IOException {
		HttpURLConnection connection = (HttpURLConnection) URI.create(apiUrl).toURL().openConnection();
		connection.setRequestMethod("GET");
		connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
		connection.setReadTimeout(READ_TIMEOUT_MS);
		connection.setRequestProperty("Accept", "application/vnd.github+json");
		connection.setRequestProperty("User-Agent", USER_AGENT);
		connection.setInstanceFollowRedirects(true);

		int status = connection.getResponseCode();
		InputStream stream = status >= 200 && status < 300
				? connection.getInputStream()
				: connection.getErrorStream();
		if (stream == null) {
			throw new IOException("GitHub Releases HTTP " + status + " with empty body");
		}
		try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
			if (status < 200 || status >= 300) {
				throw new IOException("GitHub Releases HTTP " + status);
			}
			return parseLatestReleaseJson(reader);
		} finally {
			connection.disconnect();
		}
	}

	static Optional<UpdateInfo> parseLatestReleaseJson(Reader reader) {
		JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
		if (root.has("draft") && root.get("draft").getAsBoolean()) {
			return Optional.empty();
		}
		if (root.has("prerelease") && root.get("prerelease").getAsBoolean()) {
			return Optional.empty();
		}
		if (!root.has("tag_name") || root.get("tag_name").isJsonNull()) {
			return Optional.empty();
		}
		String tag = root.get("tag_name").getAsString();
		String version = VersionCompare.normalize(tag);
		if (version.isEmpty()) {
			return Optional.empty();
		}
		String htmlUrl = root.has("html_url") && !root.get("html_url").isJsonNull()
				? root.get("html_url").getAsString()
				: RELEASES_PAGE_URL;
		return Optional.of(new UpdateInfo(version, htmlUrl));
	}

	static String readInstalledVersion() {
		return ModList.get().getModContainerById(AwesomeMinecraftStatusMod.MOD_ID)
				.map(container -> container.getModInfo().getVersion().toString())
				.orElse("0.0.0");
	}

	/**
	 * @param version normalized version without leading {@code v}
	 * @param htmlUrl release page URL
	 */
	public record UpdateInfo(String version, String htmlUrl) {
	}
}
