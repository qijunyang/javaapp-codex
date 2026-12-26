package com.demo.javaappcodex.database;

import com.demo.javaappcodex.TestcontainersConfiguration;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class DatabaseIntegrationTest {

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void migrationsAreCompleteAndRepeatable(@Autowired Flyway flyway) {
		assertThat(jdbc.queryForObject("show server_version", String.class)).startsWith("17.");
		flyway.validate();
		assertThat(flyway.info().applied()).hasSize(2);
		assertThat(flyway.info().pending()).isEmpty();
		assertThat(flyway.migrate().migrationsExecuted).isZero();
		assertThat(jdbc.queryForObject("select count(*) from report_execution", Long.class)).isZero();
	}

	@Test
	@Transactional
	void repositoryReadsPostgresMetadata(@Autowired JobRepository repository) {
		jdbc.update("""
				insert into batch_job_instance (job_instance_id, version, job_name, job_key)
				values (1, 0, 'repository-probe', 'probe')
				""");
		assertThat(repository.getJobNames()).contains("repository-probe");
	}

	@Test
	void batchMetadataIsReadyAndIdle(@Autowired JobRepository repository, ApplicationContext context) {
		assertThat(context.getBeansOfType(Job.class)).containsOnlyKeys("reportJob");
		assertThat(context.getEnvironment().getProperty("spring.batch.job.enabled", Boolean.class)).isFalse();
		assertThat(repository.getJobNames()).isEmpty();
		assertThat(jdbc.queryForList("select tablename from pg_tables where schemaname='public'", String.class))
				.contains("batch_job_instance", "batch_job_execution", "batch_job_execution_params",
						"batch_step_execution", "batch_step_execution_context", "batch_job_execution_context");
		assertThat(jdbc.queryForList("select sequencename from pg_sequences where schemaname='public'", String.class))
				.contains("batch_job_instance_seq", "batch_job_execution_seq", "batch_step_execution_seq");
		assertThat(jdbc.queryForObject("select count(*) from batch_job_execution", Long.class)).isZero();
	}
}
