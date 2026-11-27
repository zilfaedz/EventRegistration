# Requirements-to-test matrix

**Baseline:** [CubeTech assessment brief](Event_Registration_QR_Checkin_Intern_Activity.pdf), all eight pages, plus the supplied project request. IDs in this matrix are referenced in planned test evidence and the submission README. All checks are **Not run** at the planning stage.

| Test method | Evidence to record |
| --- | --- |
| Unit | Test method and result. Inject a deterministic Manila clock for boundary cases. |
| API/DB | Integration test against PostgreSQL with Flyway. Record HTTP outcome and persisted invariants. Use isolated fixtures and separate DB sessions for concurrency tests. |
| Browser | Automated workflow or documented manual steps with browser, viewport, observed result and evidence reference. |
| Device/hosted | Model, OS, browser, origin, date, result and screenshot or video if useful. Use actual hardware for camera checks. Keep tickets and login credentials out of shared evidence. |
| Review | Inspect committed configuration, docs, schema, demo artifacts and authorized hosted settings where relevant. |

Use a seeded Meetup on the controlled Manila event day, a second full Published event, a separate valid ticket for wrong-event checks, and synthetic staff and attendee fixtures. Capture enough detail to repeat a failure. In the README, report **Pass**, **Fail**, **Blocked**, **Not run** or **Out of scope** per ID. Record a Pass only for observed results. A gate requires all acceptance checks in the selected phase to pass, with Level 3 scope confirmed by the reviewer as described in the [delivery plan](requirements-and-delivery-plan.md).

## Level 1 assessment checks

| ID | Brief reference | Test and expected result | Method |
| --- | --- | --- | --- |
| L1-01 | §01–03, p. 6 | On a phone-sized viewport, register for Cebu Dev Meetup 2026. The ticket shows the QR, code, attendee name, event, date, time and venue without horizontal scrolling. | Browser |
| L1-02 | §03, p. 6 | Read the ticket with an independent phone QR reader. Its decoded text exactly matches the displayed manual code. | Device |
| L1-03 | §03, p. 7 | Refresh and recover the same ticket with its code and email. Repeat with code and mobile. | Browser/API |
| L1-04 | §03, p. 7 | Try a wrong code, wrong email and wrong mobile in separate attempts. Each returns **Ticket not found** without any ticket or attendee fields. | Browser/API |
| L1-05 | §02, p. 7 | Submit the same email twice for one event, including case/whitespace variation. Second attempt returns a friendly duplicate message, and only one row exists. Same email can book another event. | Browser/API/DB |
| L1-06 | §02, p. 7 | Submit a bad email and a 10-digit mobile. Both have inline errors. Send the invalid payload directly to verify both server errors. Add missing fields and a non-`09` number as negative inputs. | Unit/Browser/API |
| L1-07 | §01, p. 7 | Open the seeded full event. It shows **Full**, zero spots and disabled Register. | Browser |
| L1-08 | §04, p. 7 | Visit a staff URL while signed out and land on sign-in. Call each protected API directly without credentials and expect `401`. | Browser/API |
| L1-09 | §05, p. 7 | Sign in, select the event and submit a valid confirmed code on the Manila event day. Expect green **Checked in** with name and one persisted time/staff ID. | Browser/API/DB |
| L1-10 | §05, p. 7 | Submit the same code again. Expect yellow **Already checked in**, original time and no mutation to the original stamp or staff ID. | Browser/API/DB |
| L1-11 | §05, p. 7 | Submit a made-up code and a real code from another event. Both show red **Invalid ticket** without attendee details. | Browser/API |
| L1-12 | §06, p. 7 | Verify registered/capacity and checked-in/registered on the same fixture before and after a successful check-in. Compare with saved records. | Browser/API/DB |

## Level 1 supporting checks

