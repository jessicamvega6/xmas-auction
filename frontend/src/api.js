// VITE_API_URL is the Lambda Function URL in the Pages build. Locally it's empty and Vite proxies /api.
const BASE = (import.meta.env.VITE_API_URL ?? '').replace(/\/$/, '')

export async function api(path, { method = 'GET', body, adminToken, token } = {}) {
  const headers = {}
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  if (adminToken) headers['X-Admin-Token'] = adminToken
  if (token) headers.Authorization = `Bearer ${token}`
  const res = await fetch(`${BASE}${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  const data = await res.json().catch(() => ({}))
  if (!res.ok) {
    const error = new Error(data.message ?? 'Something went wrong. Try again.')
    error.status = res.status
    throw error
  }
  return data
}

const SESSION_KEY = 'auction.session'

export const session = {
  get: () => JSON.parse(localStorage.getItem(SESSION_KEY) ?? 'null'),
  save: (value) => localStorage.setItem(SESSION_KEY, JSON.stringify(value)),
  clear: () => localStorage.removeItem(SESSION_KEY),
}
