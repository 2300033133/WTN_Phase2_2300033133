import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'

const blank = { studentId: '', studentName: '', department: '', email: '', marks: '' }

async function api(path = '', options) {
  const res = await fetch('/api/students' + path, { headers: { 'Content-Type': 'application/json' }, ...options })
  if (!res.ok) throw new Error(`Request failed (${res.status})`)
  return options?.method === 'DELETE' ? null : res.json()
}

export default function Dashboard({ onlyId }) {
  const [list, setList] = useState([])
  const [form, setForm] = useState(blank)
  const [editing, setEditing] = useState(false)
  const [query, setQuery] = useState('')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  async function run(action) {
    setError(''); setLoading(true)
    try {
      if (action) await action()
      setList(onlyId ? [await api('/' + onlyId)] : await api())
    } catch (e) { setError(e.message) }
    setLoading(false)
  }
  useEffect(() => { run() }, [onlyId])

  function save(e) {
    e.preventDefault()
    if (!editing && list.some(s => s.studentId === Number(form.studentId))) return setError('That ID already exists.')
    run(async () => {
      await api(editing ? '/' + form.studentId : '', { method: editing ? 'PUT' : 'POST', body: JSON.stringify(form) })
      setForm(blank); setEditing(false)
    })
  }

  return (
    <section>
      {loading && <p>Loading…</p>}
      {error && <p role="alert">{error}</p>}
      {!onlyId && <form onSubmit={save}>
        {Object.keys(blank).map(k => <input key={k} required placeholder={k} aria-label={k}
          type={k === 'email' ? 'email' : ['marks', 'studentId'].includes(k) ? 'number' : 'text'}
          disabled={editing && k === 'studentId'} value={form[k]}
          onChange={e => setForm({ ...form, [k]: e.target.value })} />)}
        <button>{editing ? 'Update' : 'Register'}</button>
      </form>}
      <input placeholder="Search" aria-label="Search" value={query} onChange={e => setQuery(e.target.value)} />
      {list.filter(s => s.studentName.toLowerCase().includes(query.toLowerCase())).map(s =>
        <div className="card" key={s.studentId}>
          <Link to={'/students/' + s.studentId}>{s.studentName}</Link> {s.department}, {s.email}, {s.marks}
          {!onlyId && <>
            <button onClick={() => { setForm(s); setEditing(true) }}>Edit</button>
            <button onClick={() => run(() => api('/' + s.studentId, { method: 'DELETE' }))}>Delete</button>
          </>}
        </div>)}
    </section>
  )
}
