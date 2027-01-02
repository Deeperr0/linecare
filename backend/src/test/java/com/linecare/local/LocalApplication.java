package com.linecare.local;

import com.linecare.LineCareApplication;
import com.linecare.config.TokenRules;
import com.nimbusds.jwt.PlainJWT;
import java.text.ParseException;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

/**
 * Runs the app on a laptop with the emulators. The sign-in emulator doesn't sign its tokens, so
 * this accepts unsigned ones. It is test code and therefore never in the deployed app.
 */
public class LocalApplication {

	public static void main(String[] args) {
		if (System.getenv("FIRESTORE_EMULATOR_HOST") == null) {
			throw new IllegalStateException("The emulators aren't running. Use scripts/run-local.sh");
		}
		SpringApplication.from(LineCareApplication::main).with(UnsignedTokens.class).run(args);
	}

	@TestConfiguration
	static class UnsignedTokens {

		@Bean
		JwtDecoder firebaseTokens() {
			var rules = TokenRules.firebase("demo-linecare");
			return token -> {
				try {
					var claims = PlainJWT.parse(token).getJWTClaimsSet();
					Jwt jwt = Jwt.withTokenValue(token).header("alg", "none")
							.claims(all -> all.putAll(claims.getClaims()))
							.issuedAt(claims.getIssueTime().toInstant())
							.expiresAt(claims.getExpirationTime().toInstant())
							.build();
					if (rules.validate(jwt).hasErrors()) {
						throw new BadJwtException("The token is not valid");
					}
					return jwt;
				}
				catch (ParseException e) {
					throw new BadJwtException("The token can't be read");
				}
			};
		}
	}
}
