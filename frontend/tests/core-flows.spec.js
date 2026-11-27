import { expect, test } from '@playwright/test'
import { randomUUID } from 'node:crypto'
import jsQR from 'jsqr'

async function openMeetup(page) {
  await page.goto('/')
  await page.getByRole('link', { name: 'Cebu Dev Meetup 2026', exact: true }).click()
}

test('attendee registers, refreshes, and recovers a ticket', async ({ page }) => {
  const email = 'browser-' + randomUUID() + '@example.test'
  await openMeetup(page)
  await expect(page.getByText(/6:00\s*PM/)).toBeVisible()
  await page.getByRole('link', { name: 'Register' }).click()
  await page.getByLabel('Full name').fill('Browser Attendee')
  await page.getByLabel('Email address').fill('invalid')
  await page.getByLabel('Mobile number').fill('0912345678')
  await page.getByRole('button', { name: 'Confirm registration' }).click()
  await expect(page.getByText('Enter a valid email address.')).toBeVisible()
  await expect(page.getByText('Use 11 digits starting with 09.')).toBeVisible()
  await page.getByLabel('Email address').fill(email)
  await page.getByLabel('Mobile number').fill('09171234567')
  await page.getByRole('button', { name: 'Confirm registration' }).click()
  await expect(page.getByRole('heading', { name: 'Your ticket' })).toBeVisible()
  const qr = page.getByRole('img', { name: 'Ticket QR code' })
  await expect(qr).toBeVisible()
  await expect(page.getByText('Browser Attendee')).toBeVisible()
  const code = await page.getByTestId('ticket-code').innerText()
  expect(code).toMatch(/^[A-Z0-9]{26}$/)
  const pixels = await qr.evaluate((canvas) => ({
    width: canvas.width,
    height: canvas.height,
    rgba: Array.from(canvas.getContext('2d').getImageData(0, 0, canvas.width, canvas.height).data),
  }))
  expect(jsQR(Uint8ClampedArray.from(pixels.rgba), pixels.width, pixels.height)?.data).toBe(code)
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(
    await page.evaluate(() => window.innerWidth),
  )
  const qrBounds = await qr.boundingBox()
  expect(qrBounds.y + qrBounds.height).toBeLessThanOrEqual(page.viewportSize().height)
  if (process.env.CAPTURE_LEVEL_ONE === 'true') {
    await page.screenshot({ path: '../.impeccable/review/ticket-' + test.info().project.name + '.png', fullPage: true })
  }

  await page.reload()
  await expect(page.getByRole('heading', { name: 'Find my ticket' })).toBeVisible()
  await page.getByLabel('Ticket code').fill(code)
  await page.getByLabel('Email address').fill('mismatch@example.test')
  await page.getByRole('button', { name: 'Find ticket' }).click()
  await expect(page.getByText('Ticket not found.', { exact: true })).toBeVisible()
  await page.getByLabel('Email address').fill(email)
  await page.getByRole('button', { name: 'Find ticket' }).click()
  await expect(page.getByTestId('ticket-code')).toHaveText(code)

  await page.getByRole('link', { name: 'Find another ticket' }).click()
  await page.getByLabel('Ticket code').fill(code)
  await page.getByRole('radio', { name: 'Mobile' }).check()
  await page.getByLabel('Mobile number').fill('09171234567')
  await page.getByRole('button', { name: 'Find ticket' }).click()
  await expect(page.getByTestId('ticket-code')).toHaveText(code)

  await openMeetup(page)
  await page.getByRole('link', { name: 'Register' }).click()
  await page.getByLabel('Full name').fill('Browser Attendee')
  await page.getByLabel('Email address').fill(email)
  await page.getByLabel('Mobile number').fill('09171234567')
  await page.getByRole('button', { name: 'Confirm registration' }).click()
  await expect(page.getByText('This email already has a registration for this event.')).toBeVisible()
})

test('seeded full event shows disabled registration', async ({ page }) => {
  await page.goto('/')
  await page.keyboard.press('Tab')
  const skipLink = page.getByRole('link', { name: 'Skip to content' })
  await expect(skipLink).toBeFocused()
  await expect(skipLink).toBeInViewport()
  await page.getByRole('link', { name: 'Cebu Community Workshop', exact: true }).click()
  await expect(page.getByText('Full', { exact: true })).toBeVisible()
  await expect(page.getByRole('button', { name: 'Register' })).toBeDisabled()
})

test('directory shows loading and lets attendees recover after an error', async ({ page }) => {
  let release
  let retry = false
  const waitForAssertion = new Promise((resolve) => { release = resolve })
  await page.route('**/api/events', async (route) => {
    if (retry) {
      await route.fulfill({ json: [] })
      return
    }
    await waitForAssertion
    await route.fulfill({ status: 503, json: { message: 'Could not load events.' } })
  })
  await page.goto('/')
  await expect(page.getByRole('status')).toHaveText('Loading events…')
  release()
  await expect(page.getByRole('alert')).toContainText('Could not load events.')
  retry = true
  await page.getByRole('button', { name: 'Try again' }).click()
  await expect(page.getByRole('status')).toHaveText('No upcoming events are available.')
})

test('staff checks in a ticket once and searches the attendee list', async ({ page, request }) => {
  const api = process.env.TEST_FRONTEND_URL || 'http://localhost:5173'
  const events = await (await request.get(api + '/api/events')).json()
  const event = events.find((item) => item.title === 'Cebu Dev Meetup 2026')
  const response = await request.post(api + '/api/events/' + event.id + '/registrations', {
    data: { fullName: 'Door Test Attendee', email: randomUUID() + '@example.test', mobile: '09171234567' },
  })
  expect(response.status()).toBe(201)
  const { code } = await response.json()

  await page.goto('/staff/check-in')
  await expect(page).toHaveURL(/\/staff\/login/)
  await page.getByLabel('Username').fill(process.env.DEMO_STAFF_USERNAME || 'demo-staff')
  await page.getByLabel('Password').fill('incorrect')
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page.getByText('Username or password is incorrect.')).toBeVisible()
  await page.getByLabel('Password').fill(process.env.DEMO_STAFF_PASSWORD || 'local-test-password')
  await page.getByRole('button', { name: 'Sign in' }).click()
  await page.getByLabel('Event', { exact: true }).selectOption(String(event.id))

  const enter = async (value) => {
    await page.getByLabel('Ticket code').fill(value)
    await page.getByRole('button', { name: 'Check in ticket' }).click()
  }
  await enter(code)
  await expect(page.getByText('Checked in', { exact: true })).toBeVisible()
  await enter(code)
  await expect(page.getByText('Already checked in', { exact: true })).toBeVisible()
  await enter('CDM-000001')
  await expect(page.getByText('Invalid ticket', { exact: true })).toBeVisible()
  await page.getByRole('link', { name: 'View attendees' }).click()
  await page.getByLabel('Search attendees').fill(code)
  await page.getByRole('button', { name: 'Search' }).click()
  await expect(page.getByText('Door Test Attendee')).toBeVisible()
  await expect(page.getByRole('row').filter({ hasText: code })).toContainText('Checked in')

  await page.getByRole('button', { name: 'Sign out' }).click()
  await expect(page).toHaveURL(/\/staff\/login/)
})
