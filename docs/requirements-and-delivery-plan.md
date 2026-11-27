# CubeTech assessment requirements and delivery plan

**Status:** Proposed for approval. Implementation starts after approval.

## Source and workspace

The workspace contains an eight-page Microsoft Word export, [Event Registration with QR Check-in — Intern Activity](Event_Registration_QR_Checkin_Intern_Activity.pdf). The `.docx` named in the request is absent. This plan uses the PDF as the assessment source and incorporates the requested stack and priorities. At inspection, the workspace had a Git directory and `docs/` containing the assignment PDF. Git listed no tracked files. The application, migrations, and test suite are greenfield work.

## Functional requirements

| Phase | Source | Required behavior |
| --- | --- | --- |
| Level 1 | §§01–02, pp. 2, 5 | Public list of upcoming published events with title, date, start and end time, venue and spots left. Details add a description and registration action. Hide ended events from the list. Show **Full** and disable registration at capacity. Register with full name, email and 11-digit Philippine mobile starting with `09`. Validate on both client and server and show field-level errors. Enforce capacity, event eligibility and one active registration per normalized email per event on the server. |
| Level 1 | §§03–04, pp. 2, 6–7 | Issue a unique secure ticket code and render that same code in a phone-sized QR ticket with event name, date, time, venue and attendee name. Recover a ticket with code plus either email or mobile. A mismatch returns **Ticket not found** without details. Staff signs in with username and password. Protect staff pages and APIs. Seed a demo account and document the local login. |
| Level 1 | §§05–06, pp. 3, 5–7 | Staff selects an event and submits a code by keyboard or a scanner that types it. Successful check-in records staff and time and shows the attendee name. A duplicate returns the original time. An unknown or wrong-event code shows **Invalid ticket**. The attendee list includes name, email, mobile, code, registration time and check-in status, with name/code search and registered/capacity and checked-in/registered totals. |
| Level 1 | pp. 1–2, 5 | Seed **Cebu Dev Meetup 2026** at **Ayala Center Cebu, Function Room 2**, capacity **30**, plus a second event that starts full. Supply an event-day fixture so staff can demonstrate check-in without changing clock or business rules. |
| Level 2 | §§07–09, pp. 3, 5, 7 | Staff creates and edits events with title, description, venue, date, start/end, capacity and Draft/Published/Closed status. Public browsing shows Published events. Closed events reject new registration. Require valid date/time, ordered start/end and capacity of at least one and at least current occupancy. Offer waitlist sign-up at capacity, return live FIFO position and issue no working QR until promotion. Staff promotes the first waiter when a spot opens. Attendees cancel with code and email. Staff may cancel eligible registrations. Checked-in tickets cannot be cancelled. |
| Level 2 | §§10–11, pp. 4, 7 | Dashboard reports capacity, confirmed, waitlisted, cancelled, checked in, and no-shows from event start. Check-in counter refreshes after a check-in. Staff can export one event's attendee list to CSV. Undo restores a checked-in registration to Confirmed and records who performed the undo and when. |
| Level 3 target | §§12–14, 17, pp. 4–5, 7 | Browser camera for phone and laptop with rear camera preferred, shared check-in API, manual fallback, and an approximately two-second result before scanning resumes. Prove one winner for the last seat and one successful check-in for a simultaneous pair. Reject guessed or altered codes and rate-limit lookup and check-in. Publish a reviewer-accessible HTTPS frontend and API and verify on a phone. |
| Level 3 stretch | §§15–16, pp. 4–5, 7 | Sandbox emails for confirmation and promotion with ticket details and a QR or link. Organizer manages events and staff. Door Staff checks in attendees only. Record event creation/editing, cancellation, promotion, check-in and undo with actor, action and time. |

## Non-functional requirements

