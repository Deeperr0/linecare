package com.linecare.config;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;

/**
 * What a token must contain, after its signature was checked. A signed token can still
 * be meant for another app, or miss a field, so every field we use is checked here.
 */
public final class TokenRules {

	private static final Set<String> GOOGLE_ISSUERS = Set.of("https://accounts.google.com", "accounts.google.com");

	private TokenRules() {
	}

	/** Tokens of people who signed in with Firebase. */
	public static OAuth2TokenValidator<Jwt> firebase(String projectId) {
		String issuer = "https://securetoken.google.com/" + projectId;
		return new DelegatingOAuth2TokenValidator<>(
				new JwtTimestampValidator(),
				rule("has an expiry", jwt -> jwt.getExpiresAt() != null),
				rule("has a user", jwt -> text(jwt, "sub") != null && jwt.getSubject().length() <= 128),
				rule("is from our project", jwt -> issuer.equals(text(jwt, "iss"))),
				rule("is for our project", jwt -> List.of(projectId).equals(jwt.getAudience())));
	}

	/** Tokens that Pub/Sub adds when it calls us. */
	public static OAuth2TokenValidator<Jwt> pubSubPush(String audience, String serviceAccount) {
		return new DelegatingOAuth2TokenValidator<>(
				new JwtTimestampValidator(),
				rule("has an expiry", jwt -> jwt.getExpiresAt() != null),
				rule("is from Google", jwt -> GOOGLE_ISSUERS.contains(String.valueOf(text(jwt, "iss")))),
				rule("is for this app", jwt -> List.of(audience).equals(jwt.getAudience())),
				rule("is our Pub/Sub account", jwt -> serviceAccount.equals(text(jwt, "email"))
						&& Boolean.TRUE.equals(jwt.getClaims().get("email_verified"))));
	}

	/** Exactly one known role, or no rights at all. */
	public static Collection<GrantedAuthority> authorities(Jwt jwt) {
		String claim = text(jwt, "role");
		for (Role role : Role.values()) {
			if (role.claim().equals(claim)) {
				return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
			}
		}
		return List.of();
	}

	/** A text field of the token, or null if it is missing, empty or not text. */
	public static String text(Jwt jwt, String field) {
		// The JWT library turns the issuer into a URL object, so compare its text.
		Object value = jwt.getClaims().get(field);
		if (value instanceof java.net.URL url) {
			return url.toString();
		}
		return value instanceof String text && !text.isBlank() ? text : null;
	}

	private static OAuth2TokenValidator<Jwt> rule(String name, java.util.function.Predicate<Jwt> check) {
		OAuth2Error error = new OAuth2Error("invalid_token", "Token check failed: " + name, null);
		return jwt -> check.test(jwt) ? OAuth2TokenValidatorResult.success() : OAuth2TokenValidatorResult.failure(error);
	}
}
