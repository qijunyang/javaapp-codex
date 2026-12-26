package com.demo.javaappcodex.batch;

import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;

import com.demo.javaappcodex.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"report.batch.min-delay=0s", "report.batch.max-delay=0s",
		"report.batch.failure-probability=0"})
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
class ReportJobIntegrationTest {
	private static final String URL = "/api/batch/reports";

	@Autowired MockMvc mvc;
	@Autowired JdbcTemplate jdbc;
	@MockitoSpyBean FirstDataService first;
	@MockitoSpyBean SecondDataService second;
	@MockitoSpyBean ProcessService process;
	@MockitoSpyBean WriteService write;
	@MockitoSpyBean NotificationService notification;

	private long launch(String url) throws Exception {
		String location = mvc.perform(post(url)).andExpect(status().isAccepted())
				.andExpect(jsonPath("$.executionId").isNumber()).andReturn().getResponse().getHeader("Location");
		return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
	}

	private void finished(long id, String expected) {
		await().untilAsserted(() -> mvc.perform(get(URL + "/" + id))
				.andExpect(status().isOk()).andExpect(jsonPath("$.status").value(expected)));
	}

	@Test
	void sourcesOverlapAndDownstreamStepsRunInOrder() throws Exception {
		var barrier = new CyclicBarrier(2);
		for (ReportStepService source : java.util.List.of(first, second)) {
			doAnswer(call -> {
				barrier.await(4, TimeUnit.SECONDS);
				return call.callRealMethod();
			}).when(source).run(anyLong());
		}
		long id = launch(URL);
		finished(id, "COMPLETED");
		verify(first).run(id);
		verify(second).run(id);
		var order = inOrder(process, write, notification);
		order.verify(process).run(id);
		order.verify(write).run(id);
		order.verify(notification).run(id);
		mvc.perform(post(URL + "/" + id + "/restart")).andExpect(status().isConflict());
	}

	@ParameterizedTest
	@ValueSource(strings = {"dataOne", "dataTwo", "process", "write", "notify"})
	void restartSkipsSuccessfulWork(String step) throws Exception {
		ReportStepService service = switch (step) {
			case "dataOne" -> first;
			case "dataTwo" -> second;
			case "process" -> process;
			case "write" -> write;
			case "notify" -> notification;
			default -> throw new IllegalArgumentException(step);
		};
		doThrow(new IllegalStateException("test failure")).doCallRealMethod().when(service).run(anyLong());
		long failed = launch(URL);
		finished(failed, "FAILED");
		long retry = launch(URL + "/" + failed + "/restart");
		assertThat(retry).isNotEqualTo(failed);
		finished(retry, "COMPLETED");
		verify(service).run(retry);
		assertThat(jdbc.queryForObject("""
				select count(distinct job_instance_id) from batch_job_execution
				where job_execution_id in (?, ?)
				""", Integer.class, failed, retry)).isOne();
		assertThat(jdbc.queryForList("""
				select step_name from batch_step_execution
				where job_execution_id in (?, ?) and status='COMPLETED'
				""", String.class, failed, retry))
				.containsExactlyInAnyOrder("dataOne", "dataTwo", "process", "write", "notify");
		mvc.perform(post(URL + "/" + failed + "/restart")).andExpect(status().isConflict());
	}

	@Test
	void listsOnlyTheLatestFailureUntilRecovery() throws Exception {
		doThrow(new IllegalStateException("first"), new IllegalStateException("second"))
				.doCallRealMethod().when(process).run(anyLong());
		long firstId = launch(URL);
		finished(firstId, "FAILED");
		long secondId = launch(URL + "/" + firstId + "/restart");
		finished(secondId, "FAILED");
		long instanceId = jdbc.queryForObject(
				"select job_instance_id from batch_job_execution where job_execution_id = ?", Long.class, firstId);
		mvc.perform(get(URL + "/failed"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].jobInstanceId").value(instanceId))
				.andExpect(jsonPath("$[0].executionId").value(secondId))
				.andExpect(jsonPath("$[0].failedSteps[0]").value("process"))
				.andExpect(jsonPath("$[0].restartCount").value(1));
		mvc.perform(get(URL + "/" + secondId + "/steps"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].stepName").value("process"))
				.andExpect(jsonPath("$[0].status").value("FAILED"));
		long recovered = launch(URL + "/" + secondId + "/restart");
		finished(recovered, "COMPLETED");
		mvc.perform(get(URL + "/failed")).andExpect(jsonPath("$").isEmpty());
		mvc.perform(get(URL + "?size=1&page=0"))
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].executionId").value(recovered));
		mvc.perform(get(URL + "/instances/" + instanceId + "/executions"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$[0].restartCount").value(2))
				.andExpect(jsonPath("$[0].status").value("COMPLETED"))
				.andExpect(jsonPath("$[2].executionId").value(firstId));
	}

	@Test
	void unknownExecution() throws Exception {
		mvc.perform(get(URL + "?size=101")).andExpect(status().isBadRequest());
		mvc.perform(get(URL + "/failed?page=-1")).andExpect(status().isBadRequest());
		mvc.perform(get(URL + "/999999/steps")).andExpect(status().isNotFound());
		mvc.perform(get(URL + "/instances/999999/executions")).andExpect(status().isNotFound());
		mvc.perform(get(URL + "/999999")).andExpect(status().isNotFound());
		mvc.perform(post(URL + "/999999/restart")).andExpect(status().isNotFound());
	}
}
