---
name: Event Registration
description: A venue wayfinding system for event discovery, ticket retrieval, and check-in.
colors:
  primary: "#153b2e"
  forest-hover: "#215946"
  focus: "#206758"
  mint: "#e4eee1"
  availability-open: "#edf4e7"
  availability-closed: "#f9eacb"
  availability-closed-text: "#664313"
  paper: "#f4f6ef"
  surface: "#fff"
  ink: "#162c24"
  muted: "#436157"
  line: "#cad7cb"
  field-line: "#9aafa3"
  field-error: "#9e3027"
typography:
  display:
    fontFamily: "Manrope Variable, Segoe UI, sans-serif"
    fontSize: "4.25rem"
    fontWeight: 800
    lineHeight: 1.02
    letterSpacing: "-.037em"
  headline:
    fontFamily: "Manrope Variable, Segoe UI, sans-serif"
    fontSize: "1.65rem"
    fontWeight: 800
    lineHeight: 1.25
    letterSpacing: "-.025em"
  body:
    fontFamily: "Manrope Variable, Segoe UI, sans-serif"
    fontSize: "1rem"
    fontWeight: 400
    lineHeight: 1.5
  label:
    fontFamily: "Manrope Variable, Segoe UI, sans-serif"
    fontSize: ".875rem"
    fontWeight: 700
    lineHeight: 1.25rem
  action:
    fontFamily: "Manrope Variable, Segoe UI, sans-serif"
    fontSize: ".875rem"
    fontWeight: 800
    lineHeight: 1.25rem
  date-day:
    fontFamily: "Manrope Variable, Segoe UI, sans-serif"
    fontSize: "2.6rem"
    fontWeight: 800
    lineHeight: 1
    letterSpacing: "-.04em"
  ticket-code:
    fontFamily: "ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, Liberation Mono, Courier New, monospace"
    fontSize: "1rem"
    fontWeight: 700
    lineHeight: 1.5
rounded:
  control: ".5rem"
  inset: ".75rem"
  panel: "1rem"
spacing:
  item: ".5rem"
  compact: ".75rem"
  regular: "1rem"
  room: "1.25rem"
  wide: "1.5rem"
  spacious: "2rem"
components:
  button-primary:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.surface}"
    typography: "{typography.action}"
    rounded: "{rounded.control}"
    padding: ".625rem 1rem"
  button-primary-hover:
    backgroundColor: "{colors.forest-hover}"
  button-secondary:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.primary}"
    typography: "{typography.action}"
    rounded: "{rounded.control}"
    padding: ".625rem 1rem"
  button-secondary-hover:
    backgroundColor: "{colors.mint}"
  field-input:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.ink}"
    typography: "{typography.body}"
    rounded: "{rounded.control}"
    padding: ".5rem .75rem"
  navigation:
    backgroundColor: "{colors.primary}"
    textColor: "#e0eee5"
    typography: "{typography.label}"
  ticket-status:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.surface}"
    typography: "{typography.label}"
    padding: ".25rem .75rem"
  panel:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.ink}"
    rounded: "{rounded.panel}"
    padding: "1.25rem"
  date-block:
    backgroundColor: "{colors.mint}"
    textColor: "{colors.primary}"
    rounded: "{rounded.inset}"
    padding: ".5rem"
  availability-open:
    backgroundColor: "{colors.availability-open}"
    textColor: "{colors.primary}"
    typography: "{typography.label}"
    rounded: "{rounded.inset}"
    padding: ".625rem .75rem"
  availability-closed:
    backgroundColor: "{colors.availability-closed}"
    textColor: "{colors.availability-closed-text}"
    typography: "{typography.label}"
    rounded: "{rounded.inset}"
    padding: ".625rem .75rem"
  notice:
    backgroundColor: "{colors.mint}"
    textColor: "{colors.ink}"
    rounded: "{rounded.inset}"
    padding: "1rem"
  notice-warning:
    backgroundColor: "#fff1d3"
    textColor: "#634418"
    rounded: "{rounded.inset}"
    padding: "1rem"
---

# Design System: Event Registration

## Overview

**Creative North Star: "Venue wayfinding"**

A forest-green header anchors a daylight interface. Event titles, dates, and venues read like a directory. A tinted inset holds availability alongside the next action, so attendees can decide where to go without losing the event context.

White panels and fine borders give forms and check-in results a consistent place to land. The ticket uses the same materials, with mint behind the event details and a clear white field for the QR and copyable code.

**Key Characteristics:**

- Forest navigation over pale paper.
- Bold Manrope headings with tabular numerals for calendar days and staff totals.
- Labeled availability and outcomes in softly tinted panels.
- QR and ticket code first on phone screens.

## Colors

### Primary

- **Forest** anchors the header, primary buttons, ticket status, and action text. **Forest Hover** lightens filled buttons on hover. **Focus Green** outlines focused controls on light surfaces.

### Secondary

- **Mint** groups date blocks, ticket details, table headings, and neutral notices. **Open Green** identifies the availability strip for bookings with seats remaining.

