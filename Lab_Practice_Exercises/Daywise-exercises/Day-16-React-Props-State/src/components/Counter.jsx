import { useState } from 'react'
export default function Counter() {
  const [count, setCount] = useState(0)
  return (
    <section>
      <h2>Counter: {count}</h2>
      <button onClick={() => setCount(c => c - 1)}>Decrease</button>
      <button onClick={() => setCount(c => c + 1)}>Increase</button>
      <button onClick={() => setCount(0)}>Reset</button>
    </section>
  )
}
