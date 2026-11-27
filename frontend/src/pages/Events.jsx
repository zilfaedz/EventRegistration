import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { useTicket } from '../app/TicketSession'
import { Field, Icon, Notice, ResourceState } from '../components/Controls'
import { api } from '../lib/api'
import { dayNumber, eventDate, monthLabel, timeRange } from '../lib/manila'
import { useResource } from '../lib/useResource'
import { validateRegistration } from '../lib/registrationValidation'

function DateBlock({ date }) {
  return (
    <time className="date-block" dateTime={date} aria-label={eventDate(date)}>
      <span>{monthLabel(date)}</span><strong>{dayNumber(date)}</strong>
    </time>
  )
}

function EventFacts({ event, showDate = false }) {
  return (
    <div className="event-facts">
      {showDate && <p>{eventDate(event.startsAt)}</p>}
      <p><Icon name="clock" /> <span>{timeRange(event.startsAt, event.endsAt)}</span></p>
      <p><Icon name="pin" /> <span>{event.venue}</span></p>
    </div>
  )
}

function Availability({ event }) {
  const full = event.bookingStatus === 'FULL'
  const ended = event.bookingStatus === 'ENDED'
  const queued = event.bookingStatus === 'WAITLIST_ONLY'
  return (
    <div className={'availability ' + (full || ended || queued ? 'availability-closed' : '')}>
      <p>{full ? <strong>Full</strong> : ended ? <strong>Ended</strong> :
        <><strong>{event.spotsLeft}</strong> of {event.capacity} spots left</>}</p>
      {queued && <p>Spots reserved for waitlist promotion.</p>}
      {!ended && (
        <div className="seat-track" aria-hidden="true">
          <span style={{ width: 100 * event.spotsLeft / event.capacity + '%' }} />
        </div>
      )}
    </div>
  )
}

export function Events() {
  const events = useResource('/events')
  return (
    <section aria-labelledby="events-title">
      <div className="page-heading">
        <h1 id="events-title">Upcoming events</h1>
        <p>Find a free event and reserve your spot.</p>
      </div>
      <ResourceState resource={events} label="events" />
      {events.data?.length === 0 && <Notice>No upcoming events are available.</Notice>}
      {events.data?.length > 0 && (
        <ul className="event-list">
          {events.data.map((event) => (
            <li className="event-row" key={event.id}>
              <DateBlock date={event.startsAt} />
              <div className="event-info">
                <h2><Link to={'/events/' + event.id}>{event.title}</Link></h2>
                <EventFacts event={event} />
              </div>
              <div className="event-actions">
                <Availability event={event} />
                <Link className="button button-secondary" to={'/events/' + event.id}
                  aria-label={'View details for ' + event.title}>View details</Link>
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}

export function EventDetails() {
  const { id } = useParams()
  const resource = useResource('/events/' + id)
  const event = resource.data
  return (
    <>
      <Link className="back-link" to="/">All events</Link>
      <ResourceState resource={resource} label="event" />
      {event && (
        <section aria-labelledby="event-title">
          <div className="page-heading">
            <h1 id="event-title">{event.title}</h1>
            <p>{event.description}</p>
          </div>
          <div className="detail-layout">
            <div className="panel">
              <h2>When and where</h2>
              <EventFacts event={event} showDate />
            </div>
            <div className="panel">
              <h2>Registration</h2>
              <Availability event={event} />
              {event.bookingStatus === 'OPEN'
                ? <Link className="button" to={'/events/' + id + '/register'}>Register</Link>
                : <button className="button" disabled type="button">Register</button>}
              {['FULL', 'WAITLIST_ONLY'].includes(event.bookingStatus) && (
                <Link className="button button-secondary waitlist-button"
                  to={'/events/' + id + '/register'}>Join waitlist</Link>
              )}
            </div>
          </div>
        </section>
      )}
    </>
  )
}

export function Register() {
  const { id } = useParams()
  const event = useResource('/events/' + id)
  const { setTicket } = useTicket()
  const navigate = useNavigate()
  const [values, setValues] = useState({ fullName: '', email: '', mobile: '' })
  const [fields, setFields] = useState({})
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const status = event.data?.bookingStatus
  const joinWaitlist = status === 'FULL' || status === 'WAITLIST_ONLY'

  function update(event) {
    const { name, value } = event.target
    setValues((current) => ({ ...current, [name]: value }))
    setFields((current) => ({ ...current, [name]: undefined }))
    setError(null)
  }

  async function submit(submission) {
    submission.preventDefault()
    if (busy) return
    setError(null)
    const validation = validateRegistration(values)
    setFields(validation)
    if (Object.keys(validation).length) {
      submission.currentTarget.elements.namedItem(Object.keys(validation)[0])?.focus()
      return
    }
    setBusy(true)
    try {
      const ticket = await api('/events/' + id + '/registrations', { data: { ...values, joinWaitlist } })
      setTicket(ticket)
      navigate('/tickets/view', { replace: true })
    } catch (error) {
      setFields(error.fields || {})
      setError(error.message)
      if (['EVENT_FULL', 'WAITLIST_ACTIVE', 'EVENT_ENDED'].includes(error.code)) event.retry()
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="narrow">
      <Link className="back-link" to={'/events/' + id}>Event details</Link>
      <div className="page-heading">
        <h1>{joinWaitlist ? 'Join the waitlist' : 'Register for an event'}</h1>
        {event.data && <p>{event.data.title}</p>}
      </div>
      <ResourceState resource={event} label="event" />
      {status === 'ENDED' && <Notice tone="warning">This event has ended.</Notice>}
      {status && status !== 'ENDED' && (
        <form className="panel form" onSubmit={submit} noValidate>
          <Field label="Full name" name="fullName" autoComplete="name" maxLength={120} required
            value={values.fullName} onChange={update} error={fields.fullName} />
          <Field label="Email address" name="email" type="email" autoComplete="email" maxLength={254} required
            value={values.email} onChange={update} error={fields.email} />
          <Field label="Mobile number" name="mobile" type="tel" autoComplete="tel-national" inputMode="numeric"
            hint="Example: 09171234567" maxLength={30} required value={values.mobile}
            onChange={update} error={fields.mobile} />
          {error && <Notice tone="error">{error}</Notice>}
          <button className="button" disabled={busy} type="submit">
            {busy ? 'Submitting…' : joinWaitlist ? 'Join waitlist' : 'Confirm registration'}
          </button>
        </form>
      )}
    </div>
  )
}
