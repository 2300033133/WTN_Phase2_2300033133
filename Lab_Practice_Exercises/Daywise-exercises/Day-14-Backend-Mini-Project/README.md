# Day 14: Backend Mini Project

## Purpose

Combines Eureka discovery, an API gateway, and student, course, and marks services into a backend mini project.

## Modules

- Eureka server: 8761
- API gateway: 8080
- Student service: 8081
- Course service: 8082
- Marks service: 8083

## Run

Run each module in `src/` in a separate terminal:

```powershell
mvn spring-boot:run
```

Set `DB_USERNAME` and `DB_PASSWORD`, and create the required MySQL databases.
