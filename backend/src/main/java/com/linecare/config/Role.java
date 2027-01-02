package com.linecare.config;

/** The three roles. The name is stored in lower case in the token's "role" field. */
public enum Role {
	OPERATOR, ENGINEER, VIEWER;

	public String claim() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}
}
