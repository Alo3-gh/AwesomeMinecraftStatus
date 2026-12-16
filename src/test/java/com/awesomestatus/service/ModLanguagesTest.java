package com.awesomestatus.service;

import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModLanguagesTest {

	@Test
	void translateUsesLanguageAndFallsBackToEnglish() {
		ModLanguages languages = new ModLanguages(Map.of(
				"en_us", Map.of("k", "Hello %s"),
				"ru_ru", Map.of("k", "Привет %s"),
				"uk_ua", Map.of("k", "Привіт %s")
		));
		assertEquals("Hello Steve", languages.translate("en_us", "k", "Steve"));
		assertEquals("Привет Steve", languages.translate("ru_ru", "k", "Steve"));
		assertEquals("Привіт Steve", languages.translate("uk_ua", "k", "Steve"));
		assertEquals("Hello Steve", languages.translate("de_de", "k", "Steve"));
	}

	@Test
	void readLangJson_parsesMinecraftLangFile() {
		Map<String, String> map = ModLanguages.readLangJson(new StringReader("""
				{
				  "awesome_minecraft_status.update.available": "Update %s / %s",
				  "awesome_minecraft_status.update.hover": "Open"
				}
				"""));
		assertEquals("Update %s / %s", map.get(UpdateNotifier.KEY_AVAILABLE));
		assertEquals("Open", map.get(UpdateNotifier.KEY_HOVER));
	}

	@Test
	void bundledFilesContainRequiredKeys() {
		ModLanguages languages = new ModLanguages();
		assertTrue(languages.translate("en_us", UpdateNotifier.KEY_AVAILABLE, "2.0.0", "1.0.0")
				.contains("2.0.0"));
		assertTrue(languages.translate("ru_ru", UpdateNotifier.KEY_AVAILABLE, "2.0.0", "1.0.0")
				.contains("2.0.0"));
		assertTrue(languages.translate("uk_ua", UpdateNotifier.KEY_AVAILABLE, "2.0.0", "1.0.0")
				.contains("2.0.0"));
		assertFalse(languages.translate("en_us", UpdateNotifier.KEY_HOVER).isBlank());
	}
}

class ClientLanguageTrackerTest {

	@Test
	void storesNormalizedLanguageCodes() {
		ClientLanguageTracker tracker = new ClientLanguageTracker(null, null);
		UUID id = UUID.randomUUID();
		tracker.put(id, "ru-RU");
		assertEquals("ru_ru", tracker.languageOrDefault(id));
		assertEquals(ModLanguages.DEFAULT_LANGUAGE, tracker.languageOrDefault(UUID.randomUUID()));
		tracker.remove(id);
		assertEquals(ModLanguages.DEFAULT_LANGUAGE, tracker.languageOrDefault(id));
	}
}