| ID | Requirement | Test and expected result | Method |
| --- | --- | --- | --- |
| L1-13 | Event browse and details | Upcoming list has required summary fields and links to the description and registration action. Ended events are hidden from the list and cannot be booked by direct API call. Meetup fixture has capacity 30 and the specified venue. | Browser/API/DB |
| L1-14 | Capacity at write time | Call registration directly for a full event and resubmit from a page whose displayed availability is stale. Expect `EVENT_FULL`, no ticket and unchanged occupancy. | Browser/API/DB |
| L1-15 | Ticket identity and DB constraints | Generate codes for distinct registrations, check format/uniqueness and verify a forced duplicate code cannot persist. Probe invalid event time, capacity, mobile and check-in metadata through isolated DB fixtures. | Unit/API/DB |
| L1-16 | Staff sign-in and isolation | Valid demo credentials grant staff access. Wrong credentials, altered or expired JWTs fail. The password column contains a BCrypt hash and staff DTOs expose neither password nor hash. Sign-out clears the staff session in the browser. | Browser/API/DB |
| L1-17 | Manila scheduling and admission | Fix clocks immediately before and after Manila midnight around the event date. A Confirmed ticket transitions only on that date. In a browser set to another timezone, event and check-in times remain Manila AM/PM. | Unit/API/Browser |
| L1-18 | Attendee search and columns | Verify name, email, mobile, code, registration time and checked-in status. Partial name and exact code searches return the appropriate rows. Empty results are explained and totals stay event-wide. | Browser/API |
| L1-19 | Accessibility and responsive states | Verify keyboard navigation, visible focus, label and error associations, touch targets, loading/empty/error feedback, and check-in results readable without color. Exercise phone and desktop widths. | Browser/Device |
| L1-20 | Migrations, fixtures and secrets | Migrate empty PostgreSQL, run the demo seed twice and verify the two fixtures and BCrypt demo user without duplicates. Check that tracked env samples contain placeholders and private endpoints and lookup responses cannot be cached. | API/DB/Review |

## Level 2 assessment checks

| ID | Brief reference | Test and expected result | Method |
| --- | --- | --- | --- |
| L2-01 | §07, p. 7 | Create a Draft and verify it is absent from both public list and direct details. Publish it and check both are accessible. | Browser/API |
| L2-02 | §07, p. 7 | Try saving end before start. Show a clear validation error and preserve previous data. | Unit/Browser/API |
| L2-03 | §07, p. 7 | Lower capacity below Confirmed plus Checked-in. Reject and show why. Allow capacity equal to occupancy. | Browser/API/DB |
| L2-04 | §08, p. 7 | Fill an event and join with two unique emails. Return positions #1 and #2 and references without a working QR. Lookup reproduces current positions. | Browser/API |
| L2-05 | §08, p. 7 | Submit a waiting reference at the door. Show **On waitlist — not confirmed** and preserve state. | Browser/API/DB |
| L2-06 | §09, p. 7 | Cancel a confirmed reservation. Available spots increase by one immediately, and its code returns **Cancelled** at the door. | Browser/API/DB |
| L2-07 | §08, p. 7 | After freeing a seat, promote the first waiter. Its code stays the same and works on the event day. Second waiter's position becomes #1. | Browser/API/DB |
| L2-08 | §09, p. 7 | Attempt to cancel a checked-in ticket as both attendee and staff. Both actions fail without changing state. | Browser/API/DB |
| L2-09 | §11, p. 7 | Undo check-in. Verify staff ID, undo time and original check-in data in history. Check in again and verify a fresh stamp. | Browser/API/DB |
| L2-10 | §10, p. 7 | Verify dashboard buckets against persisted registrations and the attendee list. Export one event's CSV and open in Excel, verifying headers, accented text and quoted values. | Browser/API/DB/Manual Excel |

## Level 2 supporting checks

| ID | Requirement | Test and expected result | Method |
| --- | --- | --- | --- |
| L2-11 | Event editing and closing | Save valid edits and verify public state. Reject invalid date, equal times and capacity zero. Close a Published event and verify browse/detail visibility and that direct booking, joining and promotion are blocked. Verify checked-in history and verified ticket lookup survive closure, and existing confirmed tickets remain admissible on the event date. | Unit/Browser/API/DB |
| L2-12 | Cancellation proof and re-registration | Wrong email or mobile-only proof cannot cancel. Verify valid owner cancellation through lookup and authorized staff cancellation from attendee list. Verify Cancelled releases email uniqueness and that a pending Waitlisted registration still blocks a duplicate. | Browser/API/DB |
| L2-13 | FIFO fairness and waitlist cancellation | Cancel a waiting entry and verify position updates and unchanged occupancy. Free a seat with waiting entries and verify a new attendee cannot bypass the queue. Promote fixtures with identical queue timestamps in stable ID order. Reject promotion without a seat or without a waiter. | Unit/API/DB |
| L2-14 | Dashboard and live counter | Before start, no-show count is omitted. At and after start, it equals Confirmed while Checked-in remains a separate count. Verify counter changes after a local check-in and undo and after an update from a second staff session while the check-in page is visible. | Unit/Browser/API |
| L2-15 | CSV safety and scope | Verify export contains only the selected event, is denied without authentication and handles commas, quotes and cells starting with spreadsheet formula characters. | API/DB/Review |
| L2-16 | Upgrade safety and regressions | Upgrade a representative Level 1 database. Confirm persisted ticket codes, occupancy, active-email constraint and prior admission stamp still behave. Rerun Level 1 flows with Level 2 features enabled. The explicit waitlist action replaces the disabled-only behavior for full Published events. | API/DB/Browser |

