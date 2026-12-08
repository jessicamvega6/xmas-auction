import { vi } from 'vitest'

// Stubs fetch with a list of [method, path, status, body] routes and returns the mock.
export function mockApi(routes) {
  const fetch = vi.fn(async (url, options = {}) => {
    const method = options.method ?? 'GET'
    const route = routes.find(([m, p]) => m === method && url === p)
    if (!route) throw new Error(`Unexpected ${method} ${url}`)
    const [, , status, body] = route
    return { ok: status < 400, status, json: async () => (typeof body === 'function' ? body(options) : body) }
  })
  vi.stubGlobal('fetch', fetch)
  return fetch
}
