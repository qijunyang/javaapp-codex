# javaapp-codex

A Java report generation learning project. The first milestone provides a Spring Boot 4.2.1 web application with two health endpoints. Report generation, scheduling, Spring Batch, PostgreSQL and AWS integration are planned for later milestones.

## Build and run

Install JDK 27 and point `JAVA_HOME` to its installation directory. The Maven Wrapper downloads Maven and dependencies on first use. No database or cloud account is required.

Run these commands from the repository root. The version check should show Java 27.

| Task | Windows PowerShell | macOS / Linux |
| --- | --- | --- |
| Check Java and Maven | `.\mvnw.cmd --version` | `sh mvnw --version` |
| Run unit and integration tests | `.\mvnw.cmd test` | `sh mvnw test` |
| Test and package | `.\mvnw.cmd clean verify` | `sh mvnw clean verify` |
| Start the server | `.\mvnw.cmd spring-boot:run` | `sh mvnw spring-boot:run` |

After packaging, you can also run `java -jar target/javaapp-codex-0.0.1-SNAPSHOT.jar`. Stop the server with Ctrl+C.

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
