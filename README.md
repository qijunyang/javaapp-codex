# javaapp-codex

A Java report generation learning project using Spring Boot 4.2.1, PostgreSQL 17 and Spring Batch. Start a report manually through REST or enable the independent scheduler. Neither runs automatically by default.

## Run and restart a five-step Batch job

The two data services run concurrently. Once both succeed, processing, writing and notification run in sequence. Each service prints its own demo message. No files are written or notifications sent. To see all five messages immediately, set both batch delays to `0s` and the failure probability to `0` before startup.

By default, each service waits **5 to 50 seconds** and has a 20% chance of failing. With the first two steps running in parallel, a successful first attempt takes roughly 20 to 200 seconds. For a quicker demo without failures, set these environment variables in PowerShell before starting the server:

```powershell
$env:REPORT_BATCH_MINDELAY = '1s'
$env:REPORT_BATCH_MAXDELAY = '2s'
$env:REPORT_BATCH_FAILUREPROBABILITY = '0'
```

Each service independently picks and logs a delay between `report.batch.min-delay` and `report.batch.max-delay`, waits, then checks `report.batch.failure-probability`. Use 0 for guaranteed simulation success or 1 to fail both data steps. Restart the server after changing configuration.

Start the server using the build instructions below. In a second PowerShell terminal, run:

```powershell
$url = 'http://localhost:8080/api/batch/reports'
$run = Invoke-RestMethod -Method Post -Uri $url
$run
Invoke-RestMethod -Uri "$url/$($run.executionId)"
```

On macOS or Linux, use `curl -i -X POST http://localhost:8080/api/batch/reports`, then GET the path in the response's `Location` header.

POST returns HTTP 202 with an execution ID and current status. Repeat the GET command to check progress. Look for START, SUCCESS and FAILED in the logs with the same execution ID and step name. A split waits for both branches to finish, even if one fails early.

Once the latest execution is FAILED, restart that instance rather than submitting another new job:

```powershell
$run = Invoke-RestMethod -Method Post -Uri "$url/$($run.executionId)/restart"
Invoke-RestMethod -Uri "$url/$($run.executionId)"
```

The restart returns HTTP 202 with a new execution ID. Completed steps are skipped. Retried services draw fresh delays and may fail again. Unknown IDs return 404. Restarting a completed, running or superseded execution returns 409. A fresh POST to the base URL always creates a new instance.

Spring Batch persists execution metadata. The simulation writes no report files or rows to `report_execution`. To inspect runs in PostgreSQL:

```sql
SELECT j.job_name, e.job_execution_id, e.status, s.step_name, s.status AS step_status
FROM batch_job_instance j
JOIN batch_job_execution e USING (job_instance_id)
LEFT JOIN batch_step_execution s USING (job_execution_id)
ORDER BY e.job_execution_id DESC;
```

## Monitor and recover reports

All four GET endpoints return JSON arrays. Use the execution ID for step details and restart, and the stable job instance ID for history.

| Path | Result |
| --- | --- |
| `/api/batch/reports` | Latest execution per report instance, newest execution first |
| `/api/batch/reports/failed` | Instances whose latest execution failed |
| `/api/batch/reports/{executionId}/steps` | Steps recorded for that attempt only, in step execution ID order |
| `/api/batch/reports/instances/{jobInstanceId}/executions` | All attempts for one instance, newest first |

The first two endpoints accept `?page=0&size=20` (defaults). Pages start at zero and size must be 1–100. An empty page returns `[]`. Unknown execution or instance IDs return 404. The initial attempt has `restartCount=0`. A failed step in each parallel branch can produce two entries in `failedSteps`.

```powershell
$url = 'http://localhost:8080/api/batch/reports'
$failed = Invoke-RestMethod "$url/failed"
$failed | Format-Table jobInstanceId, executionId, failedSteps, restartCount
if ($failed.Count -gt 0) {
    $item = $failed[0]
    Invoke-RestMethod "$url/$($item.executionId)/steps"
    Invoke-RestMethod "$url/instances/$($item.jobInstanceId)/executions"
}
```

After reviewing the failure, use the restart POST above with the selected execution ID. If another caller has already restarted it, refresh the list after HTTP 409.

## Scheduled reports

Scheduling is off by default. When enabled, the first report starts at startup. It takes about three seconds, then Spring waits ten seconds after completion. Watch the console for starts roughly 13 seconds apart.

