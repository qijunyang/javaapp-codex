package com.demo.javaappcodex.batch;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;

@ConfigurationProperties("report.batch")
record SimulationSettings(Duration minDelay, Duration maxDelay, double failureProbability) {
	SimulationSettings {
		if (minDelay.isNegative() || minDelay.compareTo(maxDelay) > 0 || maxDelay.toMillis() == Long.MAX_VALUE
				|| !(failureProbability >= 0 && failureProbability <= 1)) {
			throw new IllegalArgumentException("Expected 0 <= min-delay <= max-delay and failure-probability in [0,1]");
		}
	}
}

record ReportTasklet(ReportStepService service) implements Tasklet {
	private static final Logger log = LoggerFactory.getLogger(ReportTasklet.class);

	@Override
	public RepeatStatus execute(StepContribution contribution, ChunkContext context) throws InterruptedException {
		var execution = contribution.getStepExecution();
		run(execution.getStepName(), execution.getJobExecutionId());
		return RepeatStatus.FINISHED;
	}

	void run(String step, long executionId) throws InterruptedException {
		long start = System.nanoTime();
		log.info("START executionId={} step={} thread={}", executionId, step, Thread.currentThread().getName());
		try {
			service.run(executionId);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			log.warn("INTERRUPTED executionId={} step={}", executionId, step);
			throw ex;
		}
		catch (RuntimeException ex) {
			log.error("FAILED executionId={} step={} durationMs={} reason={}", executionId, step,
					TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start), ex.getMessage());
			throw ex;
		}
		log.info("SUCCESS executionId={} step={} durationMs={}", executionId, step,
				TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
	}
}
