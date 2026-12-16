package com.awesomestatus.service;

import com.awesomestatus.AwesomeMinecraftStatusMod;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Loads Minecraft-style {@code assets/<modid>/lang/*.json} bundles used for
 * {@link net.minecraft.network.chat.Component} translation fallbacks on a dedicated server.
 */
public final class ModLanguages {
	public static final String DEFAULT_LANGUAGE = "en_us";

	private static final Logger LOGGER = AwesomeMinecraftStatusMod.LOGGER;
	private static final String[] BUNDLED = {"en_us", "ru_ru", "uk_ua"};

	private final Map<String, Map<String, String>> languages;

	public ModLanguages() {
		this(loadBundled());
	}

	ModLanguages(Map<String, Map<String, String>> languages) {
		this.languages = languages;
	}

	/**
	 * Resolves {@code key} for {@code languageCode}, falling back to {@code en_us} then the key.
	 * {@code %s} placeholders are filled with {@link String#format(Locale, String, Object...)}.
	 */
	public String translate(String languageCode, String key, Object... args) {
		String template = lookup(languageCode, key);
		if (args == null || args.length == 0) {
			return template;
		}
		Object[] stringArgs = new Object[args.length];
		for (int i = 0; i < args.length; i++) {
			stringArgs[i] = args[i] == null ? "null" : args[i].toString();
		}
		try {
			return String.format(Locale.ROOT, template, stringArgs);
		} catch (Exception e) {
			return template;
		}
	}

	private String lookup(String languageCode, String key) {
		String normalized = normalizeLanguage(languageCode);
		String value = languages.getOrDefault(normalized, Map.of()).get(key);
		if (value != null) {
			return value;
		}
		if (!DEFAULT_LANGUAGE.equals(normalized)) {
			value = languages.getOrDefault(DEFAULT_LANGUAGE, Map.of()).get(key);
			if (value != null) {
				return value;
			}
		}
		return key;
	}

	public static String normalizeLanguage(String languageCode) {
		if (languageCode == null || languageCode.isBlank()) {
			return DEFAULT_LANGUAGE;
		}
		return languageCode.trim().toLowerCase(Locale.ROOT).replace('-', '_');
	}

	private static Map<String, Map<String, String>> loadBundled() {
		Map<String, Map<String, String>> loaded = new HashMap<>();
		for (String code : BUNDLED) {
			String path = "/assets/" + AwesomeMinecraftStatusMod.MOD_ID + "/lang/" + code + ".json";
			try (InputStream stream = ModLanguages.class.getResourceAsStream(path)) {
				if (stream == null) {
					LOGGER.warn("Missing language file {}", path);
					continue;
				}
				try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
					loaded.put(code, readLangJson(reader));
				}
			} catch (Exception e) {
				LOGGER.warn("Failed to load language file {}: {}", path, e.toString());
			}
		}
		return Collections.unmodifiableMap(loaded);
	}

	static Map<String, String> readLangJson(Reader reader) {
		JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
		Map<String, String> map = new HashMap<>();
		for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
			if (entry.getValue().isJsonPrimitive()) {
				map.put(entry.getKey(), entry.getValue().getAsString());
			}
		}
		return Map.copyOf(map);
	}
}
