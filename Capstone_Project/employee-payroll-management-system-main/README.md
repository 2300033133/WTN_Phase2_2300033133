# Employee Management and Payroll System

A full-stack Employee Management and Payroll System developed using **React.js, Java Spring Boot, Spring Security, JWT, MySQL, and Microservices**. The application helps organizations manage employee information, departments, attendance, leave requests, salary structures, payroll processing, payslips, and reports.

## 1. Project Overview

The Employee Management and Payroll System provides a centralized platform for managing employee-related operations.

The application supports role-based access for administrators, HR personnel, and employees. It includes authentication, employee management, attendance tracking, leave management, payroll generation, payslip access, and reporting.

The project follows a microservices-oriented architecture, with core business functionality maintained in the backend and selected services separated into independent applications.

## 2. Technologies Used

### Frontend
- React.js
- Vite
- JavaScript
- Tailwind CSS
- Axios
- React Router

### Backend
- Java 21
- Spring Boot 3
- Spring Security 6
- JWT Authentication
- Spring Data JPA
- Hibernate
- JdbcTemplate
- Bean Validation
- Lombok
- Maven

### Database
- MySQL 8

### Microservices and Communication
- Spring Boot Microservices
- Spring Cloud Gateway
- Netflix Eureka Service Discovery
- Apache Kafka

### API Documentation and Testing
- Swagger / OpenAPI
- Postman
- JUnit
- Mockito

### Containerization
- Docker
- Docker Compose

## 3. Project Structure

```text
employee-payroll-management-system-main/
|
|-- api-gateway/
|-- attendance-service/
|-- backend/
|-- department-service/
|-- employee-service/
|-- eureka-server/
|-- frontend/
|-- notification-service/
|-- user-service/
|
|-- docker-compose.yml
|-- .env.example
|-- .gitignore
|-- DEMO-LOGIN.md
|-- postman_collection.json
|-- README.md
```

**Note:** The `.env` file contains local environment configuration and should not be committed to GitHub. Use `.env.example` as a reference when configuring the application.

## 4. Main Features

### Authentication and Authorization
- User registration and login.
- JWT-based authentication.
- Role-based access control.
- Secure API endpoints.
- Different access permissions for Admin, HR, and Employee roles.

### Employee Management
- Add and manage employee information.
- View employee details.
- Update employee profiles.
- Manage employee records.

### Department Management
- Create and manage departments.
- View department information.
- Associate employees with departments.

### Attendance Management
- Employee attendance tracking.
- Check-in and check-out operations.
- Attendance history.
- Attendance status management.
- Approved leave reflected as `ON_LEAVE` where applicable.

### Leave Management
- Apply for leave.
- View personal leave history.
- View pending leave requests.
- Approve or reject leave requests.
- Maintain leave status.

### Salary Structure Management
- Maintain employee salary structures.
- View salary structure history.
- Manage salary-related information.
- Support effective-dated salary structures.

### Payroll Management
- Generate monthly payroll.
- Calculate gross salary and deductions.
- Calculate net salary.
- Use the applicable salary structure for payroll calculations.
- Include approved leave in attendance and paid-day calculations.
- Prevent duplicate payroll generation for the same employee and month.
- View payroll history.
- Generate and download payslips in PDF format.

### Reports
- Monthly payroll reports.
- Department salary reports.
- Attendance reports.
- Top-paid employee reports.

## 5. Application Architecture

The application uses a microservices-oriented architecture.

| Component | Responsibility |
|---|---|
| Frontend | React-based user interface |
| API Gateway | Central entry point for API requests |
| Eureka Server | Service discovery |
| Backend | Core business operations and APIs |
| User Service | User-related operations |
| Employee Service | Employee-related operations |
| Department Service | Department-related operations |
| Attendance Service | Attendance-related operations |
| Notification Service | Notification-related operations |
| MySQL | Persistent application data |
| Kafka | Event-based communication |

Some business functionality is maintained in the main backend, while selected services are separated as part of the staged microservices architecture. The architecture is intended to support further service separation and independent deployment.

### Service Ownership and Migration Status

The application uses a staged microservices architecture. The main backend continues to handle core business functionality, while selected services run as independent applications.

The API Gateway provides the central entry point and routes API requests to their configured services. Department functionality retains its existing backend routing configuration where the corresponding migration has not been completed.

The Attendance Service is deployed separately, but the configured attendance ownership determines which application handles attendance requests. Its independent ownership and event-processing migration remain part of the planned improvements.

