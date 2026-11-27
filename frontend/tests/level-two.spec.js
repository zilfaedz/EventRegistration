import { expect, test } from '@playwright/test'
import { readFile } from 'node:fs/promises'
import { randomUUID } from 'node:crypto'

const username = process.env.DEMO_STAFF_USERNAME || 'demo-staff'
const password = process.env.DEMO_STAFF_PASSWORD || 'local-test-password'

function manilaToday() {
  const date = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Manila', year: 'numeric', month: '2-digit', day: '2-digit',
  })
  const parts = Object.fromEntries(date.formatToParts().map(({ type, value }) => [type, value]))
  return [parts.year, parts.month, parts.day].join('-')
}

function details(capacity) {
  return {
    title: 'Level 2 browser ' + randomUUID().slice(0, 8),
    description: 'Synthetic event for the browser acceptance test.',
    venue: 'Cebu City',
    date: manilaToday(),
    startTime: '00:00',
    endTime: '23:59',
    capacity,
  }
}

async function uiSignIn(page) {
  await page.goto('/staff/check-in')
  await page.getByLabel('Username').fill(username)
  await page.getByLabel('Password').fill(password)
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page.getByRole('heading', { name: 'Check in attendees' })).toBeVisible()
}

async function fillEvent(page, event) {
  for (const [label, value] of Object.entries({
    Title: event.title, Description: event.description, Venue: event.venue,
    'Event date': event.date, 'Start time': event.startTime, 'End time': event.endTime,
    Capacity: String(event.capacity),
  })) await page.getByLabel(label, { exact: true }).fill(value)
}

function eventRow(page, title) {
  return page.getByRole('listitem').filter({ has: page.getByRole('heading', { name: title, exact: true }) })
}

async function assertFits(page) {
  const sizes = await page.evaluate(() => [document.documentElement.scrollWidth, window.innerWidth])
  expect(sizes[0]).toBeLessThanOrEqual(sizes[1])
}

async function registerAttendee(page, id, name, waitlist) {
  const email = randomUUID() + '@example.test'
  await page.goto('/events/' + id)
  await page.getByRole('link', { name: waitlist ? 'Join waitlist' : 'Register', exact: true }).click()
  await page.getByLabel('Full name').fill(name)
  await page.getByLabel('Email address').fill(email)
  await page.getByLabel('Mobile number').fill('09171234567')
  await page.getByRole('button', { name: waitlist ? 'Join waitlist' : 'Confirm registration' }).click()
  await expect(page.getByRole('heading', { name: waitlist ? 'Your waitlist entry' : 'Your ticket' })).toBeVisible()
  if (waitlist) await expect(page.getByRole('img', { name: 'Ticket QR code' })).toHaveCount(0)
  return { email, code: await page.getByTestId('ticket-code').innerText() }
}

async function lookup(page, ticket) {
  await page.getByRole('link', { name: 'Find my ticket', exact: true }).click()
  await page.getByLabel('Ticket code').fill(ticket.code)
  await page.getByLabel('Email address').fill(ticket.email)
  await page.getByRole('button', { name: 'Find ticket' }).click()
}

async function scan(page, code) {
  await page.getByLabel('Ticket code').fill(code)
  await page.getByRole('button', { name: 'Check in ticket' }).click()
}

test('staff creates, validates, publishes, edits and closes an event', async ({ page, request }) => {
  const event = details(3)
  await uiSignIn(page)
  await page.getByRole('link', { name: 'Manage events', exact: true }).click()
  await page.getByRole('link', { name: 'Create event' }).click()
  await fillEvent(page, { ...event, startTime: '08:00', endTime: '07:00' })
  await assertFits(page)
  await page.getByRole('button', { name: 'Save draft' }).click()
  await expect(page.getByText('End time must be after start time.')).toBeVisible()
  await fillEvent(page, event)
  await page.getByRole('button', { name: 'Save draft' }).click()

  const row = eventRow(page, event.title)
  await expect(row.getByText('Draft', { exact: true })).toBeVisible()
  let publicEvents = await (await request.get('/api/events')).json()
  expect(publicEvents.some((item) => item.title === event.title)).toBe(false)
  await row.getByRole('button', { name: 'Publish ' + event.title }).click()
  await expect(row.getByText('Published', { exact: true })).toBeVisible()
  publicEvents = await (await request.get('/api/events')).json()
  const published = publicEvents.find((item) => item.title === event.title)
  expect(published).toBeTruthy()

  for (let index = 0; index < 2; index++) {
    const result = await request.post('/api/events/' + published.id + '/registrations', {
      data: { fullName: 'Capacity fixture', email: randomUUID() + '@example.test', mobile: '09171234567' },
    })
    expect(result.status()).toBe(201)
  }

  await row.getByRole('link', { name: 'Edit ' + event.title }).click()
  await expect(page.getByLabel('Event date')).toHaveValue(event.date)
  await page.getByLabel('Capacity').fill('1')
  await page.getByRole('button', { name: 'Save changes' }).click()
  await expect(page.getByText('Enter 2 or more.')).toBeVisible()
  await page.getByLabel('Capacity').fill('2')
  await page.getByRole('button', { name: 'Save changes' }).click()
  await expect(row.getByText('2 of 2 seats registered')).toBeVisible()
  await row.getByRole('button', { name: 'Close ' + event.title }).click()
  await page.getByRole('button', { name: 'Confirm closure' }).click()
  await expect(row.getByText('Closed', { exact: true })).toBeVisible()
  expect((await request.get('/api/events/' + published.id)).status()).toBe(404)
})

