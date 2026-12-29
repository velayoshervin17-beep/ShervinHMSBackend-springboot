# HMS Project Rules (for Claude)

## Naming rule (person records)
Use this structure for all person-name fields in database tables, JPA entities, DTOs, API payloads, and UI/forms:

- `first_name` (required)
- `last_name` (required)
- `middle_name` (optional)
- `middle_initial` (optional)
- `suffix` (optional)

Rules:
- Do not use a single ambiguous `name` field as the source of truth.
- `full_name` / `display_name` may be used only as a derived/display value (not the stored source of truth).
- Forms should collect name parts separately.
- Apply consistently to employees, users' linked person records, patients, and any future person-related entities.

## Audit rule (create/update)
All business tables/entities must include audit fields:

- `created_at` (timestamp, required)
- `created_by` (user id/reference, nullable until auth context is available)
- `modified_at` / `updated_at` (timestamp, required)
- `modified_by` (user id/reference, nullable until auth context is available)

Rules:
- Set `created_at` and `created_by` on insert.
- Set `modified_at`/`updated_at` and `modified_by` on every update.
- Do not overwrite `created_at`/`created_by` during updates.
- In this project, use `created_at`, `created_by`, `updated_at`, `modified_by` for consistency unless a table already has an established convention.

## Centralized audit/security logging
- Use one centralized `audit_logs` table for user activity and record changes across the whole system. Do not create per-module audit tables.
- `audit_logs` is append-only: no update/delete endpoints. Audit tables are exempt from the `created_by/modified_by` business audit fields because they are system-generated immutable records.
- Audit `action` describes the business event (for example `REGISTER`, `UPDATE_PERMISSIONS`, `ASSIGN_BED`); RBAC `action` keys remain uniformly `VIEW`, `WRITE`, `EDIT`, `MANAGE`.
- Use `@Audited` + `AuditAspect` only for simple method-execution events. Use explicit `auditService.log()` for complex events with old/new values, affected record details, or sanitization needs.
- `AuditLogRequest` is the audit event body. `AuditServiceImpl` enriches it with authenticated actor, IP address, user agent, timestamp, correlation id, and sanitized JSON values.
- Never audit passwords, password hashes, JWTs, tokens, secrets, credentials, or full sensitive payloads. `old_values`/`new_values` must pass through `AuditValueSanitizer`.
- Account registration and permission updates must write explicit audit rows. Registration includes the registered email/role in `new_values`; it never includes the password.
- Keep `security_events` separate from `audit_logs`: `security_events` is only for auth/security lifecycle events such as login success/failure, access denied, disabled accounts, and lockouts.
- Keep application logs separate from both DB tables: use SLF4J/Logback for exceptions, debugging, warnings, and performance. Include the shared `correlationId` from `X-Correlation-Id`.
- Success audit rows join the business transaction; `FAILED`/`DENIED` audit rows and security events use `REQUIRES_NEW` so they survive business rollbacks.

## Centralized notification rules
- Use the single `notification` module for all in-app, DB-backed notifications. Do not create per-module notification tables or delivery code.
- Store stable `type` and `reference_type`/`reference_id` values only. Never store frontend URLs or router paths in the backend.
- Recipients are resolved once when the notification is created and saved as `notification_recipients` rows. Each recipient has independent `is_read`/`read_at` state.
- Deduplicate recipients, exclude inactive/disabled users, and do not notify the triggering user unless explicitly requested.
- Business modules publish typed events with `ApplicationEventPublisher`; notification listeners decide recipients and call `NotificationService`. Do not expose an endpoint that lets arbitrary users send notifications.
- Listeners use `@TransactionalEventListener(phase = BEFORE_COMMIT)` and `NotificationService` uses the default `REQUIRED` transaction so notifications commit with the originating business transaction. A notification failure rolls back the business action; a rolled-back action leaves no notification rows.
- Keep `NotificationService` independent of delivery. Future WebSocket/STOMP, outbox, preferences, priorities, and archiving must not change the database or business event design.

## Auth/RBAC decisions (current)
- Login identifier: `email` (not username).
- One role per user (`users.role_id`) and role is **required** for every user.
- `users` is the auth/account table; `employees` is the person/employment table.
- Link accounts to employees via `users.employee_id`.
- Keep RBAC attached to users/roles (role -> module permissions -> actions).
- Permission shape is uniform for all roles/modules (same keys in every response): each module has `enabled` + `actions` with `VIEW`, `WRITE`, `EDIT`, `MANAGE`. SUPER_ADMIN has all modules/actions enabled.
- If the authenticated user role is `SUPER_ADMIN`, skip authorization/permission checks for every request (all endpoints/actions allowed). Do NOT skip JWT authentication, request payload validation (`@Valid`), or DB/business constraints.

## Tech conventions
- Spring Boot + Maven project.
- Use Flyway for schema migrations (`src/main/resources/db/migration`).
- Create JPA entity/model classes for Flyway-managed tables (Flyway handles schema; entities handle application mapping/validation).
- Prefer Lombok for boilerplate reduction in DTOs/entities where appropriate (`@Getter`, `@Setter`, `@Builder`, etc.; avoid `@Data` on JPA entities).
- PostgreSQL is the database.

## Config/env rule
- Do not hardcode env-specific secrets/config in source code or entities.
- Put local values in `.env` (gitignored) and provide `.env.example` (tracked template).
- Reference env vars in `src/main/resources/application.properties` using `${ENV_VAR:default}`.
- Read config in code via Spring properties (`@Value` or `@ConfigurationProperties`), not scattered `System.getenv()` calls.
