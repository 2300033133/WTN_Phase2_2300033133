# Day 07: Microservices

## Purpose

Introduces separate Eureka, student, course, marks, and API gateway modules. The student and marks services also include Kafka configuration.

## Modules

```text
src/
├── eureka-server/   port 8761
├── student-service/ port 8081
├── course-service/  port 8082
├── marks-service/   port 8083
└── api-gateway/     port 8080
```

## Run

Start each module in a separate terminal:

```powershell
cd src\eureka-server
mvn spring-boot:run
```

Repeat for `student-service`, `course-service`, `marks-service`, and `api-gateway`.

Configure `DB_USERNAME` and `DB_PASSWORD` and create `student_service_db`, `course_service_db`, and `marks_service_db`. Kafka is configured to use `KAFKA_BOOTSTRAP_SERVERS`, defaulting to `localhost:19092`.
