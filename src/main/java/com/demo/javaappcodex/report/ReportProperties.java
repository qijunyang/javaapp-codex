package com.demo.javaappcodex.report;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("report")
record ReportProperties(Duration processingDuration, Scheduling scheduling) {

	ReportProperties {
		if (processingDuration == null || processingDuration.isNegative()) {
			throw new IllegalArgumentException("report.processing-duration must be zero or positive");
		}
	}

	record Scheduling(boolean enabled, Duration fixedDelay) {
		Scheduling {
			if (fixedDelay == null || !fixedDelay.isPositive()) {
				throw new IllegalArgumentException("report.scheduling.fixed-delay must be positive");
			}
		}
	}
}
