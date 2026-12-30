# Employee Payroll Management System (Enterprise Edition)

A full-stack Employee Payroll Management System.

**Backend:** Java 21 · Spring Boot 3 · Spring Security 6 · JWT · Spring Data JPA (Hibernate) · JdbcTemplate · MySQL 8 · Maven · Lombok · Bean Validation · Swagger/OpenAPI
**Frontend:** React (Vite) · Tailwind CSS · Axios · React Router

---

## ⚠️ Scope Note (read this first)

The repository includes separately deployable EmployeeService, DepartmentService, and
AttendanceService applications. The DepartmentService route remains pointed at the existing
backend by default until the staged cutover is explicitly configured. AttendanceService is
deployed by Compose, but the default LEGACY ownership mode routes `/api/attendance` to the backend
and keeps the AttendanceService leave-event consumer disabled. The API Gateway preserves the
existing `/api` frontend URLs. These services use the existing employee, department, and attendance
tables; they do not create replacement tables.

Approved leave dates are recorded as `ON_LEAVE` attendance and counted as paid days by payroll.
Salary structures are effective-dated; payroll uses the most recent structure effective by the end
of the selected pay month. Performance reviews include period, 1-5 rating, reviewer, and feedback.
Email notifications are sent for leave applications, leave decisions, and generated payroll when
SMTP credentials are configured.

---

## 📁 Project Structure

```
payroll-system/
├── backend/                  # Spring Boot API
│   ├── src/main/java/com/payroll/
│   │   ├── controller/       # REST controllers
│   │   ├── service/          # Service interfaces
│   │   ├── service/impl/     # Service implementations
│   │   ├── repository/       # Spring Data JPA repositories
│   │   ├── entity/           # JPA entities
│   │   ├── dto/request/      # Request DTOs
│   │   ├── dto/response/     # Response DTOs
│   │   ├── mapper/           # Entity <-> DTO mappers
│   │   ├── security/         # JWT filter, util, user details
│   │   ├── config/           # Security, OpenAPI config
│   │   ├── exception/        # Custom exceptions + global handler
│   │   └── util/             # Small shared helpers
│   ├── src/main/resources/
│   │   ├── application.properties
│   │   ├── schema.sql
│   │   └── data.sql
│   ├── pom.xml
│   └── Dockerfile
├── frontend/                  # React app
│   ├── src/
│   │   ├── components/
│   │   ├── pages/
│   │   ├── services/
│   │   ├── context/
│   │   ├── hooks/
│   │   └── layouts/
│   ├── package.json
│   └── Dockerfile
├── eureka-server/             # Spring Cloud Eureka registry
├── api-gateway/               # Spring Cloud Gateway
├── user-service/              # Internal user lookup against the existing users table
├── employee-service/          # Employee CRUD over the existing employees table
├── department-service/        # Department management over existing department/employee tables
├── attendance-service/        # Attendance API and optional leave-event consumer
├── notification-service/      # Payroll notification event consumer
├── docker-compose.yml
└── postman_collection.json
```

Compose also defines an `attendance-schema-migration` one-shot service. It validates and applies
the AttendanceService schema migrations; it does not switch attendance ownership.

### Added workflow APIs

- `POST /api/salary-structures` and `GET /api/salary-structures/employee/{employeeId}` manage
  effective-dated salary history. Legacy employee salary fields initialize a salary structure when
  none exists.
- `POST /api/performance-reviews`, `GET /api/performance-reviews`, and
  `GET /api/performance-reviews/my` create reviews and expose manager/employee review reports.
- Leave approval writes one `ON_LEAVE` attendance record for each approved date unless attendance
  already exists; existing `ABSENT` records are changed to `ON_LEAVE`.

Configure `MAIL_USERNAME` and `MAIL_PASSWORD` (and SMTP host/port if needed) to enable email.
Without an email sender address, notification attempts are logged and business operations continue.

---

## 🛠️ 1. IntelliJ IDEA Setup

1. Open IntelliJ IDEA → **File → Open** → select the `backend/` folder.
2. IntelliJ will detect `pom.xml` and prompt to import as a Maven project — accept it.
3. Ensure **Project SDK** is set to **Java 21** (File → Project Structure → Project).
4. Enable annotation processing for Lombok/MapStruct:
   Settings → Build, Execution, Deployment → Compiler → Annotation Processors → check
   **Enable annotation processing**.
5. Install the **Lombok plugin** if not already installed (Settings → Plugins).
6. Let Maven download dependencies (bottom-right Maven icon → Reload All Maven Projects).

---

## 2. MySQL Setup

Create the `employee_payroll` database in a local MySQL instance, or use Docker Compose.