- One mobile-first web application for desktop and mobile browsers. Use React, Vite, Tailwind CSS, reusable components, `qrcode.react`, and `html5-qrcode` for camera scanning. Use accessible labels, inline errors, text plus color for feedback, touch-friendly controls, keyboard support and visible focus. Provide loading, empty and error states. Free events are in scope.
- Use Spring Boot, Spring Data JPA, Flyway, Spring Security, JWT and BCrypt. Use PostgreSQL locally and Supabase when hosted. Keep backend layers explicit and frontend API configuration centralized. Use Git and GitHub and keep the code explainable in the assessment.
- Enforce admission, capacity, duplicate prevention and state transitions on the server. Use typed parameters or ORM queries, SQL constraints and explicit transactions. Personal data stays within verified ticket responses and authorized staff views. Keep credentials in local and hosting environment configuration and commit placeholders in `.env.example`.
- Interpret scheduling, event-day checks, reviewer-facing times and export date displays in `Asia/Manila`. Render event times in 12-hour AM/PM format regardless of browser timezone.
- Test business rules in Java unit and real PostgreSQL integration tests. Exercise registration, login, lookup and check-in in a browser. Verify responsive layout and actual cameras with recorded device and browser details. Report only observed outcomes in the README.
- Deliver a reviewer-accessible Git repository with source, migrations, demo seeds and `.env.example`. The README records level reached, stack, setup/run/seed commands, local demo login, data model, implemented features, known limitations and acceptance outcomes. Provide a 3–5 minute video or live walkthrough and the HTTPS link for Level 3. The demo covers phone registration, QR, success, duplicate and invalid scans, plus full event, waitlist and promotion for Level 2 onward.

## Decisions for approval

| Topic | Proposed behavior and reason |
| --- | --- |
| Level 3 grading | Target camera, concurrency, secure QR/rate limiting and HTTPS. The brief says pick at least three of six, requires a deployed link for Level 3 and also lists email and roles among acceptance checks. Confirm with the reviewer that acceptance checks for selected items determine the Level 3 gate. Record deferred email and roles as out of scope for that run and revisit if time permits. |
| Waitlist promotion | Staff explicitly promotes the FIFO head. Cancelling a confirmed booking increases spots left immediately, as the acceptance sequence expects. While the queue has entries, open seats are offered through staff promotion. New callers join the tail, which prevents bypassing earlier waiters. The detail screen explains seats awaiting promotion. |
| Contact verification | Lookup supports email or mobile. Self-cancellation requires the ticket code and email per §09, including when the attendee reached the ticket through mobile lookup. Ticket details can be retrieved after closing or ending through verified lookup. |
| Event lifecycle | Staff explicitly publishes and closes an event. Upcoming public list includes published events until their end time. Published past details may appear as **Ended** on direct links. Draft and Closed event details are unavailable through browsing. Tentative booking and waitlist cutoff is event end or staff closure, whichever happens first. Closing blocks new bookings and promotion while preserving event-day door check-in for existing confirmed tickets. |
| Event dates and check-in window | Use one Cebu calendar date per event form, reject end time at or before start and restrict newly published events to those that have not ended. For Confirmed tickets, allow entry on that Manila calendar day, including before start, consistent with the day-based rule. Wrong event/code takes priority, then stored ticket status, then the date gate for Confirmed tickets. Off-day Confirmed attempts show **Check-in is only available on the event day**. Confirm if a narrower window or overnight events are expected. |
| Timestamp storage | Use PostgreSQL timezone-aware timestamp fields with the session configured for Manila. PostgreSQL stores instants internally and returns them in the configured timezone. Manila remains authoritative for scheduling, calendar-day rules and display. Confirm this interpretation if the reviewer expects literal wall-clock values in the database. |
| Totals and no-shows | `registered` for occupancy and check-in totals equals Confirmed plus Checked-in. Dashboard buckets are disjoint. Show no-shows as the current Confirmed count starting at the event start, as §10 specifies. Table search filters rows while totals remain event-wide. |
| Ticket code and waiting reference | A single long random code works for manual entry, ticket lookup and QR and stays fixed through promotion. Waitlisted users receive a reference and position for lookup or manual status checks. Only Confirmed and Checked-in tickets render a QR. |
| Counter refresh | Refresh counts after a scan or undo, and poll while the visible check-in screen is idle to show updates from other devices. Keep the interval modest and stop when leaving the screen. |
| Demo dates and credentials | Use an explicitly enabled demo profile with a documented Manila seed date for the Meetup and a second full event. Default the Meetup to seed-day for a local walkthrough and set an approved future demo date for hosted review. Keep fixtures synthetic and use host-configured, reviewer-only credentials for the hosted demo. |

## Ten working days

This schedule starts on the first working day after approval. The reviewer receives the Level 3 target on Day 1. If a gate fails, use the following time to fix it before starting the next level. Complete and report the highest verified level by Day 10.

