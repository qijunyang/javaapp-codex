package com.demo.javaappcodex.batch;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReportTaskletTest {
	@Test
	void taskletPropagatesTheServiceException() {
		var failure = new IllegalStateException("processing failed");
		var tasklet = new ReportTasklet(id -> { throw failure; });
		assertSame(failure, assertThrows(IllegalStateException.class, () -> tasklet.run("process", 1)));
	}

	@Test
	void rejectsInvalidRanges() {
		assertThrows(IllegalArgumentException.class, () -> new SimulationSettings(Duration.ZERO, Duration.ZERO, 2));
		assertThrows(IllegalArgumentException.class, () -> new SimulationSettings(Duration.ofSeconds(1), Duration.ZERO, 0));
	}
}
