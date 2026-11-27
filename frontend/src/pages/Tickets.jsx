import { useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import { QRCodeCanvas } from 'qrcode.react'
import { useTicket } from '../app/TicketSession'
import { Field, Notice } from '../components/Controls'
import { api } from '../lib/api'
import { eventDate, timeRange } from '../lib/manila'
import { registrationLabels } from '../lib/statusLabels'

export function FindTicket() {
  const [code, setCode] = useState('')
  const [contactType, setContactType] = useState('email')
  const [contact, setContact] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const { setTicket } = useTicket()
  const navigate = useNavigate()

  async function submit(event) {
    event.preventDefault()
    if (busy) return
    setError(null)
    setBusy(true)
    try {
      const ticket = await api('/tickets/lookup', { data: { code, [contactType]: contact } })
      setTicket(ticket)
      navigate('/tickets/view')
    } catch (error) {
      setError(error.message)
    } finally {
      setBusy(false)
    }
  }

  const usingEmail = contactType === 'email'
  return (
    <div className="narrow">
      <div className="page-heading">
        <h1>Find my ticket</h1>
        <p>Enter your ticket code and the email or mobile number you registered with.</p>
      </div>
      <form className="panel form" onSubmit={submit}>
        <Field label="Ticket code" required maxLength={80} value={code}
          onChange={(event) => setCode(event.target.value)} autoCapitalize="characters" spellCheck={false} />
        <fieldset>
          <legend>Look up by</legend>
          <div className="radio-options">
            {['email', 'mobile'].map((type) => (
              <label key={type}>
                <input name="contact-type" type="radio" value={type} checked={contactType === type}
                  onChange={() => { setContactType(type); setContact(''); setError(null) }} />
                {type === 'email' ? 'Email' : 'Mobile'}
              </label>
            ))}
          </div>
        </fieldset>
        <Field label={usingEmail ? 'Email address' : 'Mobile number'} required value={contact}
          onChange={(event) => setContact(event.target.value)} maxLength={usingEmail ? 254 : 20}
          type={usingEmail ? 'email' : 'tel'} autoComplete={usingEmail ? 'email' : 'tel-national'} />
        {error && <Notice tone="error">{error}</Notice>}
        <button className="button" type="submit" disabled={busy}>{busy ? 'Finding ticket…' : 'Find ticket'}</button>
      </form>
    </div>
  )
}

export function Ticket() {
  const { ticket, setTicket } = useTicket()
  const [copyMessage, setCopyMessage] = useState('')
  if (!ticket) return <Navigate to="/tickets/lookup" replace />
  const waitlisted = ticket.status === 'WAITLISTED'
  const cancelled = ticket.status === 'CANCELLED'
  const hasQr = ticket.status === 'CONFIRMED' || ticket.status === 'CHECKED_IN'

  async function copy() {
    try {
      await navigator.clipboard.writeText(ticket.code)
      setCopyMessage('Ticket code copied.')
    } catch {
      setCopyMessage('Select the ticket code to copy it.')
    }
  }

  return (
    <div className="ticket-page">
      <div className="page-heading">
        <h1>{waitlisted ? 'Your waitlist entry' : cancelled ? 'Registration cancelled' : 'Your ticket'}</h1>
        <p>{waitlisted ? 'Save this code to check your waitlist position or find your ticket after promotion.'
          : cancelled ? 'This code can no longer be used for check-in.'
          : 'Show your ticket code at the door. Save it to find this ticket again.'}</p>
      </div>
      <article className="ticket-panel" aria-label="Event ticket">
        <div className="ticket-details">
          <span className={'ticket-status ' + (hasQr ? '' : 'status-muted')}>{registrationLabels[ticket.status]}</span>
          <h2>{ticket.eventTitle}</h2>
          <dl className="ticket-facts">
            {waitlisted && <div><dt>Waitlist position</dt><dd>#{ticket.waitlistPosition}</dd></div>}
            <div><dt>Attendee</dt><dd>{ticket.fullName}</dd></div>
            <div><dt>Date and time</dt><dd>{eventDate(ticket.startsAt)}<br />{timeRange(ticket.startsAt, ticket.endsAt)}</dd></div>
            <div><dt>Venue</dt><dd>{ticket.venue}</dd></div>
          </dl>
        </div>
        <div className="ticket-code-panel">
          {hasQr && <QRCodeCanvas value={ticket.code} size={228} marginSize={4} level="M"
            role="img" aria-label="Ticket QR code" />}
          <div className="code-label">Ticket code</div>
          <code data-testid="ticket-code">{ticket.code}</code>
          <button className="button button-secondary" type="button" onClick={copy}>Copy code</button>
          <div role="status" className="copy-message">{copyMessage}</div>
        </div>
      </article>
      <Link className="back-link" to="/tickets/lookup">{waitlisted ? 'Check waitlist position' : 'Find another ticket'}</Link>
      {(ticket.status === 'CONFIRMED' || waitlisted) && (
        <TicketCancellation key={ticket.code} code={ticket.code} onCancel={setTicket} />
      )}
    </div>
  )
}

function TicketCancellation({ code, onCancel }) {
  const [show, setShow] = useState(false)
  const [email, setEmail] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function cancel(event) {
    event.preventDefault()
    if (busy) return
    setBusy(true)
    setError('')
    try {
      onCancel(await api('/tickets/cancel', { data: { code, email } }))
    } catch (error) {
      setError(error.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="sub-action">
      {!show ? <button className="button button-secondary" type="button" onClick={() => setShow(true)}>
        Cancel registration
      </button> : (
        <form className="panel form" onSubmit={cancel}>
          <Field label="Registration email" type="email" value={email} maxLength={254} required
            hint="Enter the email you registered with to confirm cancellation."
            onChange={(event) => setEmail(event.target.value)} />
          {error && <Notice tone="error">{error}</Notice>}
          <div className="action-row">
            <button className="button button-danger" type="submit" disabled={busy}>
              {busy ? 'Cancelling…' : 'Confirm cancellation'}
            </button>
            <button className="button button-secondary" type="button" disabled={busy}
              onClick={() => { setShow(false); setError(''); setEmail('') }}>Keep registration</button>
          </div>
        </form>
      )}
    </div>
  )
}