| Day | Planned work and exit evidence |
| --- | --- |
| 1 | Confirm the decision table and assessment target. Scaffold the frontend and backend, create the first Flyway migration, set up local PostgreSQL and fixture strategy, and establish the Manila clock and test baseline. |
| 2 | Implement public list/detail, capacity and registration rules, ticket QR, verified lookup and field-level feedback. Test validation, capacity, duplicate and lookup failures in PostgreSQL and the browser. |
| 3 | Implement staff login, protected routes/APIs, event selection, manual check-in and attendee list/search. Test credentials, access boundaries, event day, wrong-event tickets and duplicate timestamps. |
| 4 | Run the full Level 1 matrix and fix failures. Rehearse the seeded full event and mobile ticket walkthrough. Record evidence and pass Level 1 before beginning Level 2. |
| 5 | Add event editing and lifecycle, waitlist and FIFO promotion, and cancellation. Test transitions, queue fairness and capacity changes. |
| 6 | Add dashboard, counter, CSV and undo history. Verify counts, spreadsheet output, state history and all Level 2 acceptance checks. Rerun Level 1 flows and fix failures before beginning Level 3. |
| 7 | Add the camera with pause/result/resume and cleanup. Verify with a phone and laptop over a secure origin and test blocked-camera fallback. |
| 8 | Exercise synchronized PostgreSQL races for seats and check-in, add rate limits, and verify guessed/edited codes and throttling under expected door traffic. |
| 9 | With deployment and database authorization, configure approved Supabase, Render and Vercel resources, run and verify migrations, load demo fixtures and test live HTTPS, direct links and phone camera. Paid resources require explicit approval. Start stretch work only if target checks pass and Day 10 time remains protected. |
| 10 | Retest the chosen scope, finish the README and evidence, verify reviewer access and deliver the walkthrough or recording. Record any failed, blocked or out-of-scope checks. |

## Technical risks

| Risk | Planned control and evidence |
| --- | --- |
| Mobile camera denied, wrong lens, repeated reads or unavailable on a LAN HTTP address | Use top-level HTTPS and an explicit camera start action. Prefer the rear lens, allow camera selection, hold one scan request at a time, release tracks when leaving, and keep manual entry visible. Verify iOS Safari and Android Chrome where available plus a laptop camera. A desktop viewport emulator only covers layout. [MediaDevices specification](https://www.w3.org/TR/mediacapture-streams/) · [Html5Qrcode API](https://scanapp.org/html5-qrcode-docs/docs/apis/classes/Html5Qrcode) |
| Concurrent writes oversell capacity or overwrite a check-in | Serialize writes touching the same event using an event row lock, then lock registrations where applicable. Count and validate in the transaction and cover collisions with separate real PostgreSQL sessions. [PostgreSQL row locking](https://www.postgresql.org/docs/current/explicit-locking.html) |
| JWT leakage or accidental access to staff APIs | Use short-lived in-memory bearer tokens, BCrypt passwords, API authorization and exact allowed frontend origins. Keep PII and tokens out of logs and cache. Verify unprivileged and expired-token requests via HTTP. |
| Hosted connectivity, cold start or misrouted frontend paths | Verify the Render-to-Supabase JDBC endpoint and TLS, migration access, health endpoint, frontend deep links and allowed origin. Measure a cold and warm load before handoff. Use an approved session pooler connection if the environment needs IPv4. [Supabase connection modes](https://supabase.com/docs/guides/database/connecting-to-postgres) · [Render Docker deployments](https://render.com/docs/docker) · [Vite on Vercel](https://vercel.com/docs/frameworks/frontend/vite) |
| Wrong event-day behavior on a browser or host in another zone | Inject a clock into the service, convert through `Asia/Manila`, and test across Manila midnight, event start and a browser in a different zone. [PostgreSQL date/time types](https://www.postgresql.org/docs/current/datatype-datetime.html) |
| Scope or approval timing threatens Day 10 | Use the gates above. Keep stretch email and roles behind the four priorities. Get deployment authorization in time for Day 9, and record the hosted check as blocked if approval or access is pending. |

See the [architecture, schema, and endpoints](architecture.md) and [requirements-to-test matrix](requirements-to-test-matrix.md).
