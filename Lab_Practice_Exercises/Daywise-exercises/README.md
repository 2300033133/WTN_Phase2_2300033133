# WTN Full Stack Practice

This repository contains the Wipro TalentNext Full Stack practice exercises for Spring Boot, microservices, React, TypeScript, and Angular. Each day has its own folder and source implementation.

## Technology Stack

- Java 17 and Java 21
- Spring Boot and Spring Data JPA
- Spring Cloud, Eureka, OpenFeign, API Gateway, and Resilience4J
- Apache Kafka
- MySQL
- Maven
- React 19 and React Router
- Vite
- Node.js
- TypeScript
- Angular CLI source template

## Folder Structure

```text
Lab_Practice_Exercises/
└── Daywise-exercises/
    ├── Student-Management/
    ├── Day-01-Spring-REST/
    ├── Day-02-Spring-Data-JPA/
    ├── Day-03-JPA-Advanced/
    ├── Day-04-Exception-Handling/
    ├── Day-05-Spring-Testing/
    ├── Day-06-API-Documentation/
    ├── Day-07-Microservices/
    ├── Day-08-Monolith-to-Microservices/
    ├── Day-09-Eureka-OpenFeign/
    ├── Day-10-API-Gateway/
    ├── Day-11-Resilience4J/
    ├── Day-12-Kafka/
    ├── Day-13-GenAI-Evaluation/
    ├── Day-14-Backend-Mini-Project/
    ├── Day-15-React-Components/
    ├── Day-16-React-Props-State/
    ├── Day-17-React-Events-Refs-Lifecycle/
    ├── Day-18-React-Forms/
    ├── Day-19-React-HOC-RenderProps/
    ├── Day-20-React-Context-Router/
    ├── Day-21-React-Routing-NodeJS/
    ├── Day-22-React-Backend-Integration/
    ├── Day-23-React-Mini-Project/
    ├── Day-24-TypeScript/
    ├── Day-25-Angular-CLI/
    └── Capstone-Project/
```

The separate `Capstone_Project/employee-payroll-management-system-main/` directory is also included in this repository and contains the Employee Payroll Management System capstone.

## Day-wise Practicals

| Day | Practical | Main implementation |
|---|---|---|
| 01 | Spring REST | Spring Boot REST application with student CRUD and additional course, department, and marks controllers |
| 02 | Spring Data JPA | JPA entities and repository-based persistence |
| 03 | JPA Advanced | Advanced JPA mappings and repository query behavior |
| 04 | Exception Handling | Validation and centralized REST exception handling |
| 05 | Spring Testing | JUnit and MockMvc controller tests |
| 06 | API Documentation | Springdoc OpenAPI/Swagger configuration |
| 07 | Microservices | Eureka, student, course, marks, and API gateway modules |
| 08 | Monolith to Microservices | Separate student, course, and marks service modules |
| 09 | Eureka and OpenFeign | Service discovery and declarative inter-service calls |
| 10 | API Gateway | Gateway routing for the Eureka-based microservices |
| 11 | Resilience4J | Eureka with student/course services and circuit-breaker support |
| 12 | Kafka | Eureka, student, and marks services with Kafka event configuration |
| 13 | GenAI Evaluation | REST test scenarios, SQL checks, debugging notes, and evaluation guidance |
| 14 | Backend Mini Project | Combined gateway, Eureka, student, course, and marks services |
| 15 | React Components | Functional components, layout, and reusable student components |
| 16 | React Props and State | Props, state, counters, search, and marks calculation |
| 17 | React Events, Refs, and Lifecycle | Events, refs, hooks, and class lifecycle examples |
| 18 | React Forms | Controlled and uncontrolled forms with validation |
| 19 | React HOC and Render Props | Higher-order components, render props, and class component examples |
| 20 | React Context and Router | Context authentication and nested React routes |
| 21 | React Routing and Node.js | React Router application with a Node.js HTTP server on port 3000 |
| 22 | React and Backend Integration | React CRUD data access through a Vite `/api` proxy |
| 23 | React Mini Project | Combined routing, context, forms, state, and backend integration |
| 24 | TypeScript | Classes, interfaces, inheritance, arrays, loops, and functions |
| 25 | Angular CLI | Angular source-template files and API proxy configuration |

