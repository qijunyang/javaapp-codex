package com.demo.javaappcodex.batch;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.batch.core.job.Job;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
class ReportJobQueries {
	record Attempt(long jobInstanceId, long executionId, String jobName, String status,
			String[] failedSteps, LocalDateTime startTime, LocalDateTime endTime, long restartCount) {}

	record StepStatus(long stepExecutionId, String stepName, String status,
			LocalDateTime startTime, LocalDateTime endTime) {}

	// Rank before filtering by status so a successful restart hides the earlier failure.
	private static final String ATTEMPTS = """
			with attempts as (
			    select i.job_name, e.job_instance_id, e.job_execution_id, e.status, e.start_time, e.end_time,
			           row_number() over (partition by e.job_instance_id order by e.create_time, e.job_execution_id) - 1 as restarts,
			           row_number() over (partition by e.job_instance_id order by e.create_time desc, e.job_execution_id desc) as recency
			    from batch_job_instance i join batch_job_execution e using (job_instance_id)
			    where i.job_name = ?
			)
			select a.*, array(select s.step_name from batch_step_execution s
			                  where s.job_execution_id = a.job_execution_id and s.status = 'FAILED'
			                  order by s.step_execution_id) as failed_steps
			from attempts a
			""";

	private static final RowMapper<Attempt> MAPPER = (rs, row) -> new Attempt(
			rs.getLong("job_instance_id"), rs.getLong("job_execution_id"), rs.getString("job_name"),
			rs.getString("status"), (String[]) rs.getArray("failed_steps").getArray(),
			rs.getObject("start_time", LocalDateTime.class), rs.getObject("end_time", LocalDateTime.class),
			rs.getLong("restarts"));

	private final JdbcTemplate jdbc;
	private final String jobName;

	ReportJobQueries(JdbcTemplate jdbc, Job reportJob) {
		this.jdbc = jdbc;
		this.jobName = reportJob.getName();
	}

	List<Attempt> latest(int page, int size, boolean failedOnly) {
		return jdbc.query(ATTEMPTS + """
				where recency = 1 and (not ? or status = 'FAILED')
				order by job_execution_id desc limit ? offset ?
				""", MAPPER, jobName, failedOnly, size, (long) page * size);
	}

	List<Attempt> history(long instanceId) {
		return jdbc.query(ATTEMPTS + "where job_instance_id = ? order by recency", MAPPER, jobName, instanceId);
	}

	List<StepStatus> steps(long executionId) {
		return jdbc.query("""
				select step_execution_id, step_name, status, start_time, end_time
				from batch_step_execution where job_execution_id = ? order by step_execution_id
				""", (rs, row) -> new StepStatus(rs.getLong("step_execution_id"), rs.getString("step_name"),
				rs.getString("status"), rs.getObject("start_time", LocalDateTime.class),
				rs.getObject("end_time", LocalDateTime.class)), executionId);
	}
}
