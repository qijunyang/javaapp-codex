package com.demo.javaappcodex.batch;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.FlowBuilder;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.flow.Flow;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.support.transaction.ResourcelessTransactionManager;
import org.springframework.boot.batch.autoconfigure.BatchTaskExecutor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration(proxyBeanMethods = false)
class ReportJobConfiguration {

	@Bean
	@BatchTaskExecutor
	ThreadPoolTaskExecutor jobExecutor() {
		return pool("report-job-", 2);
	}

	@Bean
	ThreadPoolTaskExecutor dataExecutor() {
		return pool("report-data-", 4);
	}

	private ThreadPoolTaskExecutor pool(String prefix, int size) {
		var executor = new ThreadPoolTaskExecutor();
		executor.setThreadNamePrefix(prefix);
		executor.setCorePoolSize(size);
		executor.setMaxPoolSize(size);
		executor.setQueueCapacity(20);
		return executor;
	}

	@Bean
	Job reportJob(JobRepository repository, ThreadPoolTaskExecutor dataExecutor,
			FirstDataService first, SecondDataService second, ProcessService process,
			WriteService write, NotificationService notify) {
		Flow a = new FlowBuilder<Flow>("firstSource").start(step(repository, "dataOne", first)).build();
		Flow b = new FlowBuilder<Flow>("secondSource").start(step(repository, "dataTwo", second)).build();
		Flow sources = new FlowBuilder<Flow>("sources").split(dataExecutor).add(a, b).build();
		return new JobBuilder("reportJob", repository).start(sources)
				.next(step(repository, "process", process))
				.next(step(repository, "write", write))
				.next(step(repository, "notify", notify))
				.end().build();
	}

	private Step step(JobRepository repository, String name, ReportStepService service) {
		// Long simulated work needs no open JDBC transaction. The repository persists metadata separately.
		return new StepBuilder(name, repository)
				.tasklet(new ReportTasklet(service), new ResourcelessTransactionManager()).build();
	}
}
