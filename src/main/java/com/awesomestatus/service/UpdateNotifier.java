package com.awesomestatus.service;

import com.awesomestatus.AwesomeMinecraftStatusMod;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Notifies operator players about a newer mod release at most once per server session.
 * Copy comes from Minecraft lang JSON (en_us / ru_ru / uk_ua) via translation keys.
 */
public final class UpdateNotifier {
	public static final String KEY_AVAILABLE = "awesome_minecraft_status.update.available";
	public static final String KEY_HOVER = "awesome_minecraft_status.update.hover";

	/** Delay after join so client language settings usually arrive first. */
	public static final long JOIN_NOTIFY_DELAY_MS = 2_000L;

	private static final Logger LOGGER = AwesomeMinecraftStatusMod.LOGGER;

	private final UpdateChecker updateChecker;
	private final ModLanguages languages;
	private final ClientLanguageTracker languageTracker;
	private final Set<UUID> notifiedOperators = ConcurrentHashMap.newKeySet();

	public UpdateNotifier(UpdateChecker updateChecker, ModLanguages languages, ClientLanguageTracker languageTracker) {
		this.updateChecker = updateChecker;
		this.languages = languages;
		this.languageTracker = languageTracker;
	}

	/** Clears per-session notification and language state (call on server stop). */
	public void clear() {
		notifiedOperators.clear();
		languageTracker.clear();
	}

	/**
	 * Schedules a one-time operator notice after a short delay (language packet + update check).
	 */
	public void scheduleMaybeNotify(ServerPlayer player) {
		MinecraftServer server = player.getServer();
		if (server == null) {
			return;
		}
		UUID playerId = player.getUUID();
		CompletableFuture.delayedExecutor(JOIN_NOTIFY_DELAY_MS, TimeUnit.MILLISECONDS).execute(() ->
				server.execute(() -> {
					ServerPlayer online = server.getPlayerList().getPlayer(playerId);
					if (online != null) {
						maybeNotify(online);
					}
				}));
	}

	/**
	 * If {@code player} is an operator and an update is known, send a one-time chat notice.
	 */
	public void maybeNotify(ServerPlayer player) {
		MinecraftServer server = player.getServer();
		if (server == null || !server.getPlayerList().isOp(player.getGameProfile())) {
			return;
		}
		updateChecker.latestUpdate().ifPresent(info -> notifyOperator(player, info));
	}

	/** Notifies every currently online operator who has not yet been told this session. */
	public void notifyOnlineOperators(MinecraftServer server) {
		updateChecker.latestUpdate().ifPresent(info -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (server.getPlayerList().isOp(player.getGameProfile())) {
					notifyOperator(player, info);
				}
			}
		});
	}

	private void notifyOperator(ServerPlayer player, UpdateChecker.UpdateInfo info) {
		if (!notifiedOperators.add(player.getUUID())) {
			return;
		}
		String current = updateChecker.currentVersion();
		String language = languageTracker.languageOrDefault(player.getUUID());
		player.sendSystemMessage(buildMessage(languages, language, info.version(), current, info.htmlUrl()));
		LOGGER.debug("Sent update notice to operator {} ({} -> {}, lang={})",
				player.getGameProfile().getName(), current, info.version(), language);
	}

	static Component buildMessage(
			ModLanguages languages,
			String languageCode,
			String latestVersion,
			String currentVersion,
			String htmlUrl
	) {
		String bodyFallback = languages.translate(languageCode, KEY_AVAILABLE, latestVersion, currentVersion);
		String hoverFallback = languages.translate(languageCode, KEY_HOVER);
		MutableComponent message = Component.translatableWithFallback(
				KEY_AVAILABLE,
				bodyFallback,
				latestVersion,
				currentVersion
		);
		Style linkStyle = Style.EMPTY
				.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, htmlUrl))
				.withHoverEvent(new HoverEvent(
						HoverEvent.Action.SHOW_TEXT,
						Component.translatableWithFallback(KEY_HOVER, hoverFallback)
				));
		return message.withStyle(linkStyle);
	}

	boolean wasNotified(UUID uuid) {
		return notifiedOperators.contains(uuid);
	}
}
