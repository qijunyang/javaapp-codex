package com.demo.javaappcodex.scheduler;

import com.demo.javaappcodex.report.ReportService;

import org.springframework.scheduling.annotation.Scheduled;

class ReportScheduler {

	private final ReportService service;

	ReportScheduler(ReportService service) {
		this.service = service;
	}

	@Scheduled(fixedDelayString = "${report.scheduling.fixed-delay}")
	void trigger() {
		service.generateReport();
	}
}
