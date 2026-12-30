# Day 11: Resilience4J

## Purpose

Adds Eureka discovery, OpenFeign, load balancing, and Resilience4J circuit-breaker dependencies.

## Modules

- Eureka server: 8761
- Student service: 8081
- Course service: 8082

## Run

Start Eureka and each service in separate terminals:

```powershell
cd src\eureka-server
mvn spring-boot:run
```

Set `DB_USERNAME` and `DB_PASSWORD`, and create `student_service_db` and `course_service_db`.
