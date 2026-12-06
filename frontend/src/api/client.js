export class ApiError extends Error {
  constructor(message, status = 0, code = 'NETWORK_ERROR', fieldErrors = {}) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.fieldErrors = fieldErrors
  }
}

export async function responseError(response) {
  let body = {}
  try { body = await response.json() } catch { /* No server details from HTML error pages. */ }
  const message = response.status >= 500
    ? 'The server could not complete the request. Your entries have been kept.'
    : typeof body.message === 'string' ? body.message : `Request failed (${response.status})`
  return new ApiError(message, response.status, body.code || 'REQUEST_FAILED', body.fieldErrors || {})
}

export async function getErrorMessage(response) {
  return (await responseError(response)).message
}

export async function getCsrfToken({ signal } = {}) {
  const response = await fetch('/api/csrf', { credentials: 'include', signal })
  if (!response.ok) throw await responseError(response)
  return response.json()
}