The backend and services require server-side configuration for `DB_HOST`, `DB_PORT`,
`DB_USERNAME`, and `DB_PASSWORD`; they use the fixed database name `employee_payroll`. Set
`JWT_SECRET` to a locally generated signing secret of at least 32 characters. No database password
or JWT signing secret is provided as a source-code fallback.

For Docker Compose, configure these required variables in your local shell or an untracked `.env`
file in the project root (next to `docker-compose.yml`) before starting the stack. Compose reads
that file for variable interpolation; it is not attached to containers as an `env_file`:

- `DB_PASSWORD` and `JWT_SECRET`
- `USER_SERVICE_DB_USERNAME` and `USER_SERVICE_DB_PASSWORD` for an existing MySQL account. If using
  the local default username (`root`), its password must match `DB_PASSWORD`; use a restricted
  account for deployment.
- `USER_SERVICE_INTERNAL_TOKEN` and `USER_SERVICE_ADMIN_TOKEN`
- `EMPLOYEE_SERVICE_INTERNAL_TOKEN`, `DEPARTMENT_SERVICE_INTERNAL_TOKEN`, and
  `ATTENDANCE_SERVICE_INTERNAL_TOKEN`
- `MAIL_USERNAME` and `MAIL_PASSWORD` only when mail delivery is configured (optional)

The internal service token must be configured consistently for the calling and receiving services.
Compose passes only explicitly mapped settings to each service. The MySQL host port is bound to
loopback by default. Do not commit `.env` files or put secrets in `VITE_` frontend variables; those
values are exposed to browsers.
To use a private environment file stored elsewhere, pass it with
`docker compose --env-file <path> up --build`.

### Option A: Local MySQL Install

Create the database with:

```sql
CREATE DATABASE employee_payroll;
```

Set the required server-side environment variables in your local environment before starting the
backend. Keep all secret values outside the repository.

### Option B: Docker (Recommended)

After setting the required Compose variables above, run:

```bash
docker compose up --build
```

## ▶️ 3. Commands to Run the Project

### Backend
```bash
cd backend
mvn clean install
mvn spring-boot:run
```
API will be available directly at `http://localhost:8080` (or `SERVER_PORT` if overridden; use
`SERVER_PORT=8082` if port 8080 is already occupied).
Swagger UI: `http://localhost:8080/swagger-ui.html`

For traffic through service discovery and the API Gateway, use
`http://localhost:8081/api`. The existing backend remains directly reachable on its own port as
well; its Eureka and Kafka integrations stay disabled unless enabled with environment variables.

### Frontend
```bash
cd frontend
npm install
npm run dev
```
App will be available at `http://localhost:3000`.
Copy `frontend/.env.example` to `frontend/.env` and adjust `VITE_API_BASE_URL` if needed.

