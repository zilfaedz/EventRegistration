# Proposed architecture, data model, and API

Status is proposed. See the [delivery plan](requirements-and-delivery-plan.md) for behavioral decisions and phase gates.

## Components and directory structure

React renders the public and staff flows from the same Vite app. Tailwind provides mobile-first layouts and reusable form fields, event cards, ticket summaries, status panels and staff controls. A centralized HTTP client applies the API base URL, authentication and error handling. Spring Boot owns authorization, validation and all business decisions. Controllers map HTTP requests and DTOs to services. Services own transaction boundaries and call JPA repositories. PostgreSQL stores state and Flyway owns schema changes. The browser connects to Spring Boot over HTTPS in hosted environments.

```text
EventRegistration/
  README.md
  .env.example
  .gitignore
  docs/
  frontend/
    src/
      app/                # Router and staff auth context
      pages/              # Attendee and staff screens
      components/         # Fields, cards, QR ticket and status feedback
      features/           # Registration, ticket lookup, staff and scanner flows
      lib/                # Shared API client and Manila date formatting
    tests/                # Browser flow tests
  backend/
    src/main/java/.../
      controller/
      service/
      repository/
      entity/
      dto/
      security/
      config/
    src/main/resources/
      application.yml
      db/migration/
    src/test/             # Unit and PostgreSQL integration tests
    Dockerfile            # Hosted API build in the deployment phase
```

## Database schema

Use generated primary keys, foreign keys with restricted deletion, explicit `NOT NULL` and check constraints, and parameterized JPA queries. Event and registration status use constrained text values. Identity keys are internal references. Public ticket verification uses the random code and the required contact proof.

