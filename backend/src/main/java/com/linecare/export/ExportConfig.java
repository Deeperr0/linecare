package com.linecare.export;

import com.google.cloud.pubsub.v1.Publisher;
import com.google.protobuf.ByteString;
import com.google.pubsub.v1.PubsubMessage;
import com.google.pubsub.v1.TopicName;
import com.linecare.config.LineCareProperties;
import com.linecare.store.FactoryDays;
import com.linecare.store.Store;
import java.io.IOException;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/** The export is on when a topic is set. */
@Configuration
class ExportConfig {

	private static final String TOPIC_IS_SET = "!'${linecare.export.topic:}'.isBlank()";

	@Bean
	@ConditionalOnExpression("'${linecare.export.topic:}'.isBlank()")
	StopExport noExport() {
		LoggerFactory.getLogger(ExportConfig.class).info("Export to BigQuery is off");
		return () -> { };
	}

	@Bean(destroyMethod = "shutdown")
	@ConditionalOnExpression(TOPIC_IS_SET)
	Publisher stopTopic(LineCareProperties properties) throws IOException {
		return Publisher.newBuilder(TopicName.of(properties.projectId(), properties.export().topic())).build();
	}

	@Bean
	@ConditionalOnExpression(TOPIC_IS_SET)
	StopExport pubSubExport(Publisher stopTopic, Store store, FactoryDays days, JsonMapper json) {
		return new PendingStopExport(store, days, row -> Store.await(stopTopic.publish(
				PubsubMessage.newBuilder().setData(ByteString.copyFrom(json.writeValueAsBytes(row))).build())));
	}
}
