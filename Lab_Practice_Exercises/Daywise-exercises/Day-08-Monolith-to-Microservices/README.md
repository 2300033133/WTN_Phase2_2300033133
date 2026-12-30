# Day 08: Monolith to Microservices

## Purpose

Separates the monolithic student domain into independent student, course, and marks service modules.

## Modules

```text
src/
├── student-service/ port 8081
├── course-service/  port 8082
└── marks-service/   port 8083
```

## Run

Run each service in a separate terminal:

```powershell
cd src\student-service
mvn spring-boot:run
```

Repeat in `course-service` and `marks-service`. Set `DB_USERNAME` and `DB_PASSWORD`, and create the three service databases.
