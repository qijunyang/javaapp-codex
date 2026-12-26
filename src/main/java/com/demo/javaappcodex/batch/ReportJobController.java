package com.demo.javaappcodex.batch;

import java.net.URI;
import java.util.List;

import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobExecutionException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/batch/reports")
class ReportJobController {

	private final ReportJobService service;

	private final ReportJobQueries queries;

	ReportJobController(ReportJobService service, ReportJobQueries queries) {
		this.service = service;
		this.queries = queries;
	}

	@GetMapping
	List<ReportJobQueries.Attempt> instances(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return latest(page, size, false);
	}

	@GetMapping("/failed")
	List<ReportJobQueries.Attempt> failed(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return latest(page, size, true);
	}

	private List<ReportJobQueries.Attempt> latest(int page, int size, boolean failedOnly) {
		if (page < 0 || size < 1 || size > 100) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Expected page >= 0 and size between 1 and 100");
		}
		return queries.latest(page, size, failedOnly);
	}

	@GetMapping("/{executionId}/steps")
	List<ReportJobQueries.StepStatus> steps(@PathVariable long executionId) {
		if (service.find(executionId) == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		}
		return queries.steps(executionId);
	}

	@GetMapping("/instances/{jobInstanceId}/executions")
	List<ReportJobQueries.Attempt> history(@PathVariable long jobInstanceId) {
		var attempts = queries.history(jobInstanceId);
		if (attempts.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		}
		return attempts;
	}

	record Execution(long executionId, String status) {
		Execution(JobExecution execution) {
			this(execution.getId(), execution.getStatus().name());
		}
	}

	@PostMapping
	ResponseEntity<Execution> start() throws JobExecutionException {
		return accepted(service.start());
	}

	@PostMapping("/{executionId}/restart")
	ResponseEntity<Execution> restart(@PathVariable long executionId) {
		return accepted(service.restart(executionId));
	}

	private ResponseEntity<Execution> accepted(JobExecution execution) {
		var result = new Execution(execution);
		return ResponseEntity.accepted().location(URI.create("/api/batch/reports/" + result.executionId())).body(result);
	}

	@GetMapping("/{executionId}")
	ResponseEntity<Execution> status(@PathVariable long executionId) {
		var execution = service.find(executionId);
		return execution == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(new Execution(execution));
	}
}
