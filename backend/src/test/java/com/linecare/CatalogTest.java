package com.linecare;

import static org.assertj.core.api.Assertions.assertThat;

import com.linecare.catalog.Line;
import com.linecare.catalog.Reason;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class CatalogTest {

	@Test
	void thePageAndTheServerKnowTheSameLinesAndReasons() {
		var page = new JsonMapper().readTree(Path.of("../frontend/src/catalog.json").toFile());

		assertThat(page.get("lines").propertyNames()).containsExactlyInAnyOrderElementsOf(names(Line.values()));
		assertThat(page.get("reasons").propertyNames()).containsExactlyInAnyOrderElementsOf(names(Reason.values()));
	}

	private static java.util.List<String> names(Enum<?>[] values) {
		return Stream.of(values).map(Enum::name).toList();
	}
}
