package com.awesomestatus.service;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpdateNotifierTest {

	@Test
	void buildMessage_usesTranslationKeyAndLocalizedFallback() {
		ModLanguages languages = new ModLanguages(Map.of(
				"en_us", Map.of(
						UpdateNotifier.KEY_AVAILABLE, "EN %s / %s",
						UpdateNotifier.KEY_HOVER, "EN hover"
				),
				"ru_ru", Map.of(
						UpdateNotifier.KEY_AVAILABLE, "RU %s / %s",
						UpdateNotifier.KEY_HOVER, "RU hover"
				)
		));

		Component message = UpdateNotifier.buildMessage(
				languages,
				"ru_ru",
				"2.0.0",
				"1.0.0",
				"https://example.com/releases"
		);

		assertInstanceOf(TranslatableContents.class, message.getContents());
		TranslatableContents contents = (TranslatableContents) message.getContents();
		assertEquals(UpdateNotifier.KEY_AVAILABLE, contents.getKey());
		assertEquals("RU 2.0.0 / 1.0.0", contents.getFallback());
		assertNotNull(message.getStyle().getClickEvent());
		assertEquals("https://example.com/releases", message.getStyle().getClickEvent().getValue());

		HoverEvent hover = message.getStyle().getHoverEvent();
		assertNotNull(hover);
		Component hoverText = hover.getValue(HoverEvent.Action.SHOW_TEXT);
		assertNotNull(hoverText);
		assertInstanceOf(TranslatableContents.class, hoverText.getContents());
		assertEquals("RU hover", ((TranslatableContents) hoverText.getContents()).getFallback());
	}

	@Test
	void clear_resetsNotificationState() {
		UpdateChecker checker = new UpdateChecker("1.0.0", "http://127.0.0.1:1/");
		ClientLanguageTracker tracker = new ClientLanguageTracker(null, null);
		UUID id = UUID.randomUUID();
		tracker.put(id, "uk_ua");
		UpdateNotifier notifier = new UpdateNotifier(checker, new ModLanguages(Map.of()), tracker);
		assertEquals("uk_ua", tracker.languageOrDefault(id));
		assertTrue(!notifier.wasNotified(id));
		notifier.clear();
		assertEquals(ModLanguages.DEFAULT_LANGUAGE, tracker.languageOrDefault(id));
		assertTrue(!notifier.wasNotified(id));
	}
}
