# Day 10: API Gateway

## Purpose

Adds Spring Cloud Gateway routing to Eureka-based domain services.

## Modules

- Eureka server: 8761
- API gateway: 8080
- Student service: 8081
- Course service: 8082
- Marks service: 8083

The gateway routes `/api/students/**`, `/api/courses/**`, and `/api/marks/**` to registered services.

## Run

Start each module in a separate terminal:

```powershell
cd src\eureka-server
mvn spring-boot:run
```

Then run the student, course, marks, and gateway modules. Set the MySQL environment variables and create the service databases.
