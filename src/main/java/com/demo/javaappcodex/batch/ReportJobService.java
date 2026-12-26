package com.demo.javaappcodex.batch;

import java.util.UUID;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.launch.JobRestartException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobExecutionException;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.stereotype.Service;

@Service
record ReportJobService(JobOperator operator, Job reportJob, JobRepository repository) {

	JobExecution start() throws JobExecutionException {
		var parameters = new JobParametersBuilder()
				.addString("requestId", UUID.randomUUID().toString())
				.toJobParameters();
		return operator.start(reportJob, parameters);
	}

	JobExecution restart(long id) {
		var previous = find(id);
		if (previous == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		}
		if (previous.getStatus() != BatchStatus.FAILED
				|| repository.getLastJobExecution(previous.getJobInstance()).getId() != id) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Only the latest failed execution can restart");
		}
		try {
			return operator.restart(previous);
		}
		catch (JobRestartException ex) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot restart execution", ex);
		}
	}

	JobExecution find(long id) {
		var execution = repository.getJobExecution(id);
		return execution != null && reportJob.getName().equals(execution.getJobInstance().getJobName())
				? execution : null;
	}
}
