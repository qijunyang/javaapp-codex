# Repository guidelines

This Java report generation project is for learning Spring Boot, Spring Scheduler, Spring Batch, and AWS services. Keep the code easy to follow and the design choices easy to explain.

## Technology

- Use Java 27 and a stable Spring Boot release that supports Java 27.
- Use the Maven Wrapper for builds and tests. Run `./mvnw` on Unix-like systems or `.\mvnw.cmd` on Windows.
- When database persistence is required, use PostgreSQL and run it locally with Docker Compose.

## Design and planning

- Before significant changes, outline an implementation plan covering the intended behavior, affected components, and verification steps.
- Follow clean architecture and SOLID principles. Keep report generation logic independent of scheduling, batch orchestration, persistence, and AWS clients.
- Keep the design proportional to the problem. Introduce abstractions when they clarify responsibilities or make testing easier.
- Explain important technical decisions, the alternatives considered, and the tradeoffs involved.

## Testing and documentation

- Write unit and integration tests for new functionality. Test report logic in isolation and verify interactions with infrastructure in integration tests.
- After implementation, run the unit and integration tests using the Maven Wrapper. Report the results and identify any tests that could not run.
- Keep `README.md` current with setup, configuration, build, test, and run instructions.
- Update architecture documentation when component responsibilities, data flows, or infrastructure decisions change.

## Approval requirements

- Obtain explicit user approval before committing changes.
- Obtain explicit user approval before deploying AWS resources.
