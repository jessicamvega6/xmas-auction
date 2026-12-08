import { useEffect, useState } from 'react'
import { createItem, deleteItem, listItems, updateItem } from './api'

const emptyForm = { name: '', description: '' }

export default function App() {
  const [items, setItems] = useState([])
  const [form, setForm] = useState(emptyForm)
  const [editingId, setEditingId] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  async function refresh() {
    try {
      setItems(await listItems())
      setError(null)
    } catch (e) {
      setError(e.message)
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    refresh()
  }, [])

  async function handleSubmit(e) {
    e.preventDefault()
    try {
      if (editingId) {
        await updateItem(editingId, form)
      } else {
        await createItem(form)
      }
      setForm(emptyForm)
      setEditingId(null)
      await refresh()
    } catch (e) {
      setError(e.message)
    }
  }

  function startEdit(item) {
    setEditingId(item.id)
    setForm({ name: item.name, description: item.description ?? '' })
  }

  function cancelEdit() {
    setEditingId(null)
    setForm(emptyForm)
  }

  async function handleDelete(id) {
    try {
      await deleteItem(id)
      if (editingId === id) cancelEdit()
      await refresh()
    } catch (e) {
      setError(e.message)
    }
  }

  return (
    <main className="container">
      <h1>Items</h1>

      <form className="item-form" onSubmit={handleSubmit}>
        <input
          placeholder="Name"
          value={form.name}
          onChange={(e) => setForm({ ...form, name: e.target.value })}
          required
        />
        <input
          placeholder="Description"
          value={form.description}
          onChange={(e) => setForm({ ...form, description: e.target.value })}
        />
        <button type="submit">{editingId ? 'Save' : 'Add'}</button>
        {editingId && (
          <button type="button" onClick={cancelEdit}>
            Cancel
          </button>
        )}
      </form>

      {error && <p className="error">{error}</p>}

      {loading ? (
        <p>Loading…</p>
      ) : items.length === 0 ? (
        <p>No items yet.</p>
      ) : (
        <ul className="item-list">
          {items.map((item) => (
            <li key={item.id} className={item.id === editingId ? 'editing' : ''}>
              <div>
                <strong>{item.name}</strong>
                {item.description && <p>{item.description}</p>}
              </div>
              <div className="actions">
                <button onClick={() => startEdit(item)}>Edit</button>
                <button onClick={() => handleDelete(item.id)}>Delete</button>
              </div>
            </li>
          ))}
        </ul>
      )}
    </main>
  )
}
