import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { useStaff } from '../app/StaffSession'
import { Field, Notice, ResourceState } from '../components/Controls'
import { eventDate, timeRange } from '../lib/manila'
import { eventLabels } from '../lib/statusLabels'
import { useResource } from '../lib/useResource'

const emptyDraft = { title: '', description: '', venue: '', date: '', startTime: '', endTime: '', capacity: '' }
const manilaDateTime = new Intl.DateTimeFormat('en-GB', {
  timeZone: 'Asia/Manila', year: 'numeric', month: '2-digit', day: '2-digit',
  hour: '2-digit', minute: '2-digit', hourCycle: 'h23',
})

function toManilaFields(value) {
  const parts = Object.fromEntries(manilaDateTime.formatToParts(new Date(value)).map(({ type, value }) => [type, value]))
  return { date: [parts.year, parts.month, parts.day].join('-'), time: parts.hour + ':' + parts.minute }
}

function eventFormValues(event) {
  if (!event) return emptyDraft
  const start = toManilaFields(event.startsAt)
  const end = toManilaFields(event.endsAt)
  return { title: event.title, description: event.description, venue: event.venue, date: start.date,
    startTime: start.time, endTime: end.time, capacity: String(event.capacity) }
}

function EventStatus({ status }) {
  return <span className={'event-status event-status-' + status.toLowerCase()}>{eventLabels[status]}</span>
}

function EventMeta({ event }) {
  return (
    <p className="staff-event-meta">
      {eventDate(event.startsAt)} · {timeRange(event.startsAt, event.endsAt)}<br />{event.venue}
    </p>
  )
}

export function StaffDashboard() {
  const { staffRequest } = useStaff()
  const resource = useResource('/staff/dashboard', staffRequest)
  return (
    <section aria-labelledby="dashboard-title">
      <div className="page-heading">
        <h1 id="dashboard-title">Staff dashboard</h1>
        <p>Registration and check-in totals for upcoming events.</p>
      </div>
      <ResourceState resource={resource} label="dashboard" />
      {resource.data?.length === 0 && <Notice>No upcoming events to report.</Notice>}
      {resource.data?.length > 0 && <ul className="event-list">
        {resource.data.map((event) => (
          <li className="panel staff-event" key={event.id}>
            <div className="staff-event-top">
              <div>
                <h2>{event.title}</h2>
                <EventMeta event={event} />
              </div>
              <EventStatus status={event.status} />
            </div>
            <dl className="staff-metrics">
              <div><dt>Capacity</dt><dd>{event.capacity}</dd></div>
              <div><dt>Confirmed</dt><dd>{event.confirmed}</dd></div>
              <div><dt>Waitlisted</dt><dd>{event.waitlisted}</dd></div>
              <div><dt>Cancelled</dt><dd>{event.cancelled}</dd></div>
              <div><dt>Checked in</dt><dd>{event.checkedIn}</dd></div>
              {event.noShows !== null && <div><dt>No-shows</dt><dd>{event.noShows}</dd></div>}
            </dl>
            <Link className="button button-secondary" to={'/staff/events/' + event.id + '/attendees'}
              aria-label={'View attendees for ' + event.title}>View attendees</Link>
          </li>
        ))}
      </ul>}
    </section>
  )
}

