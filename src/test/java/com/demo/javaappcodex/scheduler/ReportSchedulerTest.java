package com.demo.javaappcodex.scheduler;

import com.demo.javaappcodex.report.ReportService;

import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ReportSchedulerTest {

	@Test
	void delegatesOnce() {
		ReportService service = mock(ReportService.class);
		new ReportScheduler(service).trigger();
		verify(service).generateReport();
	}
}
