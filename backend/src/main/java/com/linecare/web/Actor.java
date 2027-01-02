package com.linecare.web;

import com.linecare.config.TokenRules;
import org.springframework.security.oauth2.jwt.Jwt;

/** The signed-in person, always taken from the token and never from the request body. */
public record Actor(String uid, String name) {

	private static final int MAX_NAME = 80;

	public static Actor of(Jwt jwt) {
		String name = TokenRules.text(jwt, "name");
		if (name == null) {
			name = "No name";
		}
		return new Actor(jwt.getSubject(), name.length() > MAX_NAME ? name.substring(0, MAX_NAME) : name);
	}
}
