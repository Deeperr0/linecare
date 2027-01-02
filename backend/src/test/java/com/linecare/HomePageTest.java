package com.linecare;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.client.RestTestClient;

// Needs the built React page. Run "npm run build" in frontend first.
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(TestTokens.class)
class HomePageTest {

	@LocalServerPort
	private int port;

	@Test
	void homeServesTheReactPage() {
		RestTestClient client = RestTestClient.bindToServer()
				.baseUrl("http://localhost:" + port)
				.build();

		client.get().uri("/").exchange()
				.expectStatus().isOk()
				.expectBody(String.class)
				.value(html -> assertThat(html).contains("<title>LineCare</title>"));
	}
}