| Property in `src/main/resources/application.properties` | Default | Purpose |
| --- | --- | --- |
| `report.scheduling.enabled` | `false` | Set to `true` to enable automatic reports |
| `report.scheduling.fixed-delay` | `10s` | Positive wait after each run |
| `report.processing-duration` | `3s` | Simulated work, can be `0ms` |

Edit the properties and restart, or override them when launching the packaged JAR. For example, append `--report.processing-duration=500ms --report.scheduling.fixed-delay=2s` to the Java command below. To check disabled mode, append `--report.scheduling.enabled=false` and verify that health requests succeed without report logs.

Example console messages (ID shortened):

```text
Report started reportId=42ab startTime=2026-12-25T16:00:00Z thread=scheduling-1
Report completed reportId=42ab startTime=2026-12-25T16:00:00Z endTime=2026-12-25T16:00:03Z durationMs=3000 thread=scheduling-1
```

## Build and run

Install JDK 27 and point `JAVA_HOME` to its installation directory. Start Docker Desktop with Linux containers and the Compose plugin. The Maven Wrapper downloads Maven and dependencies on first use. Integration tests use disposable PostgreSQL 17 Testcontainers with Compose disabled. Docker must be running for the full suite.

Run these commands from the repository root. The version check should show Java 27.

| Task | Windows PowerShell | macOS / Linux |
| --- | --- | --- |
| Check Java and Maven | `.\mvnw.cmd --version` | `sh mvnw --version` |
| Run unit and integration tests | `.\mvnw.cmd test` | `sh mvnw test` |
| Test and package | `.\mvnw.cmd clean verify` | `sh mvnw clean verify` |
| Start the server | `.\mvnw.cmd spring-boot:run` | `sh mvnw spring-boot:run` |

## Local PostgreSQL

Use the Maven start command above from the repository root. Spring Boot starts PostgreSQL via Compose, discovers its connection settings and runs Flyway. Stop the application with Ctrl+C. The database stays running because the lifecycle is `start-only`.

Connect to `127.0.0.1:5432/reportdb` as `report_user` with the development-only password `local_report_dev`. Override `POSTGRES_PORT`, `POSTGRES_DB`, `POSTGRES_USER` and `POSTGRES_PASSWORD` in an untracked root `.env` before first startup. The database initializes credentials only on an empty volume.

```sh
docker compose ps
docker compose exec postgres psql -U report_user -d reportdb -c "\dt"
docker compose exec postgres psql -U report_user -d reportdb -c "SELECT version, success FROM flyway_schema_history ORDER BY installed_rank"
docker compose exec postgres psql -U report_user -d reportdb -c "SELECT count(*) FROM batch_job_execution"
```

Expect migrations 1 and 2 and zero job executions on a fresh database. Stop PostgreSQL with `docker compose stop`. The named `postgres_data` volume persists across container recreation. Avoid `docker compose down -v` because it deletes the volume.

If startup fails, check `docker info`, `docker compose version` and `docker compose logs postgres`. For a port conflict, set `POSTGRES_PORT=5433` before starting Compose. For Flyway checksum failures, restore the applied script and add a new versioned migration.

For an external database or the packaged JAR, set `SPRING_DOCKER_COMPOSE_ENABLED=false`, `SPRING_DATASOURCE_URL` (for example `jdbc:postgresql://127.0.0.1:5432/reportdb`), `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD`. Ensure PostgreSQL is running before executing `java -jar target/javaapp-codex-0.0.1-SNAPSHOT.jar`. The packaged JAR excludes Compose support.

## Check health

In another terminal, run the following commands. Use `curl.exe` in Windows PowerShell.

```sh
curl http://localhost:8080/api/health
curl http://localhost:8080/actuator/health
```

Both should return HTTP 200 on a healthy local instance. The custom endpoint returns exactly `{"status":"UP"}`. Actuator evaluates registered health indicators and may include health groups such as `liveness` and `readiness` alongside the status.

Spring reads defaults from `src/main/resources/application.properties`. Set the `SERVER_PORT` environment variable before starting to override port 8080.

## Project layout

Application code lives under `src/main/java/com/demo/javaappcodex`, with matching tests under `src/test/java`. See the [architecture notes](docs/architecture.md) for request flow and design decisions.
