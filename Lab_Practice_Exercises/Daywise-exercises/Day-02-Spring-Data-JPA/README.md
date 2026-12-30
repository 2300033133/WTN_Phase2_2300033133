# Day 02: Spring Data JPA

## Purpose

Adds Spring Data JPA persistence to the Spring REST student application.

## Implementation

- JPA entity classes
- JpaRepository interfaces
- MySQL connection through `student_db`
- CRUD repository operations
- JPA application configuration
- JUnit and MockMvc test sources

## Run

```powershell
mvn spring-boot:run
```

Set `DB_USERNAME` and `DB_PASSWORD` and ensure that MySQL is available at `localhost:3306`.

Spring Boot project in `src/` (the final shared backend, so it includes work from other days).
Run from this folder: `mvn spring-boot:run`. Output is in `screenshots/`.
