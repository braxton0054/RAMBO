# RAMBO

Java 25 (Eclipse Temurin LTS) + Spring Boot 4 project.

## Versions

- Java: Eclipse Temurin 25.0.5.1 (LTS), installed at `/usr/lib/jvm/temurin-25-jdk-amd64`
- Spring Boot: 4.2.1 (release)
- Build: Maven 3.10.3 (`./mvnw` wrapper and system `mvn` are aligned)

## Local development

```bash
export JAVA_HOME=/usr/lib/jvm/temurin-25-jdk-amd64
./mvnw test
./mvnw spring-boot:run
```

Open http://localhost:8081/ and http://localhost:8081/actuator/health.
The app defaults to port 8081 because port 8080 is used by code-server on this
host; override with `SERVER_PORT=8080` or `--server.port=8080` if needed.

## Build and run the jar

```bash
./mvnw clean package
java -jar target/rambo-0.0.1-SNAPSHOT.jar
```

## GitHub Pages

The static project page lives in `docs/` and is published from the `main`
branch via GitHub Pages at https://braxton0054.github.io/RAMBO/.
GitHub Pages is static hosting only, so the Spring Boot API runs locally or on
a Java server rather than on Pages.
