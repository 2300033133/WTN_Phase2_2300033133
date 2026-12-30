import { Component, useEffect, useRef, useState } from 'react'

class ClassDemo extends Component {
  componentDidMount() { console.log('class mounted') }
  componentDidUpdate() { console.log('class updated') }
  componentWillUnmount() { console.log('class unmounted') }
  render() { return <p>Class value: {this.props.value}</p> }
}
function HookDemo({ value }) {
  useEffect(() => { console.log('hook mounted'); return () => console.log('hook unmounted') }, [])
  useEffect(() => { console.log('hook value', value) }, [value])
  return <p>Hook value: {value}</p>
}
export default function App() {
  const [text, setText] = useState('')
  const [show, setShow] = useState(true)
  const input = useRef()
  const box = useRef()
  useEffect(() => input.current.focus(), [])
  return (
    <>
      <form onSubmit={e => { e.preventDefault(); alert(input.current.value) }}>
        <input ref={input} value={text} onChange={e => setText(e.target.value)} aria-label="name" />
        <button>Submit</button>
      </form>
      <div ref={box}>DOM box</div>
      <button onClick={() => { box.current.style.background = 'gold' }}>Colour box</button>
      <button onClick={() => setShow(!show)}>Mount / unmount</button>
      {show && <><ClassDemo value={text} /><HookDemo value={text} /></>}
    </>
  )
}
