# Student Management

## Overview

This is the shared monolithic Spring Boot backend for the Student Management practice. It manages students, courses, departments, and marks through REST controllers and persists data in MySQL.

## Technology

- Java 17
- Spring Boot 4.2.1
- Spring Data JPA
- Spring MVC
- MySQL Connector/J
- Bean Validation
- Springdoc OpenAPI
- JUnit 5 and MockMvc
- Maven

## Structure

```text
Student-Management/
├── pom.xml
├── mvnw
├── mvnw.cmd
├── database/setup.sql
└── src/
    ├── main/java/student_management/
    ├── main/resources/application.properties
    └── test/java/student_management/
```

## Database

The application uses `jdbc:mysql://localhost:3306/student_db`. Set credentials with environment variables:

```powershell
$env:DB_USERNAME="root"
$env:DB_PASSWORD="your_mysql_password"
```

The optional `database/setup.sql` file contains the local database setup.

## Run

```powershell
mvn spring-boot:run
```

The application uses port 8080 when no override is configured.

## API

Main endpoints include:

```text
GET    /students
GET    /students/{id}
POST   /students
PUT    /students/{id}
DELETE /students/{id}
GET    /students/search/{name}
GET    /courses
GET    /departments
GET    /marks
```

With the application running:

- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

## Test

```powershell
mvn test
mvn clean package
```
