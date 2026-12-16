package com.awesomestatus.service;

import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.common.ServerboundClientInformationPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks client language codes from {@link ServerboundClientInformationPacket}.
 * Vanilla 1.20.1 discards the language on dedicated servers; we observe the packet on the Netty pipeline.
 */
public final class ClientLanguageTracker {
	private static final String HANDLER_NAME = "awesome_minecraft_status_lang";

	private final Map<UUID, String> languages = new ConcurrentHashMap<>();
	private final Field listenerConnectionField;
	private final Field connectionChannelField;

	public ClientLanguageTracker() {
		this.listenerConnectionField = accessibleField(ServerGamePacketListenerImpl.class, "connection");
		this.connectionChannelField = accessibleField(Connection.class, "channel");
	}

	ClientLanguageTracker(Field listenerConnectionField, Field connectionChannelField) {
		this.listenerConnectionField = listenerConnectionField;
		this.connectionChannelField = connectionChannelField;
	}

	/** Installs a pipeline handler that records language for this play connection. */
	public void attach(ServerGamePacketListenerImpl handler) {
		if (listenerConnectionField == null || connectionChannelField == null) {
			return;
		}
		try {
			Connection connection = (Connection) listenerConnectionField.get(handler);
			Channel channel = connection == null ? null : (Channel) connectionChannelField.get(connection);
			if (channel == null || channel.pipeline().get(HANDLER_NAME) != null) {
				return;
			}
			UUID playerId = handler.player.getUUID();
			channel.pipeline().addBefore("packet_handler", HANDLER_NAME, new ChannelDuplexHandler() {
				@Override
				public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
					if (msg instanceof ServerboundClientInformationPacket packet) {
						languages.put(playerId, ModLanguages.normalizeLanguage(packet.information().language()));
					}
					super.channelRead(ctx, msg);
				}
			});
		} catch (ReflectiveOperationException | RuntimeException ignored) {
			// Keep en_us default when the pipeline cannot be instrumented.
		}
	}

	public void remove(UUID playerId) {
		languages.remove(playerId);
	}

	public void clear() {
		languages.clear();
	}

	public String languageOrDefault(UUID playerId) {
		return languages.getOrDefault(playerId, ModLanguages.DEFAULT_LANGUAGE);
	}

	void put(UUID playerId, String language) {
		languages.put(playerId, ModLanguages.normalizeLanguage(language));
	}

	private static Field accessibleField(Class<?> type, String name) {
		try {
			Field field = type.getDeclaredField(name);
			field.setAccessible(true);
			return field;
		} catch (ReflectiveOperationException e) {
			return null;
		}
	}
}
