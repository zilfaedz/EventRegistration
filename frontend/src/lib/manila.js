const timezone = { timeZone: 'Asia/Manila' }
const date = new Intl.DateTimeFormat('en-PH', { ...timezone, dateStyle: 'full' })
const short = new Intl.DateTimeFormat('en-PH', { ...timezone, month: 'short', day: 'numeric' })
const month = new Intl.DateTimeFormat('en-PH', { ...timezone, month: 'short' })
const day = new Intl.DateTimeFormat('en-PH', { ...timezone, day: '2-digit' })
const time = new Intl.DateTimeFormat('en-PH', {
  ...timezone, hour: 'numeric', minute: '2-digit', hour12: true,
})

export const eventDate = (value) => date.format(new Date(value))
export const shortDate = (value) => short.format(new Date(value))
export const dayNumber = (value) => day.format(new Date(value))
export const monthLabel = (value) => month.format(new Date(value))
export const eventTime = (value) => time.format(new Date(value)).toUpperCase()
export const timeRange = (start, end) => eventTime(start) + ' – ' + eventTime(end)
