package com.demo.javaappcodex.report;

import java.time.Duration;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ExtendWith(OutputCaptureExtension.class)
class ReportServiceTest {

	private final ReportProperties.Scheduling scheduling =
			new ReportProperties.Scheduling(true, Duration.ofSeconds(10));

	@Test
	void logsDistinctReports(CapturedOutput output) {
		var service = new ReportService(new ReportProperties(Duration.ZERO, scheduling));
		service.generateReport();
		service.generateReport();

		var ids = Pattern.compile("Report started reportId=([a-f0-9-]{36}) startTime=")
				.matcher(output.getAll()).results().map(match -> match.group(1)).toList();
		assertThat(ids).hasSize(2).doesNotHaveDuplicates();
		for (String id : ids) {
			assertThat(output.getAll()).containsPattern("Report completed reportId=" + id
					+ " startTime=\\S+ endTime=\\S+ durationMs=\\d+ thread="
					+ Pattern.quote(Thread.currentThread().getName()));
		}
	}

	@Test
	void preservesInterruption(CapturedOutput output) {
		var service = new ReportService(new ReportProperties(Duration.ofMillis(1), scheduling));
		Thread.currentThread().interrupt();
		try {
			service.generateReport();
			assertThat(Thread.currentThread().isInterrupted()).isTrue();
		}
		finally {
			Thread.interrupted();
		}
		assertThat(output.getAll()).contains("Report interrupted reportId=").doesNotContain("Report completed");
	}

	@Test
	void rejectsInvalidDurations() {
		assertThrows(IllegalArgumentException.class, () -> new ReportProperties(Duration.ofSeconds(-1), scheduling));
		assertThrows(IllegalArgumentException.class, () -> new ReportProperties.Scheduling(true, Duration.ZERO));
	}
}
