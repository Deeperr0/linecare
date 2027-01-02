package com.linecare.config;

import com.linecare.config.LineCareProperties.Delivery;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/**
 * Checks token signatures with Google's public keys.
 *
 * <p>The sign-in emulator does not sign its tokens. The code that accepts those lives in
 * src/test, so it is never part of the deployed app. With the "emulator" profile and
 * without that code, the app does not start.
 */
@Configuration
class TokenDecoders {

	private static final String FIREBASE_KEYS =
			"https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
	private static final String GOOGLE_KEYS = "https://www.googleapis.com/oauth2/v3/certs";

	@Bean
	@Profile("!emulator")
	JwtDecoder firebaseTokens(LineCareProperties properties) {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(FIREBASE_KEYS).build();
		decoder.setJwtValidator(TokenRules.firebase(properties.projectId()));
		return decoder;
	}

	@Bean
	@Profile("!emulator")
	@ConditionalOnProperty(name = "linecare.machine-events.delivery", havingValue = "pubsub")
	JwtDecoder pubSubTokens(LineCareProperties properties) {
		var settings = properties.machineEvents();
		if (settings.delivery() != Delivery.PUBSUB) {
			throw new IllegalStateException("Pub/Sub tokens are only accepted when Pub/Sub is used");
		}
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(GOOGLE_KEYS).build();
		decoder.setJwtValidator(TokenRules.pubSubPush(settings.pushAudience(), settings.pushServiceAccount()));
		return decoder;
	}
}
