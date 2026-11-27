const baseUrl = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '')

export async function api(path, { data, token, signal } = {}) {
  const headers = { Accept: 'application/json' }
  if (data !== undefined) headers['Content-Type'] = 'application/json'
  if (token) headers.Authorization = 'Bearer ' + token

  let response
  try {
    response = await fetch(baseUrl + path, {
      method: data === undefined ? 'GET' : 'POST',
      headers,
      body: data === undefined ? undefined : JSON.stringify(data),
      signal,
      cache: 'no-store',
    })
  } catch (error) {
    if (error.name === 'AbortError') throw error
    throw new Error('Could not connect. Check your connection and try again.')
  }

  const content = await response.json().catch(() => null)
  if (!response.ok || content === null) {
    const error = new Error(content?.message || 'The service is unavailable. Try again in a moment.')
    error.status = response.status
    error.code = content?.code
    error.fields = content?.fieldErrors || {}
    throw error
  }
  return content
}