### Full Stack with Docker Compose
```bash
docker compose up --build
```
- React frontend → `localhost:3000`
- API Gateway → `localhost:8081` (React's API base URL)
- Swagger UI through Gateway → `http://localhost:8081/swagger-ui.html`
- Eureka dashboard → `localhost:8761`
- Backend API → `localhost:8082` (internal container port `8080`)
- NotificationService → `localhost:8083` (dry-run mode; no emails are sent)
- UserService → `localhost:8084` (internal API; account writes disabled)
- EmployeeService → `localhost:8085` (employee CRUD; existing employee records retained)
- DepartmentService → `localhost:8086` (department management; existing records retained)
- AttendanceService → `localhost:8087` (default attendance ownership remains with the backend)
- MySQL → `localhost:3307` (container port `3306`)
- Kafka broker → `localhost:9092` for host clients (backend uses `kafka:9092`)
- Kafka controller uses container port `9093` and is not published to the host

Compose port mappings are configurable with `GATEWAY_HOST_PORT`, `EUREKA_HOST_PORT`,
`BACKEND_HOST_PORT`, `NOTIFICATION_HOST_PORT`, `USER_SERVICE_HOST_PORT`,
`EMPLOYEE_SERVICE_HOST_PORT`, `DEPARTMENT_SERVICE_HOST_PORT`, `ATTENDANCE_SERVICE_HOST_PORT`,
`MYSQL_HOST_PORT`, and `KAFKA_HOST_PORT`. The API Gateway routes `/api/employees/**` to Eureka
service `employee-service`; `/api/departments/**` defaults to the existing backend. Request headers, including
`Authorization: Bearer ...`, are forwarded. EmployeeService asks the backend to validate that
JWT and return the current caller's role and employee link. The call is protected by the shared
`EMPLOYEE_SERVICE_INTERNAL_TOKEN`; put a strong, random value in the project-root `.env` file or
the shell environment used by Compose, without committing it. Do not copy the token into source or
logs.
Compose disables the old backend employee controller to keep one public employee writer; direct
local backend runs retain it unless `EMPLOYEE_API_ENABLED=false` is set.

DepartmentService runs on port `8086` as Eureka service `department-service`. It writes only the
existing `departments` table and reads the existing `employees` table. Hibernate schema changes
and SQL initialization are disabled, and department deletion remains blocked while employees are
assigned. The existing React API paths and department response envelope are preserved.

To opt into DepartmentService routing, first set a strong, distinct
`DEPARTMENT_SERVICE_INTERNAL_TOKEN` in the project-root `.env` file or the shell environment used
by Compose. Do not commit the file or print the token. Then set
`DEPARTMENT_SERVICE_ROUTE_URI=lb://department-service` and `DEPARTMENT_API_ENABLED=false` in that
same environment. The route and old-controller changes are
opt-in; without those settings the Gateway continues to route departments to the existing backend.
Start and verify DepartmentService before recreating the backend and Gateway. Roll back by setting
`DEPARTMENT_SERVICE_ROUTE_URI=lb://employee-payroll-system` and `DEPARTMENT_API_ENABLED=true`, then
recreating the backend and Gateway. Never reset or remove MySQL volumes as part of this migration.

Employee APIs keep their existing paths and response envelope:
`POST /api/employees`, `GET /api/employees`, `GET /api/employees/{id}`,
`GET /api/employees/search?keyword=...`, `PUT /api/employees/{id}`, and
`DELETE /api/employees/{id}`. Writes and list/search operations remain ADMIN/HR-only; employees
can retrieve only the employee profile linked to their account. Delete continues to set status to
`TERMINATED` rather than removing the row.

EmployeeService writes the current `employees` table and reads `departments`; the backend remains
the writer of salary-structure records. Employee creates/updates write a version-1 row to the
additional `employee_change_outbox` table in the same database transaction. A scheduled publisher
sends it to Kafka topic `employee.events`, keyed by employee ID. The backend consumes the event
and invokes its existing idempotent salary-structure initialization/update methods. This avoids
lost employee-change events, but salary synchronization is eventually consistent: a payroll
operation can briefly observe the prior salary structure before the event is processed. No
employee, department, salary, or payroll tables or records are dropped, reset, or migrated.
Compose currently uses the stack's existing MySQL credentials. For deployment, use a dedicated
EmployeeService database user limited to `SELECT`, `INSERT`, and `UPDATE` on `employees`,
`SELECT` on `departments`, and the required read/write operations on `employee_change_outbox`;
do not grant schema-drop or hard-delete privileges.

To rebuild and start the cutover services without removing existing containers or volumes:
```powershell
docker compose up --build -d backend employee-service api-gateway
docker compose ps backend employee-service api-gateway
curl.exe -fsS http://localhost:8085/actuator/health/readiness
curl.exe -fsS http://localhost:8761/eureka/apps/EMPLOYEE-SERVICE
```
For EmployeeService tests, run `mvn test` in `employee-service/`; backend tests run with `mvn test`
in `backend/`. A Maven 3.9 + Java 21 environment is required.

DepartmentService tests run with `mvn test` in `department-service/`. Its container can be built
without changing running services using `docker compose build department-service`.

When payroll generation commits,
the backend publishes a JSON `PayrollGenerated` event to `payroll.events`, keyed by payroll ID.
The backend consumer validates and logs the event. The separate NotificationService also consumes
`PayrollGenerated` events using group `notification-service`; its version-1 contract carries the
recipient email. It defaults to dry-run and records processed event IDs in the
`notification_deliveries` table in the existing `employee_payroll` database. Do not set
`NOTIFICATION_DRY_RUN=false` in this stage: the backend's existing direct payroll email remains
enabled, and disabling dry-run would make NotificationService send a second payroll email.
Backend leave and payroll email calls are otherwise unchanged. Invalid events are logged and
discarded; broker publishing failures are logged, and there is not yet a transactional outbox.

To run and verify NotificationService from PowerShell:

```powershell
cd notification-service
mvn test
cd ..
docker compose up --build -d notification-service
docker compose ps notification-service
curl.exe -fsS http://localhost:8083/actuator/health/readiness
curl.exe -fsS http://localhost:8761/eureka/apps/NOTIFICATION-SERVICE
docker exec payroll-kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 --describe --group notification-service
docker compose logs --tail=100 notification-service
```

### UserService extraction preparation

UserService is a separate Eureka-registered application that reads the existing
`employee_payroll.users` table. Hibernate schema updates and SQL initialization are disabled, so
it does not create another user table or change existing records. The backend remains the only
active account writer; UserService account writes are explicitly disabled in Compose. The backend
login, registration, JWT, refresh-token, and password-reset flows and API Gateway routes are
unchanged.

Internal endpoints require `X-Internal-Service-Token`; account creation additionally requires
`X-User-Admin-Token`. Compose requires `USER_SERVICE_INTERNAL_TOKEN` and
`USER_SERVICE_ADMIN_TOKEN`; configure matching strong values before making internal requests. Do not
enable UserService writes while the backend remains an account writer. Compose requires
`USER_SERVICE_DB_PASSWORD`; before runtime deployment, configure a dedicated database account with
only `SELECT` permission on `employee_payroll.users`. UserService is not routed through API Gateway.

Lookup endpoints are `GET /internal/users/{userId}`,
`GET /internal/users/username/{username}`, and
`GET /internal/users/employee/{employeeId}`. Responses use DTOs and omit password hashes and
password-reset tokens. Verify the service's runtime security and registration before treating it
as production-ready.

To start an individual Compose service, run `docker compose up --build -d <service>` from the
project root, using `mysql`, `kafka`, `eureka-server`, `backend`, `notification-service`,
`user-service`, `employee-service`, `department-service`, `attendance-service`, `api-gateway`, or
`frontend`. Compose starts that service's declared dependencies automatically. Starting
AttendanceService also runs its prerequisite `attendance-schema-migration` job.

---

## 4. Demo Login

This repository does not publish demo passwords or create default demo accounts at startup.
Approved demo accounts must already exist in the database. Request access through your project
administrator or evaluator using an approved private channel. Do not add account passwords, JWTs,
or other secrets to project documentation or frontend configuration.

## 🧪 5. Commands to Test the APIs

- Import `postman_collection.json` into Postman (or Insomnia).
- Set the `baseUrl` collection variable (defaults to `http://localhost:8081/api`).
- Call **Auth → Login**, copy `data.accessToken` from the response into the `accessToken`
  collection variable, then exercise the other endpoints.
- Alternatively, use Swagger UI at `/swagger-ui.html`, click **Authorize**, and paste
  `Bearer <accessToken>`.

Quick curl smoke test:

Set `API_TOKEN` locally from an approved account login response, then call an authorized endpoint:

```bash
curl -H "Authorization: Bearer ${API_TOKEN}" http://localhost:8081/api/employees
```

---

## 🧩 6. Key Design Notes

- **Auth**: stateless JWT (access + refresh tokens), BCrypt password hashing, and role-based
  `@PreAuthorize` checks on protected business endpoints. Public authentication endpoints and
  internal service endpoints use their respective security rules.
- **Registration and ownership**: public `/api/auth/register` always creates an unlinked `EMPLOYEE`
  account, regardless of supplied role or employee ID. Only `ADMIN` can create accounts with
  `/api/auth/users`; HR and ADMIN may access employee profile, attendance, and payroll records,
  while employees are limited to records belonging to their linked employee profile.
- **Employee delete**: soft-delete (status → `TERMINATED`) rather than a hard row delete, so
  payroll/attendance/leave history stays intact for audit purposes.
- **Department delete**: blocked while employees are still assigned to it (hard delete otherwise).
- **Payroll**: prorates basic/HRA/allowances by attendance for the month, applies a simplified
  illustrative progressive tax slab (not a substitute for real jurisdiction-specific tax rules —
  swap in your local rules in `PayrollServiceImpl.calculateMonthlyTax`), and generates a PDF
  payslip with iText.
- **Reports module**: uses `JdbcTemplate` with raw SQL (as required) rather than JPQL, for
  reporting-style aggregate queries.
- **Standard backend JSON response envelope**: backend JSON business endpoints return
  `{ success, message, data, errors, timestamp }` via `ApiResponse<T>`. Binary payslip downloads
  and internal service APIs use their own response formats.
- **Pagination**: paginated endpoints accept `page` and `size`; endpoints that expose sorting also
  accept `sortBy` and `direction`, and return a `PageResponse<T>`.

---

## 🚧 7. Known Follow-ups Worth Doing Before Real Production Use

- [ ] Wire `forgotPassword` to an actual email send (SMTP settings are already in
      `application.properties`; the token is currently generated but not emailed).
- [ ] Add a refresh-token blacklist/rotation store (e.g. Redis) for stronger logout/revocation.
- [ ] Add container-backed integration tests (Testcontainers + MySQL); the existing persistence
      and workflow tests use H2 rather than a MySQL container.
- [ ] Replace the illustrative tax slabs with your real jurisdiction's payroll tax rules.
- [ ] Frontend: add loading skeletons, toast notifications, and richer role-based dashboards.

---


