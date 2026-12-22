
# RAMOBO

Java 25 (Eclipse Temurin LTS) + Spring Boot 4 project for the RAMOBO school management SaaS.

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

## Domain and hosting

- Official main domain: **https://mtandaolabs.com** (single domain, no school subdomains).
- Static project page lives in `docs/`, served at the main domain via Caddy on the native Ubuntu VPS and also published from `main` via GitHub Pages at https://braxton0054.github.io/RAMBO/.
- GitHub Pages is static hosting only, so the Spring Boot API runs locally or on the Java server rather than on Pages.
