# Application architecture

The application runs as a single Spring Boot process. The main class starts the embedded web server and scans the base package for components.

```mermaid
flowchart LR
    Client -->|GET /api/health| MVC[Spring MVC]
    MVC --> Controller[HealthController]
    Client -->|GET /actuator/health| Actuator[Actuator health endpoint]
    Actuator --> Indicators[Registered health indicators]
    Timer[Spring TaskScheduler] -->|fixed delay| Trigger[ReportScheduler]
    Trigger --> Service[ReportService]
    Client -->|POST /api/batch/reports| ControllerJob[ReportJobController]
    ControllerJob --> Launcher[ReportJobService]
    Launcher --> JobOperator --> reportJob
    reportJob --> dataOne
    reportJob --> dataTwo
    dataOne --> process
    dataTwo --> process
    process --> write --> notify
    Launcher -->|GET status by execution ID| JobRepository
    ControllerJob --> ReportJobQueries --> Pool
    reportJob --> JobRepository
    Indicators --> Pool[HikariCP]
    JobRepository --> Pool
    Flyway --> Pool
    Pool --> DB[(PostgreSQL 17)]
    DB --> Volume[postgres_data]
```

Spring MVC serializes the controller's immutable map as JSON. The fixed response confirms the request reached the controller. It cannot detect a failed dependency. Use Actuator for the aggregate health of configured indicators. Actuator retains its default endpoint exposure.

## Design decisions

- The health feature has no business rules or persistence, so the controller needs no service or repository. A direct unit test checks the response and MockMvc tests verify routing and serialization through the Spring context.
- Java 27 matches the development JDK. Targeting it requires Java 27 or newer to run the compiled classes. The build uses no preview features.

## Database startup

```mermaid
sequenceDiagram
    participant Boot as Spring Boot
    participant Compose as Docker Compose
    participant DB as PostgreSQL 17
    participant Flyway
    Boot->>Compose: Start or reuse local services
    Compose->>DB: Check readiness with pg_isready
    Compose-->>Boot: Supply JDBC connection details
    Boot->>Flyway: Validate and migrate
    Flyway->>DB: Apply pending SQL and record history
    Boot->>Boot: Initialize JDBC Batch infrastructure
    Note over DB: start-only leaves PostgreSQL running
```

The application runs on the host. Compose binds PostgreSQL to loopback and mounts a named volume at `/var/lib/postgresql/data`. HikariCP pools JDBC connections. Spring manages JDBC transactions for Batch metadata. Direct JDBC fits the existing Batch schema without adding entity mappings or JPA.

## Batch metadata and application data

```mermaid
erDiagram
    BATCH_JOB_INSTANCE ||--o{ BATCH_JOB_EXECUTION : attempts
    BATCH_JOB_EXECUTION ||--o{ BATCH_JOB_EXECUTION_PARAMS : parameters
    BATCH_JOB_EXECUTION ||--o| BATCH_JOB_EXECUTION_CONTEXT : state
    BATCH_JOB_EXECUTION ||--o{ BATCH_STEP_EXECUTION : steps
    BATCH_STEP_EXECUTION ||--o| BATCH_STEP_EXECUTION_CONTEXT : state
```

Flyway owns the public schema. V1 uses Spring Batch Core 6.1.1's PostgreSQL script, including its three ID sequences. V2 reserves an independent `report_execution` table for application results. The simulation never writes to it. Spring SQL and Batch schema initializers are disabled. Keep applied migrations immutable and review upstream upgrade scripts when changing Batch versions.

Boot configures the JDBC JobRepository. Automatic job startup and scheduling are independently disabled by default.

The `batch` package defines `reportJob`. A new launch uses a fresh identifying UUID parameter called `requestId`. The JobOperator submits work to a two-thread job pool. A separate four-thread data pool lets both jobs wait for their parallel branches without blocking the workers that execute those branches. Both branches must succeed before the sequential steps run.

Start and restart return HTTP 202. GET reads execution status from JobRepository. Only the latest FAILED execution can be restarted. Spring Batch reuses identifying parameters and skips completed steps, including successful parallel siblings. A simulated failure throws an exception, so downstream work stops. A hard JVM termination may leave a STARTED record requiring manual reconciliation.

Each service implements its own delay and failure simulation inside `run`. The services share configuration values so each operation can evolve independently while using the same demo settings. ReportTasklet invokes the service, logs timing, restores the interrupt flag on interruption and propagates exceptions to Spring Batch.

A resourceless step transaction avoids holding a JDBC connection during long sleeps. The JDBC repository still persists Batch metadata. Real writes would need transaction and idempotency decisions, and intermediate data must survive restarts. The separate scheduler retains its original ReportService and timing.

Full-context tests activate the test profile, disable Compose and use a Spring-managed PostgreSQL 17 Testcontainer per cached context. Service connection details point Flyway and JDBC at the temporary database. Unit tests require no database.

## Monitoring and recovery

ReportJobQueries uses read-only JDBC queries against the Spring Batch metadata tables. It ranks attempts within each report instance by creation time and execution ID before filtering for FAILED. This keeps superseded failures out of the recovery list. History retains every attempt, while step details belong to just one execution. The restart operation rechecks eligibility because the list can change between requests. Review these queries alongside metadata migrations when upgrading Spring Batch.

## Scheduled reports

Scheduling defaults to off. `ReportProperties` binds and validates durations at startup. When scheduling is enabled, `ReportSchedulingConfiguration` enables Spring's scheduled method discovery and registers the trigger. Disabling it leaves the service and HTTP endpoints available.

```mermaid
sequenceDiagram
    participant Spring as Spring TaskScheduler
    participant Trigger as ReportScheduler
    participant Service as ReportService
    loop While enabled
        Spring->>Trigger: trigger()
        Trigger->>Service: generateReport()
        Service->>Service: Log start, simulate 3s, log completion
        Service-->>Trigger: Return
        Trigger-->>Spring: Return
        Note over Spring: Wait 10s after return
    end
```

Spring Boot manages a ThreadPoolTaskScheduler with one platform thread by default and shuts it down with the application context. The first invocation has no intentional delay. The scheduler calls the service synchronously, so the simulated sleep occupies that worker and could delay other scheduled tasks. Tomcat handles HTTP requests on separate threads. Asynchronous dispatch would start the delay before the report finished.

Each invocation correlates logs with a UUID. UTC timestamps show when work occurred, while a monotonic clock measures elapsed time. An interruption restores the interrupt flag and logs a warning. Unexpected runtime failures are logged and rethrown to Spring's recurring task error handler, which normally allows subsequent runs.

Each application instance schedules its own reports. Multiple replicas can duplicate work. The `scheduler` package calls the shared `report` service directly, bypassing Batch metadata. Scheduled and manually launched reports can run concurrently.

Unit tests use zero processing time or a pre-interrupted thread. Integration tests capture the registered callback with a mock TaskScheduler and invoke it directly. Health tests disable scheduling.
