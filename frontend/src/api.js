const BASE = '/api/items'

async function request(url, options = {}) {
  const res = await fetch(url, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
  })
  if (!res.ok) {
    const body = await res.text()
    throw new Error(`${res.status} ${res.statusText}${body ? `: ${body}` : ''}`)
  }
  return res.status === 204 ? null : res.json()
}

export const listItems = () => request(BASE)

export const getItem = (id) => request(`${BASE}/${id}`)

export const createItem = (item) =>
  request(BASE, { method: 'POST', body: JSON.stringify(item) })

export const updateItem = (id, item) =>
  request(`${BASE}/${id}`, { method: 'PUT', body: JSON.stringify(item) })

export const deleteItem = (id) => request(`${BASE}/${id}`, { method: 'DELETE' })
