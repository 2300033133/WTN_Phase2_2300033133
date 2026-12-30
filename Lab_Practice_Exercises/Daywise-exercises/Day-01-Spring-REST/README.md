# Day 01: Spring REST

## Purpose

Introduces a Spring Boot REST application for student management and demonstrates controller mappings for CRUD operations.

## Implementation

- Student CRUD operations
- Course, department, and marks controllers
- `StudentController` request mappings under `/students`
- JPA repository support
- Bean validation
- MySQL configuration through environment variables

## Run

```powershell
mvn spring-boot:run
```

The configured default is port `8080`. Set `DB_USERNAME` and `DB_PASSWORD` before starting the application.

## Test

```powershell
mvn test
```
