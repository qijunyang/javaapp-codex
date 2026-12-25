# Application architecture

The application runs as a single Spring Boot process. The main class starts the embedded web server and scans the base package for components.

```mermaid
flowchart LR
    Client -->|GET /api/health| MVC[Spring MVC]
    MVC --> Controller[HealthController]
    Client -->|GET /actuator/health| Actuator[Actuator health endpoint]
    Actuator --> Indicators[Registered health indicators]
```

Spring MVC serializes the controller's immutable map as JSON. The fixed response confirms the request reached the controller. It cannot detect a failed dependency. Use Actuator for the aggregate health of configured indicators. Actuator retains its default endpoint exposure.

## Design decisions

- The health feature has no business rules or persistence, so the controller needs no service or repository. A direct unit test checks the response and MockMvc tests verify routing and serialization through the Spring context.
- Java 27 matches the development JDK. Targeting it requires Java 27 or newer to run the compiled classes. The build uses no preview features.
- Future report logic should remain independent of Spring Scheduler and Spring Batch. Scheduling can trigger jobs, while batch steps can call report logic. Add PostgreSQL persistence and AWS clients at the application boundary only when required.
