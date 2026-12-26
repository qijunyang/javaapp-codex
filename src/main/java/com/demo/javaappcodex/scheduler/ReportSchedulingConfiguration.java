package com.demo.javaappcodex.scheduler;

import com.demo.javaappcodex.report.ReportService;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "report.scheduling.enabled", havingValue = "true")
class ReportSchedulingConfiguration {

	@Bean
	ReportScheduler reportScheduler(ReportService service) {
		return new ReportScheduler(service);
	}
}
