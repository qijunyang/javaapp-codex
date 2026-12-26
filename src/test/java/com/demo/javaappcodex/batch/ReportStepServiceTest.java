package com.demo.javaappcodex.batch;

import java.time.Duration;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertThrows;

class ReportStepServiceTest {
	static Stream<Function<SimulationSettings, ReportStepService>> services() {
		return Stream.of(FirstDataService::new, SecondDataService::new, ProcessService::new,
				WriteService::new, NotificationService::new);
	}

	@ParameterizedTest
	@MethodSource("services")
	void serviceControlsItsOwnFailure(Function<SimulationSettings, ReportStepService> factory) throws InterruptedException {
		var successful = factory.apply(new SimulationSettings(Duration.ZERO, Duration.ZERO, 0));
		var failing = factory.apply(new SimulationSettings(Duration.ZERO, Duration.ZERO, 1));
		successful.run(1);
		assertThrows(IllegalStateException.class, () -> failing.run(2));
	}

	@ParameterizedTest
	@MethodSource("services")
	void eachServiceWaitsBeforeFailureCheck(Function<SimulationSettings, ReportStepService> factory) {
		var service = factory.apply(new SimulationSettings(Duration.ofMillis(10), Duration.ofMillis(10), 1));
		try {
			Thread.currentThread().interrupt();
			assertThrows(InterruptedException.class, () -> service.run(3));
		}
		finally {
			Thread.interrupted();
		}
	}
}
