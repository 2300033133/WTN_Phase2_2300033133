import { Component, useEffect, useRef, useState } from 'react'
import { students } from './data.js'

export function RegistrationForm() {
  const [f, setF] = useState({ name: '', roll: '', email: '', department: '' })
  const gender = useRef()            // uncontrolled
  const first = useRef()
  const [msg, setMsg] = useState('')
  useEffect(() => first.current.focus(), [])
  function submit(e) {
    e.preventDefault()
    if (Object.values(f).some(v => !v.trim())) return setMsg('All fields are required.')
    if (!/^\S+@\S+\.\S+$/.test(f.email)) return setMsg('Enter a valid email.')
    if (!/^\d{5,12}$/.test(f.roll)) return setMsg('Roll number must be 5 to 12 digits.')
    setMsg(`Submitted: ${Object.values(f).join(', ')}, ${gender.current.value}`)
  }
  return (
    <form onSubmit={submit} noValidate>
      {Object.keys(f).map((k, i) => <input key={k} ref={i === 0 ? first : null} placeholder={k} aria-label={k}
        value={f[k]} onChange={e => setF({ ...f, [k]: e.target.value })} />)}
      <select ref={gender} aria-label="gender"><option>Female</option><option>Male</option><option>Other</option></select>
      <button>Register</button>
      <p>{msg}</p>
    </form>
  )
}

const withLogger = Wrapped => props => {
  useEffect(() => { console.log('Mounted', Wrapped.name); return () => console.log('Unmounted', Wrapped.name) }, [])
  return <Wrapped {...props} />
}
function StudentNames() { return <ul>{students.map(s => <li key={s.id}>{s.name}</li>)}</ul> }
function CourseList() { return <ul>{['Java', 'React', 'Angular'].map(c => <li key={c}>{c}</li>)}</ul> }
const LoggedStudents = withLogger(StudentNames)
const LoggedCourses = withLogger(CourseList)

function Toggle({ render }) {
  const [on, setOn] = useState(false)
  return <><button onClick={() => setOn(!on)}>Toggle</button>{render(on)}</>
}
class Lifecycle extends Component {
  state = { n: 0 }
  componentDidMount() { console.log('mounted') }
  componentDidUpdate() { console.log('updated') }
  componentWillUnmount() { console.log('unmounting') }
  render() { return <button onClick={() => this.setState({ n: this.state.n + 1 })}>Class clicks: {this.state.n}</button> }
}

export function Extras({ courses }) {
  if (courses) return <LoggedCourses />
  return (
    <section>
      <LoggedStudents />
      <Toggle render={on => <p>Render prop says: {on ? 'on' : 'off'}</p>} />
      <Lifecycle />
    </section>
  )
}