This approach allows the application to support existing business functionality while progressively moving responsibilities into independent services.

## 6. Running the Application

### Prerequisites

Install the following software before running the application:

- Java 21
- Maven 3.10 or later
- Node.js and npm
- MySQL 8
- Docker Desktop
- Git

### Environment Configuration

1. Clone or download the repository.
2. Open the project root directory.
3. Create a local `.env` file using `.env.example` as a reference.
4. Configure the required database credentials, JWT secret, and internal service credentials.
5. Make sure the `.env` file is not committed to GitHub.

### Run Using Docker Compose

Open PowerShell in the project root directory.

Build and start the application:

```powershell
docker compose --env-file .env up --build -d
```

Check the running containers:

```powershell
docker compose --env-file .env ps
```

View application logs:

```powershell
docker compose --env-file .env logs -f
```

Stop the application:

```powershell
docker compose --env-file .env down
```

### Run the Frontend Separately

Navigate to the frontend directory:

```powershell
cd frontend
```

Install dependencies:

```powershell
npm install
```

Start the development server:

```powershell
npm run dev
```

Use the frontend URL configured by the Vite development server.

## 7. Application URLs and Ports

The following ports are configured in the Docker Compose setup:

| Component | Port |
|---|---:|
| Frontend | 3000 |
| API Gateway | 8081 |
| Backend | 8082 |
| Notification Service | 8083 |
| User Service | 8084 |
| Employee Service | 8085 |
| Department Service | 8086 |
| Attendance Service | 8087 |
| Eureka Server | 8761 |
| MySQL | 3307 |

### Important URLs

**Frontend**

```text
http://localhost:3000
```

**Swagger API Documentation**

```text
http://localhost:8081/swagger-ui/index.html
```

**Eureka Dashboard**

```text
http://localhost:8761
```

## 8. API Testing

The application provides REST APIs for authentication, employee management, departments, attendance, leave management, salary structures, payroll, and reports.

API endpoints can be tested using Swagger UI or Postman.

### Swagger

Open:

```text
http://localhost:8081/swagger-ui/index.html
```

Use the Authorize option to provide the JWT access token when testing secured endpoints.

### Example API Operations

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/auth/login` | User login |
| POST | `/api/auth/register` | User registration |
| GET | `/api/leaves/my-leaves` | View personal leave history |
| GET | `/api/leaves/pending` | View pending leave requests |
| POST | `/api/leaves/apply` | Apply for leave |
| PUT | `/api/leaves/{leaveId}/approve` | Approve leave |
| PUT | `/api/leaves/{leaveId}/reject` | Reject leave |
| GET | `/api/attendance/history/{employeeId}` | View attendance history |
| GET | `/api/payroll/my-history` | View personal payroll history |
| GET | `/api/salary-structures/employee/{employeeId}` | View employee salary history |
| POST | `/api/payroll/generate` | Generate payroll |
| GET | `/api/payroll/{payrollId}/payslip` | Download payslip |
| GET | `/api/reports/monthly-payroll` | View monthly payroll report |
| GET | `/api/reports/department-salary` | View department salary report |
| GET | `/api/reports/attendance` | View attendance report |
| GET | `/api/reports/top-paid-employees` | View top-paid employees |

**Note:** Secured endpoints require valid authentication and appropriate role permissions. Refer to Swagger UI for the complete API request and response details.

## 9. Security and Design

The application includes the following security and design practices:

- JWT-based authentication.
- Spring Security for API protection.
- Role-based authorization.
- Password hashing.
- Input validation using Bean Validation.
- Centralized exception handling.
- RESTful API design.
- JPA and Hibernate for database persistence.
- Pagination for supported listing APIs.
- Environment-based configuration for sensitive values.
- Separation of frontend, backend, and service responsibilities.

## 10. Future Enhancements

The following improvements can be considered for future development and production readiness:

- Integrate actual email delivery for the forgot-password workflow. The reset token is currently generated but is not emailed.
- Introduce refresh-token rotation or a token revocation mechanism for stronger session management.
- Add MySQL integration testing using Testcontainers. Existing persistence and workflow tests use H2.
- Replace illustrative tax calculations with applicable jurisdiction-specific payroll rules.
- Improve the frontend with loading skeletons, toast notifications, and enhanced role-based dashboards.
- Introduce a transactional outbox pattern for more reliable event publishing.
- Complete and verify the remaining microservice migrations.
- Further strengthen internal service security and database access permissions.

## 11. Author

**Made with love by Vyshnavi**