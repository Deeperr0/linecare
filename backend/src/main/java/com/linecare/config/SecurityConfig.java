package com.linecare.config;

import com.linecare.web.RateLimitFilter;
import jakarta.servlet.DispatcherType;
import java.time.Clock;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

/**
 * The one place that says who may call what. Anything not listed is refused.
 */
@Configuration
class SecurityConfig {

	private static final String OPERATOR = Role.OPERATOR.name();
	private static final String ENGINEER = Role.ENGINEER.name();
	private static final String VIEWER = Role.VIEWER.name();

	/** Calls from Pub/Sub. Closed completely unless Pub/Sub is turned on. */
	@Bean
	@Order(1)
	SecurityFilterChain internalCalls(HttpSecurity http,
			@Qualifier("pubSubTokens") ObjectProvider<JwtDecoder> pubSubTokens) throws Exception {
		stateless(http.securityMatcher("/internal/**"));
		JwtDecoder decoder = pubSubTokens.getIfAvailable();
		if (decoder == null) {
			return http.authorizeHttpRequests(requests -> requests.anyRequest().denyAll()).build();
		}
		return http
				.authorizeHttpRequests(requests -> requests
						.requestMatchers(HttpMethod.POST, "/internal/machine-events").authenticated()
						.anyRequest().denyAll())
				.oauth2ResourceServer(server -> server.jwt(jwt -> jwt.decoder(decoder)))
				.build();
	}

	/** Calls from people. */
	@Bean
	@Order(2)
	SecurityFilterChain api(HttpSecurity http, @Qualifier("firebaseTokens") JwtDecoder firebaseTokens,
			LineCareProperties properties, Clock clock) throws Exception {
		JwtAuthenticationConverter roles = new JwtAuthenticationConverter();
		roles.setJwtGrantedAuthoritiesConverter(TokenRules::authorities);

		stateless(http.securityMatcher("/api/**"));
		return http
				.authorizeHttpRequests(requests -> requests
						.requestMatchers(HttpMethod.PUT, "/api/stops/*").hasRole(OPERATOR)
						.requestMatchers(HttpMethod.GET, "/api/lines/*/current-stop").hasRole(OPERATOR)

						.requestMatchers(HttpMethod.GET, "/api/stops", "/api/causes/top", "/api/timeline",
								"/api/lines/open-stops", "/api/follow-ups",
								"/api/follow-ups/*/impact").hasAnyRole(ENGINEER, VIEWER)

						.requestMatchers(HttpMethod.POST, "/api/stops/*/reason-corrections").hasRole(ENGINEER)
						.requestMatchers(HttpMethod.GET, "/api/stops/*/match-candidates").hasRole(ENGINEER)
						.requestMatchers(HttpMethod.POST, "/api/stops/*/match").hasRole(ENGINEER)
						.requestMatchers(HttpMethod.PUT, "/api/follow-ups/*").hasRole(ENGINEER)
						.requestMatchers(HttpMethod.POST, "/api/follow-ups/*/close").hasRole(ENGINEER)
						.requestMatchers(HttpMethod.POST, "/api/demo-line/ticks").hasRole(ENGINEER)

						.anyRequest().denyAll())
				.oauth2ResourceServer(server -> server.jwt(jwt -> jwt
						.decoder(firebaseTokens)
						.jwtAuthenticationConverter(roles)))
				.addFilterAfter(new RateLimitFilter(properties.requestsPerMinute(), clock), AuthorizationFilter.class)
				.build();
	}

	/** The page itself, its files and the health check. All public, none contain data. */
	@Bean
	@Order(3)
	SecurityFilterChain page(HttpSecurity http,
			@Value("${linecare.extra-connect-src:}") String extraConnectSources) throws Exception {
		String policy = String.join("; ",
				"default-src 'self'",
				// The two Google addresses are Firebase sign-in and token refresh.
				("connect-src 'self' https://identitytoolkit.googleapis.com https://securetoken.googleapis.com "
						+ extraConnectSources).strip(),
				"img-src 'self' data:",
				"object-src 'none'",
				"base-uri 'none'",
				"form-action 'self'",
				"frame-ancestors 'none'");

		stateless(http);
		return http
				.authorizeHttpRequests(requests -> requests
						// Spring answers "/" by forwarding to index.html, and errors through /error.
						.dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.ERROR).permitAll()
						.requestMatchers(HttpMethod.GET, "/", "/index.html", "/assets/**", "/sw.js", "/icon.svg",
								"/manifest.webmanifest", "/actuator/health").permitAll()
						.anyRequest().denyAll())
				.headers(headers -> headers
						.contentSecurityPolicy(csp -> csp.policyDirectives(policy))
						.referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
						// Files set their own cache rules, see StaticFilesConfig.
						.cacheControl(cache -> cache.disable()))
				.build();
	}

	/**
	 * No session and no login cookie: every request carries its own token in a header, which
	 * other websites can't add. That is why CSRF protection isn't needed.
	 */
	private static void stateless(HttpSecurity http) throws Exception {
		http.csrf(AbstractHttpConfigurer::disable)
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.requestCache(AbstractHttpConfigurer::disable)
				.logout(AbstractHttpConfigurer::disable)
				.anonymous(Customizer.withDefaults());
	}
}
