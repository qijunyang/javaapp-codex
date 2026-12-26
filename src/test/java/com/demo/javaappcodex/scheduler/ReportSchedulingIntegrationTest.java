package com.demo.javaappcodex.scheduler;

import com.demo.javaappcodex.report.ReportService;

import java.time.Duration;
import java.time.Instant;

import com.demo.javaappcodex.TestcontainersConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {"report.scheduling.enabled=true", "report.scheduling.fixed-delay=7s", "report.processing-duration=0ms"})
class ReportSchedulingIntegrationTest {

	@MockitoBean
	TaskScheduler taskScheduler;

	@MockitoBean
	ReportService service;

	@Test
	void registersFixedDelayAndTriggersReport() {
		var callback = ArgumentCaptor.forClass(Runnable.class);
		verify(taskScheduler).scheduleWithFixedDelay(callback.capture(), any(Instant.class), eq(Duration.ofSeconds(7)));
		callback.getValue().run();
		verify(service).generateReport();
	}
}