### Tertiary

- **Closed Amber** and **Amber Text** work together for Full and Ended availability. Notices use distinct success, warning, and error tints and borders. **Field Error** colors the message next to an invalid input.

### Neutral

- **Paper** is the page canvas. **White** gives rows, forms, and QR codes a clear surface. **Ink** carries headings and main copy, with **Muted Green** for hints and event metadata.
- **Sage Line** bounds cards and divides rows. **Field Line** gives inputs a stronger edge.

**The Text Status Rule.** Pair every availability tint and check-in outcome with an explicit text label. Seat counts carry the information in an open availability strip, and the bar reinforces the fraction.

## Typography

Manrope Variable carries headings, body text, and controls, with Segoe UI and sans-serif fallbacks. Ticket codes use the system monospace stack.

- **Display** uses extra-bold type (800) for the page title. The fluid size runs from 2.15rem to 4.25rem at 5.4vw with a 1.02 line height. Balance title lines at a maximum of 18ch.
- **Headline** uses extra-bold type (800) for section and event titles, rising from 1.25rem to 1.65rem at 640px. The event name inside a ticket is 1.6rem, rising to 2rem at the same breakpoint.
- **Body** starts at 1rem. Event facts span .875rem to 1rem with relaxed leading. Supporting copy caps at 68ch.
- **Labels and actions** use .875rem. Navigation, status chips, and metadata labels use bold (700). Field labels and buttons use extra-bold (800).
- **Calendar day numerals** run from 1.8rem to 2.6rem, with an uppercase month label above. **Ticket codes** run from .875rem to 1rem and can break within long values.

**The Tabular Numerals Rule.** Align calendar day numerals and staff totals with tabular figures.

## Layout

The shared shell centers at 72rem with side padding of 1.25rem, 2rem from 640px, and 3rem from 1024px. Single-task forms cap at 40rem and the ticket at 56rem. The main region expands vertically so the footer sits at the bottom of short pages.

Use .5rem gaps within related facts and 1rem gaps between panels. Directory rows have .75rem gaps and 1rem padding on phones, increasing to 1rem gaps and 1.5rem padding at 640px. The directory starts with a date beside the event facts and a full-width action row underneath. At 860px the availability strip and action move beside the facts as a third column.

Event details and the ticket gain a second column at 768px. The ticket displays its QR and code first in the narrow layout. On wider screens, the mint event details sit to the left of the white QR panel.

## Elevation & Depth

**The Flat Surface Rule.** Establish hierarchy with tonal fills, fine borders, and inset sections. Cards and forms sit flat on the page canvas. The header uses a 2px inset shadow as an underline for the current or hovered link.

## Shapes

Use small corners on controls (.5rem), medium corners on date blocks, availability strips, and notices (.75rem), and broad corners on panels and directory rows (1rem). Ticket status and the slim availability track use full rounding. Clip the ticket's mint and white sections to its outer radius and divide them with a dashed seam.

## Components

### Buttons

Primary actions use white on forest. Secondary actions use a white fill, forest text, and a sage border. Both have a 44px minimum height. Primary hover lightens the forest fill, and secondary hover adds mint. Both shift down 1px on press and use a 160ms ease-out transition for fill and movement. Reduced-motion settings remove transitions. A disabled button uses a muted fill, label, and border.

### Inputs and fields

White inputs and selects use a defined border and a 48px minimum height. Place the label above the control and associate hint and error text with the field. Invalid text inputs use a red border and nearby error text. The keyboard focus outline is 3px wide with a 3px offset.

### Navigation

The brand combines a small ticket outline in a lime square with a bold wordmark. Navigation links stay visible and wrap below the brand on narrow screens. Use a lime underline for the current or hovered route and a lime outline for keyboard focus in the header.

### Panels, status, and notices

White panels use fine sage borders and roomy internal spacing, starting at 1.25rem for the shared panel. The forest ticket chip names the admission status in white. Notices use a tinted background, a thin border, and an explicit message. Staff outcomes begin with a bold result label and add attendee or check-in time details when available.

### Date blocks and availability

Use the mint date block as a fixed-width scan point next to event facts. The open availability strip shows the count and a 6px track. Full availability uses a closed amber strip and an empty track. Ended availability uses the same closed tint with a text label.

### Ticket

The ticket pairs the event and attendee facts with a 228px QR canvas that can shrink within its panel. The white code region groups the scan target, text code, copy button, and live copy feedback. The dashed seam runs across the stacked layout and vertically in the two-column layout.

## Do's and Don'ts

### Do

- **Do** use the same forest treatment for primary actions and retain the 44px minimum button height.
- **Do** keep event time and venue under the event title and place availability beside the detail action.
- **Do** pair validation and check-in colors with a visible message and preserve keyboard focus outlines.
- **Do** keep the QR, readable ticket code, and copy action together on white.

### Don't

- **Don't** rely on a colored fill or the seat track alone to communicate booking status.
- **Don't** apply card shadows to the flat, bordered directory and form panels.
