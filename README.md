# Event Registration with QR Check-in

CubeTech internship assessment. The implementation is organized around the [requirements and delivery plan](docs/requirements-and-delivery-plan.md) and the [acceptance matrix](docs/requirements-to-test-matrix.md).

## Local setup

Install Java 17 or newer, Maven 3.9+, Node 22+ and PostgreSQL. Docker Compose can start PostgreSQL for local development. In PowerShell from the repository root:

```powershell
Copy-Item .env.example .env
node -p "require('crypto').randomBytes(32).toString('base64')"
```

Set `JWT_SECRET` in `.env` to the generated value. Choose your own `DATABASE_PASSWORD`, and set `DEMO_SEED_ENABLED=true` and `DEMO_STAFF_PASSWORD` for the local demo. Keep `.env` local.

```powershell
docker compose up -d postgres
Get-Content .env | Where-Object { $_ -match '^[A-Z][A-Z0-9_]*=' } | ForEach-Object {
    $name, $value = $_ -split '=', 2
    [Environment]::SetEnvironmentVariable($name, $value, 'Process')
}
mvn -f backend/pom.xml spring-boot:run
```

In a second terminal:

```powershell
cd frontend
npm ci
npm run dev
```

Open http://localhost:5173. The frontend dev server proxies `/api` to the backend on port 8080. Flyway creates the schema when the backend starts.

### Environment variables

| Variable | Purpose |
| --- | --- |
| `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD` | PostgreSQL JDBC connection. Defaults target the local Compose database. |
| `JWT_SECRET` | Base64-encoded 32-byte signing key. |
| `APP_FRONTEND_ORIGIN` | Comma-separated list of exact browser origins. Defaults to the two loopback Vite origins. |
| `PORT`, `SERVER_ADDRESS` | Backend port and bind address. Defaults are 8080 and loopback. |
| `DEMO_SEED_ENABLED`, `DEMO_EVENT_DATE` | Enable synthetic data and optionally set its Manila date as `YYYY-MM-DD`. |
| `DEMO_STAFF_USERNAME`, `DEMO_STAFF_PASSWORD` | Credentials for the local demo staff. Username defaults to `demo-staff`. The password is the value you set in `.env` and must have at least 12 characters and at most 72 UTF-8 bytes. |
| `VITE_API_BASE_URL` | Optional frontend API URL. Defaults to `/api`. |

### Demo

Use the username `demo-staff` and your configured demo password. With seeding enabled, first startup adds Cebu Dev Meetup 2026 and the full Cebu Community Workshop. The Meetup defaults to that startup's Manila calendar date. Run the door demo on the seeded event day. A new seed date takes effect on a fresh local demo database. Rerunning the seed preserves existing demo bookings and check-ins.

On the attendee side, open the Meetup, register with synthetic contact details, and copy or scan the ticket code. Recover the ticket with its code and email or mobile. On the staff side, choose the Meetup and submit the code. Submit again to see the original check-in time, then enter an invented code to see **Invalid ticket**.

## Data model

Flyway manages `events`, `registrations`, and `staff_users`. Each registration belongs to an event and can reference one staff user for its check-in. The database enforces unique ticket codes and one active email per event. BCrypt hashes protect staff passwords. The booking and check-in services lock the selected event row in a PostgreSQL transaction, then lock the existing ticket when needed. This keeps seat checks and writes serialized for the same event. See the [architecture](docs/architecture.md) for later phases.

## Verification

Run the unit tests with `mvn -f backend/pom.xml test`. To include the integration tests, create a dedicated local database named `event_registration_test` and load the database credentials in the current shell. With the default Compose username:

```powershell
docker compose exec postgres createdb -U event_app event_registration_test
$env:RUN_POSTGRES_TESTS = 'true'
$env:TEST_DATABASE_URL = 'jdbc:postgresql://127.0.0.1:5432/event_registration_test'
mvn -f backend/pom.xml test
```

The integration suite loads synthetic fixtures and replaces test registration rows in that database. With the seeded app running on the Meetup's Manila calendar day, run the browser suite from `frontend`. Set `DEMO_STAFF_USERNAME` and `DEMO_STAFF_PASSWORD` in the test shell to match the local demo account. Run against a disposable demo database because the browser tests create synthetic reservations.

```powershell
npm run build
npx playwright install chromium
npx playwright test
```

The browser suite runs in desktop and emulated phone viewports and uses an independent QR decoder to check the rendered code. To repeat the physical-phone acceptance check, open a confirmed ticket on a desktop display, scan it with a phone QR reader, and compare the decoded value with the displayed code.

### Observed Level 1 acceptance results

| ID | Result | Evidence |
| --- | --- | --- |
| L1-01 | Pass | Registered in the phone-sized browser and verified the ticket, QR and horizontal fit. |
| L1-02 | Not run on a physical phone | Independent software decoding matched the displayed code in both browser projects. |
| L1-03 | Pass | Recovered a ticket after reload with email and separately with mobile. |
| L1-04 | Pass | Wrong code or contact had a generic response with no attendee details. |
| L1-05 | Pass | Browser and API rejected a duplicate, including normalized email variations. Another event accepted the same email. |
| L1-06 | Pass | Browser showed both inline errors. Direct API submission reported invalid fields. |
| L1-07 | Pass | The seeded full workshop showed Full and a disabled Register action. |
| L1-08 | Pass | A direct staff page redirected to sign-in. Direct protected API requests returned 401. |
| L1-09 | Pass | Browser and API confirmed a valid admission with a name, staff identity and saved time. |
| L1-10 | Pass | Repeated admission returned the original time. |
| L1-11 | Pass | An invented code and another event's valid code both returned Invalid ticket. |
| L1-12 | Pass | Database-backed attendee totals matched the check-in status. |

Seven backend tests passed, including six integrations against PostgreSQL 17.6. Eight Playwright cases passed across desktop and emulated phone Edge. The frontend production build passed. Supporting checks covered concurrent booking, constraints, date boundaries, keyboard focus, validation, search, and loading, empty and error states. Impeccable captured the event directory at 1440 and 390 pixels. The Taste gate still reports 20 findings around full-screen marketing sections, decorative media, date prominence and its prescribed spacing. Its keyboard findings were corrected and retested.

## Progress and limitations

Level 1 is implemented. Physical-phone QR decoding is still pending, so the Level 1 acceptance gate remains open. Levels 2 and 3 have not started. Staff use manual ticket entry in Level 1. Signing in again is required after a full page reload or JWT expiry. The demo uses local PostgreSQL.
