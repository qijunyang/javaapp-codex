package com.demo.javaappcodex.report;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class ReportService {

	private static final Logger log = LoggerFactory.getLogger(ReportService.class);
	private final ReportProperties properties;

	ReportService(ReportProperties properties) {
		this.properties = properties;
	}

	public void generateReport() {
		UUID id = UUID.randomUUID();
		String thread = Thread.currentThread().getName();
		Instant start = Instant.now();
		long started = System.nanoTime();
		log.info("Report started reportId={} startTime={} thread={}", id, start, thread);
		try {
			Thread.sleep(properties.processingDuration());
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			log.warn("Report interrupted reportId={} endTime={} durationMs={}", id, Instant.now(), elapsedMs(started));
			return;
		}
		catch (RuntimeException ex) {
			log.error("Report failed reportId={} endTime={} durationMs={}", id, Instant.now(), elapsedMs(started), ex);
			throw ex;
		}
		log.info("Report completed reportId={} startTime={} endTime={} durationMs={} thread={}",
				id, start, Instant.now(), elapsedMs(started), thread);
	}

	private static long elapsedMs(long started) {
		return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
	}
}
