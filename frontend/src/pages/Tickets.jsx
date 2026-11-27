import { useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import { QRCodeCanvas } from 'qrcode.react'
import { useTicket } from '../app/TicketSession'
import { Field, Notice } from '../components/Controls'
import { api } from '../lib/api'
import { eventDate, timeRange } from '../lib/manila'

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
  const { ticket } = useTicket()
  const [copyMessage, setCopyMessage] = useState('')
  if (!ticket) return <Navigate to="/tickets/lookup" replace />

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
        <h1>Your ticket</h1>
        <p>Show your ticket code at the door. Save it to find this ticket again.</p>
      </div>
      <article className="ticket-panel" aria-label="Event ticket">
        <div className="ticket-details">
          <span className="ticket-status">{ticket.status === 'CHECKED_IN' ? 'Checked in' : 'Confirmed'}</span>
          <h2>{ticket.eventTitle}</h2>
          <dl className="ticket-facts">
            <div><dt>Attendee</dt><dd>{ticket.fullName}</dd></div>
            <div><dt>Date and time</dt><dd>{eventDate(ticket.startsAt)}<br />{timeRange(ticket.startsAt, ticket.endsAt)}</dd></div>
            <div><dt>Venue</dt><dd>{ticket.venue}</dd></div>
          </dl>
        </div>
        <div className="ticket-code-panel">
          <QRCodeCanvas value={ticket.code} size={228} marginSize={4} level="M"
            role="img" aria-label="Ticket QR code" />
          <div className="code-label">Ticket code</div>
          <code data-testid="ticket-code">{ticket.code}</code>
          <button className="button button-secondary" type="button" onClick={copy}>Copy code</button>
          <div role="status" className="copy-message">{copyMessage}</div>
        </div>
      </article>
      <Link className="back-link" to="/tickets/lookup">Find another ticket</Link>
    </div>
  )
}