export function ManageEvents() {
  const { staffRequest } = useStaff()
  const resource = useResource('/staff/events/manage', staffRequest)
  const [confirmation, setConfirmation] = useState(null)
  const [message, setMessage] = useState(null)
  const [busy, setBusy] = useState(false)

  async function changeStatus(event, action) {
    if (busy) return
    setMessage(null)
    setBusy(true)
    try {
      await staffRequest('/staff/events/' + event.id + '/' + action, { method: 'POST' })
      setConfirmation(null)
      setMessage(['success', action === 'publish' ? 'Event published.' : 'Event closed.'])
      resource.retry()
    } catch (error) {
      setMessage(['error', error.message])
    } finally {
      setBusy(false)
    }
  }

  return (
    <section aria-labelledby="management-title">
      <div className="staff-page-top">
        <div className="page-heading"><h1 id="management-title">Manage events</h1></div>
        <Link className="button" to="/staff/events/new">Create event</Link>
      </div>
      {message && <Notice tone={message[0]}>{message[1]}</Notice>}
      <ResourceState resource={resource} label="events" />
      {resource.data?.length === 0 && <Notice>No events yet.</Notice>}
      {resource.data?.length > 0 && <ul className="event-list">
        {resource.data.map((event) => (
          <li className="panel staff-event" key={event.id}>
            <div className="staff-event-top">
              <div>
                <h2>{event.title}</h2>
                <EventMeta event={event} />
              </div>
              <EventStatus status={event.status} />
            </div>
            <p>{event.registered} of {event.capacity} seats registered</p>
            <div className="action-row">
              <Link className="button button-secondary" to={'/staff/events/' + event.id + '/edit'}
                aria-label={'Edit ' + event.title}>Edit event</Link>
              {event.status === 'DRAFT' && <button className="button" type="button" disabled={busy}
                onClick={() => changeStatus(event, 'publish')} aria-label={'Publish ' + event.title}>Publish event</button>}
              {event.status === 'PUBLISHED' && confirmation !== event.id && (
                <button className="button button-secondary" type="button" disabled={busy}
                  onClick={() => { setConfirmation(event.id); setMessage(null) }}
                  aria-label={'Close ' + event.title}>Close event</button>
              )}
              {event.status !== 'DRAFT' && <Link className="button button-secondary"
                to={'/staff/events/' + event.id + '/attendees'}
                aria-label={'View attendees for ' + event.title}>View attendees</Link>}
            </div>
            {confirmation === event.id && <Notice tone="warning">
              <p>Close {event.title} to stop registrations and waitlist promotions?</p>
              <div className="action-row">
                <button className="button button-danger" type="button" disabled={busy}
                  onClick={() => changeStatus(event, 'close')}>Confirm closure</button>
                <button className="button button-secondary" type="button" disabled={busy}
                  onClick={() => setConfirmation(null)}>Keep published</button>
              </div>
            </Notice>}
          </li>
        ))}
      </ul>}
    </section>
  )
}

export function EditEvent() {
  const { id } = useParams()
  const { staffRequest } = useStaff()
  const resource = useResource(id ? '/staff/events/' + id : null, staffRequest)
  return (
    <div className="narrow">
      <Link className="back-link" to="/staff/events">Manage events</Link>
      <div className="page-heading"><h1>{id ? 'Edit event' : 'Create an event'}</h1>
        <p>Enter the date and times in Philippine time.</p>
      </div>
      <ResourceState resource={resource} label="event" />
      {(!id || resource.data) && <EventForm key={id || 'new'} event={resource.data} onSave={staffRequest} />}
    </div>
  )
}

function EventForm({ event, onSave }) {
  const navigate = useNavigate()
  const [values, setValues] = useState(() => eventFormValues(event))
  const [error, setError] = useState('')
  const [fields, setFields] = useState({})
  const [busy, setBusy] = useState(false)

  function update(event) {
    const { name, value } = event.target
    setValues((current) => ({ ...current, [name]: value }))
    setFields((current) => ({ ...current, [name]: undefined }))
    setError('')
  }

  async function save(submission) {
    submission.preventDefault()
    if (busy) return
    setBusy(true)
    setError('')
    setFields({})
    try {
      await onSave(event ? '/staff/events/' + event.id : '/staff/events', {
        method: event ? 'PUT' : 'POST', data: { ...values, capacity: Number(values.capacity) },
      })
      navigate('/staff/events', { replace: true })
    } catch (error) {
      setError(error.message)
      setFields(error.fields || {})
    } finally {
      setBusy(false)
    }
  }

  return (
    <form className="panel form" onSubmit={save}>
      {event && <EventStatus status={event.status} />}
      <Field label="Title" name="title" value={values.title} error={fields.title} onChange={update} maxLength={160} required />
      <Field label="Description" name="description" multiline rows={4} value={values.description}
        error={fields.description} onChange={update} maxLength={2000} required />
      <Field label="Venue" name="venue" value={values.venue} error={fields.venue} onChange={update} maxLength={255} required />
      <Field label="Event date" name="date" type="date" value={values.date} error={fields.date} onChange={update} required />
      <div className="time-fields">
        <Field label="Start time" name="startTime" type="time" value={values.startTime}
          error={fields.startTime} onChange={update} required />
        <Field label="End time" name="endTime" type="time" value={values.endTime}
          error={fields.endTime} onChange={update} required />
      </div>
      <Field label="Capacity" name="capacity" type="number" value={values.capacity} error={fields.capacity}
        onChange={update} min={1} max={2147483647} step={1} required />
      {error && <Notice tone="error">{error}</Notice>}
      <button className="button" type="submit" disabled={busy}>
        {busy ? 'Saving…' : event ? 'Save changes' : 'Save draft'}
      </button>
    </form>
  )
}
