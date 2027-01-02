package com.linecare;

import com.linecare.config.TokenRules;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.function.Consumer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/** Signs tokens with our own key. Everything except the key is checked as in production. */
@TestConfiguration
public class TestTokens {

	public static final String PUSH_AUDIENCE = "https://linecare.test";
	public static final String PUSH_ACCOUNT = "push@demo-linecare.iam.gserviceaccount.com";

	private static final KeyPair KEYS = newKeys();
	private static final KeyPair OTHER_KEYS = newKeys();

	@Bean
	@Primary
	TestClock testClock() {
		return new TestClock();
	}

	@Bean
	JwtDecoder firebaseTokens() {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) KEYS.getPublic()).build();
		decoder.setJwtValidator(TokenRules.firebase("demo-linecare"));
		return decoder;
	}

	@Bean
	JwtDecoder pubSubTokens() {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) KEYS.getPublic()).build();
		decoder.setJwtValidator(TokenRules.pubSubPush(PUSH_AUDIENCE, PUSH_ACCOUNT));
		return decoder;
	}

	public static String user(String uid, String role) {
		return firebase(uid, role, claims -> { });
	}

	public static String firebase(String uid, String role, Consumer<JWTClaimsSet.Builder> change) {
		var claims = new JWTClaimsSet.Builder()
				.issuer("https://securetoken.google.com/demo-linecare")
				.audience("demo-linecare")
				.subject(uid)
				.claim("name", "Name of " + uid)
				.claim("role", role)
				.issueTime(Date.from(Instant.now().minusSeconds(10)))
				.expirationTime(Date.from(Instant.now().plusSeconds(3600)));
		change.accept(claims);
		return sign(claims.build(), KEYS);
	}

	public static String push(Consumer<JWTClaimsSet.Builder> change) {
		var claims = new JWTClaimsSet.Builder()
				.issuer("https://accounts.google.com")
				.audience(PUSH_AUDIENCE)
				.subject("1234567890")
				.claim("email", PUSH_ACCOUNT)
				.claim("email_verified", true)
				.expirationTime(Date.from(Instant.now().plusSeconds(3600)));
		change.accept(claims);
		return sign(claims.build(), KEYS);
	}

	/** Correct content, but signed by somebody else. */
	public static String forged(String uid, String role) {
		return sign(new JWTClaimsSet.Builder().issuer("https://securetoken.google.com/demo-linecare")
				.audience("demo-linecare").subject(uid).claim("role", role)
				.expirationTime(Date.from(Instant.now().plusSeconds(3600))).build(), OTHER_KEYS);
	}

	private static String sign(JWTClaimsSet claims, KeyPair keys) {
		try {
			SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
			jwt.sign(new RSASSASigner(keys.getPrivate()));
			return jwt.serialize();
		}
		catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private static KeyPair newKeys() {
		try {
			KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
			generator.initialize(2048);
			return generator.generateKeyPair();
		}
		catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}
}