| Table and phase | Fields, relationships and constraints |
| --- | --- |
| `events` · Level 1 | `id`, `title`, `description`, `venue`, `starts_at`, `ends_at`, `capacity`, `status`. Required text has application length limits. DB checks `capacity >= 1` and `ends_at > starts_at`. Seed Published events in Level 1, then enable Draft and Closed workflows in Level 2. Index `(status, starts_at)` for browsing. |
| `staff_users` · Level 1 | `id`, `name`, unique normalized `username`, BCrypt `password_hash`, `role`. Start with `STAFF`. If stretch roles ship, migrate existing demo staff to `ORGANIZER`, enable `DOOR_STAFF` and add `enabled` for staff management. Preserve staff references for history. |
| `registrations` · Level 1 | `id`, `event_id` FK, `full_name`, normalized `email`, `mobile` text, globally unique `ticket_code`, `status`, `registered_at`, nullable `checked_in_at`, nullable `checked_in_by` FK. Confirmed and Checked-in in Level 1. Add Waitlisted and Cancelled in Level 2. Require both check-in fields for Checked-in and both null for other statuses. Use a unique partial index on `(event_id, email)` where `status <> 'CANCELLED'`, so confirmed, checked-in and waitlisted are all active. Index `(event_id, status)` for totals. Validate the exact `09` plus nine digits pattern and enforce that shape in the DB. [PostgreSQL partial indexes](https://www.postgresql.org/docs/current/indexes-partial.html) |
| Level 2 registration fields | Add nullable `waitlist_joined_at` and `cancelled_at`. Index active Waitlisted entries by `(event_id, waitlist_joined_at, id)` and compute one-based position from the ordered queue. Require a join time for Waitlisted and a cancellation time for Cancelled. Promotion retains original registration data and the same code. |
| `check_in_undos` · Level 2 | `id`, `registration_id` FK, `undone_by` FK, `undone_at`, `previous_checked_in_at`, `previous_checked_in_by` FK. Insert history and clear current check-in metadata in the same transaction. Repeated check-in and undo cycles create separate history records. |
| `audit_logs` · Level 3 roles stretch | `id`, nullable `staff_user_id` FK, `actor_type`, `action`, `target_type`, `target_id`, `created_at`. Target type identifies a staff user, event or registration. A staff entry requires a staff FK. Attendee-initiated cancellation is attributable to the verified registration via target ID and attendee actor type. Record successful mutations in their transaction and expose a read-only organizer view. |
| `notification_outbox` · Level 3 email stretch | `id`, `registration_id` FK, `notification_type`, `created_at`, `attempt_count`, nullable `sent_at`, `next_attempt_at`, unique `(registration_id, notification_type)`. Queue an email in the booking or promotion transaction. Send from committed state through a sandbox worker, retry transient failures and use provider idempotency where available. Generate the QR attachment at send time. |

### Scheduling and migrations

- Accept a date and two times as Manila wall-clock values for event editing and convert on the backend. Store event and activity instants as `timestamptz` with session timezone `Asia/Manila`. PostgreSQL normalizes instants internally and renders them in the session timezone. Use the explicit Manila zone in application rules and labels. Return ISO 8601 timestamps and format dates on the client with `timeZone: 'Asia/Manila'` and `hour12: true`. [PostgreSQL date/time types](https://www.postgresql.org/docs/current/datatype-datetime.html)
- Use `V1__core_tables.sql`, `V2__event_lifecycle_and_waitlist.sql` and `V3__check_in_undo_history.sql`. Add separate migrations for optional features if selected. Reuse the same Flyway history locally and on approved Supabase. Keep applied migrations immutable, validate schema via Hibernate and test both clean migration and upgrade from representative earlier data.
- Demo fixtures use an explicitly enabled, idempotent seed operation with a date override, generated random codes, synthetic attendees and a BCrypt hash built from an environment-provided password. Rerunning the seed preserves existing demo registrations and check-in history. Separate test fixtures can use a fixed Manila clock. Application startup with demo seeding disabled requires no demo password.

### Transactions and state transitions

Use PostgreSQL `READ COMMITTED` and acquire a pessimistic lock on the event row before writing anything that affects that event. Where a registration already exists, lock it second. A public cancellation can identify the event by reading the code first, then verify the code, contact and current state after locking. Read mutable values and take the decision timestamp after obtaining locks. All booking, promotion, cancellation, editing, check-in and undo paths follow the same order. Different events remain independent. [PostgreSQL row locking](https://www.postgresql.org/docs/current/explicit-locking.html)

- **Booking.** Check event status and end time, check active email, then count Confirmed plus Checked-in. Insert Confirmed only when a seat is available for direct booking. Level 1 returns `EVENT_FULL` otherwise. Level 2 allows callers to opt in to the waitlist when open booking is unavailable due to capacity or earlier waiters. Duplicate email and random code conflicts are also caught by database indexes. Retry only a confirmed random code collision in a new transaction.
- **Cancellation and promotion.** Confirmed and Waitlisted can become Cancelled. Checked-in cancellation fails. Cancelling a Confirmed registration frees one seat. Promotion requires an eligible event and open seat, takes the current FIFO head and changes Waitlisted to Confirmed in one transaction. The backend chooses the head and recomputes positions on subsequent reads. Cancellation retries for the same verified and already cancelled ticket return its current state.
- **Door admission.** Require authorized staff and a selected event. Compare ticket code within that event, then examine its status. Confirmed and on the Manila event date transitions to Checked-in with DB-backed time and staff identity. Checked-in returns the saved time without writing. Waitlisted, Cancelled, wrong-event, unknown and off-day Confirmed cases each return their specified result. Manual entries and camera scans submit the same request. Undo requires Checked-in, writes the undo record and restores Confirmed. A subsequent successful check-in receives a new timestamp.
- **Event edits and counts.** Capacity edits use the same event lock and reject values below current occupancy. Reject changing an event's Manila date once check-in has begun, preserving the relationship between admissions and event day. Read dashboard counts in one grouped query per list or event snapshot so mutually exclusive buckets agree. Compute no-shows from the current Confirmed count at or after start.

## Frontend pages

| Phase | Routes | Experience |
| --- | --- | --- |
| Level 1 | `/`, `/events/:eventId`, `/events/:eventId/register` | Event cards, description and capacity, plus registration form or full/ended feedback. |
| Level 1 | `/tickets/lookup`, `/tickets/view` | Find a ticket by code and contact. Render successful registration or lookup data in page state. A refresh or direct visit without verified data leads to lookup. |
| Level 1 | `/staff/login`, `/staff/check-in`, `/staff/events/:eventId/attendees` | Staff sign-in, event picker and code entry, attendee list and totals. Route guards send signed-out staff to login. |
| Level 2 | `/staff/dashboard`, `/staff/events`, `/staff/events/new`, `/staff/events/:eventId/edit` | Dashboard, event management and publishing/closing actions. Existing pages gain waitlist status, verified cancellation, promotion, undo, CSV and counter. |
| Level 3 | `/staff/check-in` and optionally `/staff/users`, `/staff/audit` | Camera controls inside the existing check-in page. Staff management and audit views if roles ship. |

## REST endpoints

Use `/api` as the common prefix. Staff endpoints require bearer authentication and the applicable permissions. Lookup and self-cancellation send proof in JSON request bodies. Use DTOs for public event summaries, verified ticket details, staff tables and dashboard stats.

| Phase | Method and path | Contract |
| --- | --- | --- |
| Level 1 | `GET /events`, `GET /events/{id}` | Public event list and event details with spots left and booking availability. |
| Level 1 | `POST /events/{id}/registrations` | Validate `{fullName,email,mobile}`. Return `201` with ticket snapshot, or a field error or conflict for duplicate/full/ineligible events. Level 2 adds `joinWaitlist` and can return the reference and position. |
| Level 1 | `POST /tickets/lookup` | Accept `{code,email}` or `{code,mobile}`. Return verified ticket and status or a generic `404` **Ticket not found**. Apply `Cache-Control: no-store`. |
| Level 1 | `POST /staff/auth/login`, `GET /staff/auth/me` | Exchange username/password for a short-lived JWT and return the current staff identity from a protected route. Sign-out clears the browser's token. |
| Level 1 | `GET /staff/events`, `GET /staff/events/{id}/attendees?q=&page=&size=` | Staff event picker and paged attendees filtered by name/code, with event-wide totals. Level 2 adds management status and row actions. |
| Level 1 | `POST /staff/events/{id}/check-ins` | Accept `{code}` from either input method. Return `200` with business outcome such as `CHECKED_IN`, `ALREADY_CHECKED_IN`, `INVALID_TICKET`, `WRONG_DAY`, then `WAITLISTED` or `CANCELLED` in Level 2. Return name or original time only where appropriate. |
| Level 2 | `POST /staff/events`, `PUT /staff/events/{id}`, `POST /staff/events/{id}/publish`, `POST /staff/events/{id}/close` | Create a Draft, edit event details, publish, or close. Validate status transitions and date/time/capacity. |
| Level 2 | `POST /tickets/cancel`, `POST /staff/events/{id}/registrations/{rid}/cancel`, `POST /staff/events/{id}/waitlist/promote-next` | Verify attendee code and email or use authorized staff action. Promotion selects the FIFO head and returns the resulting status. |
| Level 2 | `GET /staff/dashboard`, `GET /staff/events/{id}/check-in-stats`, `GET /staff/events/{id}/attendees.csv` | Upcoming event metrics, live door totals, or downloadable UTF-8 CSV. Quote values and neutralize spreadsheet formula cells. |
| Level 2 | `POST /staff/events/{id}/registrations/{rid}/undo-check-in` | Restore Confirmed and capture history. Invalid state returns `409`. |
| Level 3 | Existing check-in and lookup routes, `GET /health` | Camera uses the existing POST. Apply rate limits and return `429` with `Retry-After`. Hosting health response contains service status only. |
| Level 3 roles stretch | `GET/POST /staff/users`, `PATCH /staff/users/{id}`, `GET /staff/audit` | Organizer lists, creates and manages staff accounts and reviews audit entries. Door Staff can obtain event choices, door counts and submit check-in. Restrict attendee lists, CSV, lifecycle, cancellation, promotion, undo and staff administration to Organizer. |

Return structured field errors with `400`, use `401` for missing or invalid credentials and `403` for authenticated staff with insufficient privileges. Resource mismatch or invisible events use `404`, and valid requests conflicting with current state use `409` except scan outcomes represented in the scan response.

## Security and deployment

- Generate at least 128 bits of randomness with Java `SecureRandom` and encode in typeable, unambiguous Base32. Use the canonical code alone in the QR. Normalize manual input for case and declared separators only. Bind all checks to the event and registration status. Compare verified contact against the normalized stored email or mobile as specified. Mask sensitive fields in logs and omit user credentials, ticket codes and PII from URLs and telemetry.
- Configure BCrypt and signed JWT validation with issuer, audience and expiry. Keep JWT in memory for a short staff session and require re-login after reload or expiry. Use Spring Security to protect every staff route. If roles ship, recheck account role and enabled state against the database so changes apply on the next request. Configure exact allowed frontend origins and send private results with `Cache-Control: no-store`.
- Keep the initial hosted API to one instance. Apply bounded, expiring limits per client IP for lookup, and per authenticated staff identity for check-in. Only use forwarding information supplied by the verified hosting proxy. Test burst tolerance at the door and rejection behavior. Hosting multiple API instances requires a shared limiter to keep equivalent enforcement.
- Keep database URLs, credentials, JWT signing material and optional sandbox credentials in backend environment variables. The frontend receives only its public API base URL. Put application data in a private PostgreSQL schema outside Supabase's exposed Data API schemas. Give the runtime role only the access it needs and configure a migration credential for DDL.
- After approval, build the Vite app on Vercel with SPA deep-link handling and the Java service on Render from a Dockerfile with the platform port and health check. Use TLS for JDBC, direct connectivity where supported or the Supabase shared session pooler for IPv4 compatibility. Validate the actual route, SSL and Flyway permissions before loading demo fixtures. [Vite on Vercel](https://vercel.com/docs/frameworks/frontend/vite) · [Render Docker deployments](https://render.com/docs/docker) · [Supabase with Spring Boot](https://supabase.com/docs/guides/getting-started/quickstarts/spring-boot)

## Camera lifecycle

Start on a staff gesture once an event is selected. Request the rear-facing camera as a preference and provide camera selection where available. Keep the manual form visible. When a code is read, synchronously latch the scan handler, pause decoding and submit through the same client and endpoint used by manual entry. Announce the response with text and color. Resume decoding about two seconds after the response. Stop tracks and clear timers on event change, navigation or logout, and ignore responses for the previous event. Permission errors or unavailable hardware leave manual entry usable. [Html5Qrcode API](https://scanapp.org/html5-qrcode-docs/docs/apis/classes/Html5Qrcode) · [Media Capture and Streams](https://www.w3.org/TR/mediacapture-streams/)
