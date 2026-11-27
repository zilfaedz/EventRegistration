# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Stack

React and Vite with Tailwind CSS on the frontend. Java Spring Boot, Spring Data JPA, Flyway, Spring Security, JWT and BCrypt on the backend. PostgreSQL locally and Supabase for the hosted database. Use `qrcode.react` for tickets and `html5-qrcode` for browser scanning. The planned hosting targets are Vercel and Render. Use Git and GitHub for version control and reviewer access.

## Users

- Attendees browse free events, check availability, register, retrieve tickets after leaving the site, and show their QR at the venue. Attendee registration and ticket retrieval guide decisions when attendee and staff needs compete.
- Event staff verify tickets at the door and review attendee records. Level 2 adds event and waitlist management. Separate Organizer and Door Staff permissions are a Level 3 stretch feature.
- The CubeTech reviewer evaluates the mobile flow, business rules, implementation and test evidence for the internship assessment.

## Product Purpose

Give attendees a reliable way to reserve a place at a free event and give staff a shared record of admissions. An attendee can go from event details to a usable ticket on a phone. Staff can check that ticket against the selected event and identify repeat attempts without overwriting the original check-in time.

## Operating Context

Attendees and staff use the same responsive website from desktop and mobile browsers. At the door, staff start with manual entry. Browser camera scanning is a Level 3 priority, with manual entry available as a fallback. All scheduling, check-in date rules and displayed times use Asia/Manila. Display event times in 12-hour format with AM/PM.

## Capabilities and Constraints

- Level 1 covers browsing, registration, capacity, ticket retrieval, demo staff sign-in, manual check-in and attendee search. Registration asks for full name, email and an 11-digit Philippine mobile number starting with `09`. Ticket lookup requires the code and either the matching email or mobile number.
- Confirmed and Checked-in registrations occupy seats. Each event allows one active registration per email. Cancelled registrations allow the attendee to register again. A Confirmed ticket can be admitted only for the selected event on its Manila calendar day. Enforce these rules on the server.
- Level 2 adds event management, waitlists with FIFO promotion, cancellations, dashboard counts, CSV export and undo with staff identity and timestamp.
- Level 3 prioritizes browser camera check-in, integrity under simultaneous requests, secure QR codes and rate limiting, and HTTPS deployment. Sandbox email and role-based access with an audit log are stretch features. The reviewer has yet to confirm how the selected Level 3 items apply to the grading checklist.
- The assessment has ten working days. Complete and verify each level before beginning the next. Deployment, paid services and external database changes require user approval.

## Evidence on Hand

- [CubeTech assessment brief](docs/Event_Registration_QR_Checkin_Intern_Activity.pdf) defines the event, workflows and acceptance checks. Its required demo event is Cebu Dev Meetup 2026 at Ayala Center Cebu, Function Room 2, with a capacity of 30. The demo also needs a seeded full event and a demo staff account.
- [Delivery plan](docs/requirements-and-delivery-plan.md), [architecture](docs/architecture.md) and [test matrix](docs/requirements-to-test-matrix.md) document the proposed implementation and verification. Acceptance results will come from observed tests.

## Product Principles

- Make availability, registration and ticket retrieval easy to understand on a phone.
- Protect seat counts, ticket ownership and admission history on the server.
- Give door staff immediate, readable results and a manual way to check in attendees.
- Use synthetic demo data and record actual test outcomes for the reviewer.

## Accessibility & Inclusion

Use labeled forms, field-level errors, visible keyboard focus, readable ticket details and touch-friendly check-in controls. Communicate outcomes with text as well as color. Support mobile and desktop layouts and keep the manual check-in path available when camera access is unavailable.
