import { useId } from 'react'

const iconPaths = {
  ticket: 'M3 7a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v2a3 3 0 0 0 0 6v2a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-2a3 3 0 0 0 0-6V7Zm12-2v3m0 3v2m0 3v3',
  pin: 'M20 10c0 5-8 11-8 11s-8-6-8-11a8 8 0 1 1 16 0Zm-5 0a3 3 0 1 0-6 0 3 3 0 0 0 6 0Z',
  clock: 'M12 7v5l3 2m7-2a10 10 0 1 1-20 0 10 10 0 0 1 20 0Z',
}

export function Icon({ name }) {
  return (
    <svg aria-hidden="true" width="20" height="20" viewBox="0 0 24 24" fill="none"
      stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round">
      <path d={iconPaths[name]} />
    </svg>
  )
}

export function Field({ label, error, hint, multiline = false, ...props }) {
  const id = useId()
  const description = [hint && id + '-hint', error && id + '-error'].filter(Boolean).join(' ')
  const Input = multiline ? 'textarea' : 'input'
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      {hint && <span className="field-hint" id={id + '-hint'}>{hint}</span>}
      <Input id={id} aria-invalid={Boolean(error)} aria-describedby={description || undefined} {...props} />
      {error && <span className="field-error" id={id + '-error'}>{error}</span>}
    </div>
  )
}

export function Notice({ tone = 'neutral', children }) {
  return <div className={'notice notice-' + tone} role={tone === 'error' ? 'alert' : 'status'}>{children}</div>
}

export function ResourceState({ resource, label }) {
  if (resource.loading) return <Notice>Loading {label}…</Notice>
  if (!resource.error) return null
  return (
    <Notice tone="error">
      <p>{resource.error.message}</p>
      <button className="button button-secondary" type="button" onClick={resource.retry}>Try again</button>
    </Notice>
  )
}
