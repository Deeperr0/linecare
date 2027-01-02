package com.linecare.web;

import java.util.regex.Pattern;

/** IDs made by the browser are random UUIDs. Anything else is refused. */
public final class Ids {

	public static final String UUID = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";
	private static final Pattern PATTERN = Pattern.compile(UUID);

	private Ids() {
	}

	public static String require(String id) {
		if (id == null || !PATTERN.matcher(id).matches()) {
			throw ApiException.invalid("invalid_id", "The ID must be a UUID in lower case.");
		}
		return id;
	}
}