## Level 3 assessment checks

| ID | Brief reference | Test and expected result | Method | Scope |
| --- | --- | --- | --- | --- |
| L3-01 | §12, p. 7 | Scan a valid ticket from a second phone on a real mobile camera and a laptop camera. Exactly one request occurs during processing, result remains visible about two seconds and a different ticket can then be scanned automatically. | Device/Browser/API | Target |
| L3-02 | §13, p. 7 | Release two browsers or API clients against the same last available seat with a synchronization barrier. One is Confirmed, the other is Full or Waitlisted depending on request. Check final occupancy. | API/DB/Browser | Target |
| L3-03 | §13, p. 7 | From two authenticated devices or independent API sessions, send the same ticket simultaneously for its event. One says **Checked in**, the other **Already checked in** with the same first timestamp. Verify the saved staff/time belongs to the winner. | Device/API/DB | Target |
| L3-04 | §14, p. 7 | Submit an invented sequential code and an edited valid code. Both remain invalid with no admission recorded. Verify token generation uses the documented random source and entropy. | API/DB/Review | Target |
| L3-05 | §15, p. 7 | Register and promote separate eligible attendees. Verify both intended messages arrive in the sandbox with ticket details and usable QR. A rollback leaves no message and lost-response retry does not create a second outbox entry. | API/DB/Sandbox | Stretch |
| L3-06 | §16, p. 7 | Door Staff cannot create or edit events through the UI or API. Organizer can. Verify Door Staff can check in and other organizer actions are denied by the API. | Browser/API | Stretch |
| L3-07 | §17, p. 7 | Open deployed link on phone over HTTPS, load staff deep link, sign in and scan successfully. Confirm frontend-to-API TLS and valid approved Supabase configuration. | Hosted/Device | Target |

## Level 3 supporting checks

| ID | Requirement | Test and expected result | Method | Scope |
| --- | --- | --- | --- | --- |
| L3-08 | Camera fallback and cleanup | Prefer rear-facing mobile camera. Deny permission and repeat with no camera. Manual ticket entry still works through the same POST. Switch events or leave during scanning and verify tracks are released and stale responses do not update the current screen. | Browser/Device | Target |
| L3-09 | Rate limits | Reach the configured limits separately on lookup and authenticated check-in. Verify `429`, `Retry-After`, recovery after expiry and tolerance of ordinary door throughput. Verify untrusted forwarded headers cannot reset IP limits. | API/Hosted | Target |
| L3-10 | Transaction integrity under other races | Concurrent same-email booking yields one active record. Race promotion against a new booking or capacity edit and check for no overbooking. Race check-in against cancellation and verify the final state and response match one serial order. | API/DB | Target |
| L3-11 | Deployment smoke | Verify active health, fresh migration/schema, seeded fixtures, HTTPS, direct route reload, approved CORS origin and cold/warm page-to-API behavior. Run core smoke tests on the reviewer-facing link with synthetic data. | Hosted/Device/Review | Target |
| L3-12 | Audit and staff management | Record event creation/editing, attendee or staff cancellation, promotion, check-in and undo with actor, action, target and time. Door Staff cannot see the audit history. Disable a staff account and verify it loses access on the next request. | API/DB/Browser | Stretch |

## Submission and phase evidence

| ID | Requirement | Verification |
| --- | --- | --- |
| S-01 | Day 1 / Day 10, pp. 1, 7 | Record the level proposed to the reviewer and confirm the Day 10 submission cutoff. |
| S-02 | Reviewer-accessible repository, p. 7 | Confirm reviewer access, source, migration history, synthetic seeds and `.env.example`. Verify local instructions from a clean checkout. |
| S-03 | README and results, pp. 4, 7 | Verify stack, setup/run/seed, local demo login, data model, features, limitations, how concurrency is prevented, and observed pass/fail with any blocked checks and their causes. Include the highest verified level. |
| S-04 | Demo and run link, p. 8 | Time a 3–5 minute video or conduct a live walkthrough of phone registration, QR, success, duplicate and invalid checks. For Level 2+, include full event, waitlist and promotion. For Level 3, verify phone access and camera via the submitted HTTPS link. |
