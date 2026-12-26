package com.demo.javaappcodex.batch;

import java.util.concurrent.ThreadLocalRandom;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
class NotificationService implements ReportStepService {
	private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
	private final SimulationSettings settings;

	NotificationService(SimulationSettings settings) {
		this.settings = settings;
	}

	@Override
	public void run(long executionId) throws InterruptedException {
		var random = ThreadLocalRandom.current();
		long delay = random.nextLong(settings.minDelay().toMillis(), settings.maxDelay().toMillis() + 1);
		log.info("Sending notification executionId={} delayMs={}", executionId, delay);
		Thread.sleep(delay);

		if (random.nextDouble() < settings.failureProbability()) {
			throw new IllegalStateException("Simulated notification delivery failure");
		}
		log.info("Sent the report notification (demo) executionId={}", executionId);
	}
}
