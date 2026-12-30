# Day 06: API Documentation

## Purpose

Documents the Spring REST API with Springdoc OpenAPI and Swagger UI.

## Implementation

- `springdoc-openapi-starter-webmvc-ui`
- Student and supporting REST controllers
- JPA and MySQL configuration
- JUnit and MockMvc tests

## Run

```powershell
mvn spring-boot:run
```

After startup:

- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

Spring Boot project in `src/` (the final shared backend, so it includes work from other days).
Run from this folder: `mvn spring-boot:run`. Output is in `screenshots/`.
