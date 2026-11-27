import { useRef, useState } from 'react'
import { Link, Navigate, useLocation, useParams } from 'react-router-dom'
import { useStaff } from '../app/StaffSession'
import { Field, Notice, ResourceState } from '../components/Controls'
import { eventDate, eventTime, shortDate } from '../lib/manila'
import { useResource } from '../lib/useResource'

export function StaffLogin() {
  const { signIn, staff } = useStaff()
  const { state } = useLocation()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  if (staff) return <Navigate to={state?.from || '/staff/check-in'} replace />

  async function submit(event) {
    event.preventDefault()
    if (busy) return
    setError(null)
    setBusy(true)
    try {
      await signIn({ username, password })
    } catch (error) {
      setError(error.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="narrow">
      <div className="page-heading"><h1>Staff sign-in</h1></div>
      <form className="panel form" onSubmit={submit}>
        <Field label="Username" required maxLength={80} autoComplete="username"
          value={username} onChange={(event) => setUsername(event.target.value)} />
        <Field label="Password" type="password" required maxLength={72} autoComplete="current-password"
          value={password} onChange={(event) => setPassword(event.target.value)} />
        {error && <Notice tone="error">{error}</Notice>}
        <button className="button" type="submit" disabled={busy}>{busy ? 'Signing in…' : 'Sign in'}</button>
      </form>
    </div>
  )
}

const outcomes = {
  CHECKED_IN: ['success', 'Checked in'],
  ALREADY_CHECKED_IN: ['warning', 'Already checked in'],
  INVALID_TICKET: ['error', 'Invalid ticket'],
  WRONG_DAY: ['error', 'Check-in is only available on the event day'],
}

export function CheckIn() {
  const { staffRequest } = useStaff()
  const events = useResource('/staff/events', staffRequest)
  const [selected, setSelected] = useState('')
  const [code, setCode] = useState('')
  const [result, setResult] = useState(null)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const input = useRef(null)

  async function submit(event) {
    event.preventDefault()
    if (!selected || !code.trim() || busy) return
    setResult(null)
    setError(null)
    setBusy(true)
    try {
      const result = await staffRequest('/staff/events/' + selected + '/check-ins', { data: { code } })
      setResult(result)
      setCode('')
    } catch (error) {
      setError(error.message)
    } finally {
      setBusy(false)
      input.current?.focus()
    }
  }

  const outcome = outcomes[result?.outcome]
  return (
    <div className="narrow">
      <div className="page-heading"><h1>Check in attendees</h1><p>Choose the event and enter the code on the ticket.</p></div>
      <ResourceState resource={events} label="events" />
      {events.data?.length === 0 && <Notice>No events are available for check-in.</Notice>}
      {events.data?.length > 0 && (
        <form className="panel form" onSubmit={submit}>
          <div className="field">
            <label htmlFor="door-event">Event</label>
            <select id="door-event" value={selected} required disabled={busy} onChange={(event) => {
              setSelected(event.target.value)
              setResult(null)
              setError(null)
              setCode('')
            }}>
              <option value="">Choose an event</option>
              {events.data.map((event) => <option key={event.id} value={event.id}>
                {event.title} · {shortDate(event.startsAt)}
              </option>)}
            </select>
          </div>
          <Field label="Ticket code" value={code} required maxLength={80} autoCapitalize="characters"
            spellCheck={false} autoComplete="off" ref={input} onChange={(event) => setCode(event.target.value)} />
          <button className="button" disabled={!selected || busy} type="submit">
            {busy ? 'Checking ticket…' : 'Check in ticket'}
          </button>
          {error && <Notice tone="error">{error}</Notice>}
          {outcome && <Notice tone={outcome[0]}>
            <strong>{outcome[1]}</strong>
            {result.attendeeName && <p>{result.attendeeName}</p>}
            {result.outcome === 'ALREADY_CHECKED_IN' && <p>First checked in at {eventTime(result.checkedInAt)}.</p>}
          </Notice>}
        </form>
      )}
      {selected && <Link className="back-link" to={'/staff/events/' + selected + '/attendees'}>View attendees</Link>}
    </div>
  )
}

export function Attendees() {
  const { id } = useParams()
  const { staffRequest } = useStaff()
  const [input, setInput] = useState('')
  const [query, setQuery] = useState('')
  const [page, setPage] = useState(0)
  const resource = useResource('/staff/events/' + id + '/attendees?' +
    new URLSearchParams({ q: query, page: String(page) }), staffRequest)
  const data = resource.data
  return (
    <>
      <Link className="back-link" to="/staff/check-in">Back to check-in</Link>
      <div className="page-heading"><h1>Attendees</h1>{data && <p>{data.event.title}</p>}</div>
      <form className="search-form" onSubmit={(event) => {
        event.preventDefault()
        setPage(0)
        setQuery(input.trim())
      }}>
        <Field label="Search attendees" hint="Search by name or ticket code." type="search" maxLength={120}
          value={input} onChange={(event) => setInput(event.target.value)} />
        <button className="button" type="submit">Search</button>
      </form>
      <ResourceState resource={resource} label="attendees" />
      {data && <>
        <dl className="event-totals">
          <div><dt>Registered</dt><dd>{data.registered} / {data.capacity}</dd></div>
          <div><dt>Checked in</dt><dd>{data.checkedIn} / {data.registered}</dd></div>
        </dl>
        {data.attendees.length === 0 && <Notice>{query ? 'No attendees match your search.' : 'No one has registered yet.'}</Notice>}
        {data.attendees.length > 0 && (
          <div className="table-scroll" tabIndex={0} role="region" aria-label="Attendee list">
            <table>
              <thead><tr>
                {['Name', 'Email', 'Mobile', 'Ticket code', 'Registered at', 'Status'].map((label) => <th scope="col" key={label}>{label}</th>)}
              </tr></thead>
              <tbody>{data.attendees.map((row) => (
                <tr key={row.ticketCode}>
                  <th scope="row">{row.fullName}</th><td>{row.email}</td><td>{row.mobile}</td>
                  <td><code>{row.ticketCode}</code></td>
                  <td>{eventDate(row.registeredAt)}<br />{eventTime(row.registeredAt)}</td>
                  <td>{row.status === 'CHECKED_IN' ? 'Checked in' : 'Confirmed'}</td>
                </tr>
              ))}</tbody>
            </table>
          </div>
        )}
        {data.totalPages > 1 && <nav className="pagination" aria-label="Attendee pages">
          <button className="button button-secondary" type="button" disabled={page === 0}
            onClick={() => setPage(page - 1)}>Previous</button>
          <span>Page {page + 1} of {data.totalPages}</span>
          <button className="button button-secondary" type="button" disabled={page + 1 >= data.totalPages}
            onClick={() => setPage(page + 1)}>Next</button>
        </nav>}
      </>}
    </>
  )
}
