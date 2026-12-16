package com.awesomestatus.service;

/**
 * Lightweight SemVer-ish comparison for mod release tags ({@code 1.2.3} or {@code v1.2.3}).
 */
public final class VersionCompare {
	private VersionCompare() {
	}

	/**
	 * Strips a leading {@code v}/{@code V} and any build/prerelease suffix after {@code -} or {@code +}.
	 */
	public static String normalize(String version) {
		if (version == null) {
			return "";
		}
		String trimmed = version.trim();
		if (trimmed.startsWith("v") || trimmed.startsWith("V")) {
			trimmed = trimmed.substring(1);
		}
		int cut = trimmed.length();
		for (int i = 0; i < trimmed.length(); i++) {
			char c = trimmed.charAt(i);
			if (c == '-' || c == '+') {
				cut = i;
				break;
			}
		}
		return trimmed.substring(0, cut).trim();
	}

	/**
	 * @return negative if {@code a < b}, zero if equal, positive if {@code a > b}
	 */
	public static int compare(String a, String b) {
		int[] left = parseParts(normalize(a));
		int[] right = parseParts(normalize(b));
		int len = Math.max(left.length, right.length);
		for (int i = 0; i < len; i++) {
			int l = i < left.length ? left[i] : 0;
			int r = i < right.length ? right[i] : 0;
			if (l != r) {
				return Integer.compare(l, r);
			}
		}
		return 0;
	}

	/** @return true when {@code candidate} is strictly newer than {@code current} */
	public static boolean isNewer(String candidate, String current) {
		return compare(candidate, current) > 0;
	}

	private static int[] parseParts(String version) {
		if (version.isEmpty()) {
			return new int[]{0};
		}
		String[] tokens = version.split("\\.");
		int[] parts = new int[tokens.length];
		for (int i = 0; i < tokens.length; i++) {
			parts[i] = parseIntPrefix(tokens[i]);
		}
		return parts;
	}

	private static int parseIntPrefix(String token) {
		int end = 0;
		while (end < token.length() && Character.isDigit(token.charAt(end))) {
			end++;
		}
		if (end == 0) {
			return 0;
		}
		try {
			return Integer.parseInt(token.substring(0, end));
		} catch (NumberFormatException e) {
			return 0;
		}
	}
}