test('attendee and staff complete waitlist, cancellation, promotion, live counts, undo and export', async ({ page, context, request }, testInfo) => {
  const event = details(1)
  const login = await request.post('/api/staff/auth/login', { data: { username, password } })
  expect(login.ok()).toBeTruthy()
  const { token } = await login.json()
  const headers = { Authorization: 'Bearer ' + token }
  const draft = await request.post('/api/staff/events', { headers, data: event })
  expect(draft.status()).toBe(201)
  const { id } = await draft.json()
  expect((await request.post('/api/staff/events/' + id + '/publish', { headers })).status()).toBe(200)

  const attendee = await context.newPage()
  const owner = await registerAttendee(attendee, id, 'José, "Owner"', false)
  const first = await registerAttendee(attendee, id, 'First waitlisted guest', true)
  await expect(attendee.getByText('#1', { exact: true })).toBeVisible()
  const second = await registerAttendee(attendee, id, 'Second waitlisted guest', true)
  await expect(attendee.getByText('#2', { exact: true })).toBeVisible()

  await uiSignIn(page)
  await page.getByLabel('Event', { exact: true }).selectOption(String(id))
  const counter = page.getByRole('status', { name: 'Live check-in count' })
  await expect(counter).toHaveText('0 / 1 checked in')
  await scan(page, first.code)
  await expect(page.getByText('On waitlist — not confirmed')).toBeVisible()

  await lookup(attendee, owner)
  await attendee.getByRole('button', { name: 'Cancel registration', exact: true }).click()
  await attendee.getByLabel('Registration email').fill(owner.email)
  await attendee.getByRole('button', { name: 'Confirm cancellation' }).click()
  await expect(attendee.getByRole('heading', { name: 'Registration cancelled' })).toBeVisible()
  expect((await (await request.get('/api/events/' + id)).json()).spotsLeft).toBe(1)
  await scan(page, owner.code)
  await expect(page.getByText('Cancelled', { exact: true })).toBeVisible()

  await page.getByRole('link', { name: 'View attendees', exact: true }).click()
  await page.getByRole('button', { name: 'Promote next attendee' }).click()
  await expect(page.getByText('First waitlisted guest was promoted.')).toBeVisible()
  await lookup(attendee, first)
  await expect(attendee.getByRole('img', { name: 'Ticket QR code' })).toBeVisible()
  await expect(attendee.getByTestId('ticket-code')).toHaveText(first.code)
  await lookup(attendee, second)
  await expect(attendee.getByText('#1', { exact: true })).toBeVisible()

  await page.getByRole('link', { name: 'Back to check-in' }).click()
  await page.getByLabel('Event', { exact: true }).selectOption(String(id))
  await expect(counter).toHaveText('0 / 1 checked in')
  await scan(page, first.code)
  await expect(counter).toHaveText('1 / 1 checked in')
  await expect(page.getByText('First waitlisted guest')).toBeVisible()

  await page.getByRole('link', { name: 'View attendees', exact: true }).click()
  await page.getByRole('button', { name: 'Undo check-in for First waitlisted guest' }).click()
  await page.getByRole('button', { name: 'Confirm undo' }).click()
  await expect(page.getByText(/Check-in undone by Demo Staff/)).toBeVisible()
  await page.getByRole('button', { name: 'Cancel registration for Second waitlisted guest' }).click()
  await page.getByRole('button', { name: 'Confirm cancellation' }).click()
  await expect(page.getByText('Second waitlisted guest’s registration was cancelled.')).toBeVisible()
  await assertFits(page)

  const downloadPromise = page.waitForEvent('download')
  await page.getByRole('button', { name: 'Export CSV' }).click()
  const download = await downloadPromise
  expect(download.suggestedFilename()).toBe('event-' + id + '-attendees.csv')
  const text = await readFile(await download.path(), 'utf8')
  expect(text).toContain('"José, ""Owner"""')
  expect(text).toContain(first.code)
  if (process.env.CAPTURE_LEVEL_TWO === 'true' && testInfo.project.name === 'desktop') {
    await download.saveAs('../.local/level2-attendees-excel.csv')
  }

  await page.getByRole('link', { name: 'Dashboard', exact: true }).click()
  const row = eventRow(page, event.title)
  for (const [label, expected] of Object.entries({
    Capacity: '1', Confirmed: '1', Waitlisted: '0', Cancelled: '2', 'Checked in': '0', 'No-shows': '1',
  })) await expect(row.locator('dl > div').filter({ has: page.getByText(label, { exact: true }) }).locator('dd')).toHaveText(expected)
  await assertFits(page)
  if (process.env.CAPTURE_LEVEL_TWO === 'true') {
    await page.screenshot({ path: '../.impeccable/review/level2-dashboard-' + testInfo.project.name + '.png' })
  }
  await page.getByRole('link', { name: 'Staff check-in', exact: true }).click()
  await page.getByLabel('Event', { exact: true }).selectOption(String(id))
  await scan(page, first.code)
  await expect(counter).toHaveText('1 / 1 checked in')
})
