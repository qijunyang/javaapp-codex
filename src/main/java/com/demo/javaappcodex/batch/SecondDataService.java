package com.demo.javaappcodex.batch;

import java.util.concurrent.ThreadLocalRandom;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
class SecondDataService implements ReportStepService {
	private static final Logger log = LoggerFactory.getLogger(SecondDataService.class);
	private final SimulationSettings settings;

	SecondDataService(SimulationSettings settings) {
		this.settings = settings;
	}

	@Override
	public void run(long executionId) throws InterruptedException {
		var random = ThreadLocalRandom.current();
		long delay = random.nextLong(settings.minDelay().toMillis(), settings.maxDelay().toMillis() + 1);
		log.info("Loading second data source executionId={} delayMs={}", executionId, delay);
		Thread.sleep(delay);

		if (random.nextDouble() < settings.failureProbability()) {
			throw new IllegalStateException("Simulated connection failure loading the second data source");
		}
		log.info("Loaded data from the second source (demo) executionId={}", executionId);
	}
}
