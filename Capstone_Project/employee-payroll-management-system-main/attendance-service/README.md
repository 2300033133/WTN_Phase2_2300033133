# AttendanceService runtime configuration

AttendanceService uses the existing `employee_payroll` database and listens on
port `8087`. Docker Compose runs it as `payroll-attendance-service` and registers
it with Eureka as `attendance-service`. In the default LEGACY ownership mode,
the Gateway routes `/api/attendance` requests to the backend; it does not route
attendance writes to this service.

Compose uses the internal service DNS names on its shared application network:

| Variable | Compose value / requirement |
| --- | --- |
| `ATTENDANCE_SERVICE_PORT` | `8087` |
| `ATTENDANCE_SERVICE_HOST_PORT` | `8087` by default; optional host port mapping |
| `DB_HOST` | `mysql` |
| `DB_PORT` | `3306` |
| `DB_USERNAME` | `root` |
| `DB_PASSWORD` | Reuses the existing MySQL root password through a Compose YAML anchor; its value is not duplicated |
| `EUREKA_ENABLED` | `true` |
| `EUREKA_SERVER_URL` | `http://eureka-server:8761/eureka` |
| `EUREKA_INSTANCE_HOSTNAME` | `attendance-service` |
| `BACKEND_AUTH_CONTEXT_URL` | `http://backend:8080/internal/auth/attendance-context` |
| `ATTENDANCE_SERVICE_INTERNAL_TOKEN` | Required at Compose interpolation; only this variable is passed to the service |
| `ATTENDANCE_KAFKA_CONSUMER_ENABLED` | Defaults to `false`; must be explicitly enabled before the consumer starts |
| `ATTENDANCE_KAFKA_CONSUMER_GROUP` | Optional consumer group; defaults to `attendance-service-leave-events` |
| `ATTENDANCE_LEAVE_EVENT_TOPIC` | Optional topic; defaults to `leave.approved.v1` |
| `ATTENDANCE_KAFKA_RETRY_BACKOFF_MS` | Retry delay in milliseconds; defaults to `1000` |
| `ATTENDANCE_KAFKA_MAX_RETRIES` | Retries before durable dead-lettering; defaults to `3` |
| `ATTENDANCE_SERVICE_OWNERSHIP_EPOCH` | Intentionally unset; do not enable ownership cutover |

Make `ATTENDANCE_SERVICE_INTERNAL_TOKEN` available to Compose through the
deployment environment or an explicit interpolation environment file. Do not
attach the full environment file to AttendanceService.

The container health check calls
`http://localhost:8087/actuator/health/readiness`. The image includes `curl`,
and Actuator health probes are enabled. The leave-approved consumer is
implemented but disabled by default; no listener is active unless explicitly
enabled.

The default Compose settings select LEGACY ownership: the AttendanceService
epoch is blank and its leave-event consumer is disabled. The backend owns
attendance writes in this mode. Its leave-approval transaction creates
`ON_LEAVE` attendance for missing dates, changes existing `ABSENT` rows to
`ON_LEAVE`, and preserves existing `PRESENT` and `HALF_DAY` rows. It does not
publish an attendance event in LEGACY mode, so a second consumer cannot
duplicate those writes.

The backend requires the `attendance_ownership_epoch` singleton to exist with
`owner_mode=LEGACY` and `active_epoch=1`. Migration V1 creates this state.
Docker Compose waits for the backend to become healthy, then runs the
`attendance-schema-migration` one-shot job. The migration runner verifies the
existing attendance table, employee/date unique key, and employee foreign key
before applying the complete V1-V5 AttendanceService migration set. The
Gateway and AttendanceService wait for successful completion. These migrations
add ownership and event-processing schema but do not change attendance or
payroll rows, and they do not switch ownership. If the existing ownership row
has another owner or epoch, backend writes still fail closed; an authorized
ownership transition is a separate operation.

The `leave.approved.v1` consumer uses the existing inbox for transactional
idempotency and ownership-epoch fencing. A terminal failure or held/conflicting
event is retained in `attendance_event_dead_letter` with its raw payload and a
safe failure code; this is the recovery queue for operator review. After the
cause is corrected, an operator can re-publish the stored payload to its source
topic. Processing rechecks ownership, and a successful replay resolves matching
open dead-letter rows in the same transaction. Logs omit the payload and leave
details. The consumer uses manual acknowledgment after the database transaction
commits, with bounded retries before dead-lettering.

Do not enable AttendanceService ownership by setting only an epoch or enabling
the consumer. A future cutover requires the complete V1-V5 AttendanceService
migrations, the backend ownership-audit migration, an authorized ownership
transition (which advances LEGACY epoch 1 to AttendanceService epoch 2), and
matching epoch/consumer configuration. Flyway, Hibernate schema generation,
and SQL initialization remain disabled at AttendanceService startup. Compose
only runs the validated V1-V5 schema job; it does not perform an ownership
transition or apply the backend ownership-audit migration.
