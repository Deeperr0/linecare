package com.linecare.store;

import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import com.linecare.config.LineCareProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Connects to Firestore. On Cloud Run the app's own service account is used, so there is no key.
 * If FIRESTORE_EMULATOR_HOST is set, the Google library uses the local emulator instead.
 */
@Configuration
class FirestoreConfig {

	@Bean(destroyMethod = "close")
	Firestore firestore(LineCareProperties properties) {
		return FirestoreOptions.newBuilder().setProjectId(properties.projectId()).build().getService();
	}
}