## Prerequisites

- JDK 17 or JDK 21, based on the selected practical
- Maven
- MySQL 8 or a compatible MySQL server
- Node.js and npm
- TypeScript or `npx` for the Day 24 example
- Angular CLI for the Day 25 source template
- Apache Kafka only for the Kafka-enabled practicals

Set the MySQL environment variables used by Spring:

```powershell
$env:DB_USERNAME="root"
$env:DB_PASSWORD="your_mysql_password"
```

Create the databases referenced by the modules you start. At minimum, the monolithic applications use `student_db`. Microservice examples use `student_service_db`, `course_service_db`, and `marks_service_db`.

## Running a Spring Boot Practical

For a standalone application:

```powershell
cd Lab_Practice_Exercises\Daywise-exercises\Day-01-Spring-REST
mvn spring-boot:run
```

The application uses port 8080 unless an `application.properties` file specifies another port.

For the Student Management backend:

```powershell
cd Lab_Practice_Exercises\Daywise-exercises\Student-Management
mvn spring-boot:run
```

For a multi-module practical, run each Spring service in a separate terminal. For example:

```powershell
cd Lab_Practice_Exercises\Daywise-exercises\Day-14-Backend-Mini-Project\src\eureka-server
mvn spring-boot:run

cd Lab_Practice_Exercises\Daywise-exercises\Day-14-Backend-Mini-Project\src\student-service
mvn spring-boot:run

cd Lab_Practice_Exercises\Daywise-exercises\Day-14-Backend-Mini-Project\src\course-service
mvn spring-boot:run

cd Lab_Practice_Exercises\Daywise-exercises\Day-14-Backend-Mini-Project\src\marks-service
mvn spring-boot:run

cd Lab_Practice_Exercises\Daywise-exercises\Day-14-Backend-Mini-Project\src\api-gateway
mvn spring-boot:run
```

Typical service ports are:

- Eureka: 8761
- API Gateway: 8080
- Student Service: 8081
- Course Service: 8082
- Marks Service: 8083

## Running a React Practical

```powershell
cd Lab_Practice_Exercises\Daywise-exercises\Day-23-React-Mini-Project
npm install
npm run dev
```

Replace the folder name for another React practical. Vite projects provide `dev` and `build` scripts; they do not contain a configured test script.

Day 21 also includes a Node.js server:

```powershell
cd Lab_Practice_Exercises\Daywise-exercises\Day-21-React-Routing-NodeJS
node server.js
```

The server listens on `http://localhost:3000`.

## Running TypeScript and Angular Examples

Day 24:

```powershell
cd Lab_Practice_Exercises\Daywise-exercises\Day-24-TypeScript
npx -p typescript tsc src\students.ts
node src\students.js
```

Day 25 is a source template, not a complete standalone Angular project. Create an Angular application and copy `src/main.ts`, `src/app/app.ts`, `src/app/student.service.ts`, and `proxy.conf.json` into the new project as described in that day's README.

## Database Configuration

Standalone applications use:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/student_db
spring.datasource.username=${DB_USERNAME}
spring.datasource.password=${DB_PASSWORD}
spring.jpa.hibernate.ddl-auto=update
```

Microservice modules use separate `student_service_db`, `course_service_db`, and `marks_service_db` URLs. Verify the exact module settings in `src/main/resources/application.properties` before starting the service.

## API Testing

Start the Student Management backend, then use Swagger UI when available:

- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

Example endpoints implemented by the monolith:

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

Example request:

```powershell
Invoke-RestMethod -Method Get -Uri "http://localhost:8080/students"
```

For POST requests, use Postman or PowerShell and the JSON fields required by the current controller and entity.

## Build and Test

Build or test a standalone Maven project:

```powershell
mvn clean test
mvn clean package
```

Build a Vite project:

```powershell
npm run build
```

Tests are Maven JUnit/MockMvc tests in projects that contain `src/test`. The React package scripts contain build and development commands, but no configured test command.

## Capstone

`Capstone-Project/` is a full-stack Student Management practice capstone with a Spring Boot/MySQL backend and a React/Vite frontend. The backend CRUD API runs on port 8080, and the frontend uses Vite's default development port.

