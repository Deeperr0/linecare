package com.linecare.machine;

import com.google.cloud.pubsub.v1.Publisher;
import com.google.protobuf.ByteString;
import com.google.pubsub.v1.PubsubMessage;
import com.google.pubsub.v1.TopicName;
import com.linecare.config.LineCareProperties;
import com.linecare.stops.MachineStopService;
import com.linecare.store.Store;
import java.io.IOException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/** Chooses how demo signals travel, from linecare.machine-events.delivery. */
@Configuration
class Publishers {

	@Bean
	@ConditionalOnProperty(name = "linecare.machine-events.delivery", havingValue = "direct")
	MachineEventPublisher direct(MachineStopService machineStops) {
		return machineStops::record;
	}

	@Bean(destroyMethod = "shutdown")
	@ConditionalOnProperty(name = "linecare.machine-events.delivery", havingValue = "pubsub")
	Publisher machineEventTopic(LineCareProperties properties) throws IOException {
		return Publisher.newBuilder(TopicName.of(properties.projectId(), properties.machineEvents().topic())).build();
	}

	@Bean
	@ConditionalOnProperty(name = "linecare.machine-events.delivery", havingValue = "pubsub")
	MachineEventPublisher pubSub(Publisher machineEventTopic, JsonMapper json) {
		return event -> Store.await(machineEventTopic.publish(PubsubMessage.newBuilder()
				.setData(ByteString.copyFrom(json.writeValueAsBytes(event))).build()));
	}
}
