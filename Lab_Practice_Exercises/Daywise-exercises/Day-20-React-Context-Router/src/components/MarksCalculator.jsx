import { useState } from 'react'
const PASS = 40

export default function MarksCalculator() {
  const [marks, setMarks] = useState(['', '', ''])
  const valid = marks.every(m => m !== '' && m >= 0 && m <= 100)
  const total = marks.reduce((sum, m) => sum + Number(m), 0)
  const passed = marks.every(m => Number(m) >= PASS)

  return (
    <section>
      <h2>Marks calculator</h2>
      {marks.map((m, i) => (
        <input key={i} type="number" min="0" max="100" value={m}
          aria-label={`Subject ${i + 1}`} placeholder={`Subject ${i + 1}`}
          onChange={e => setMarks(marks.map((x, j) => j === i ? e.target.value : x))} />
      ))}
      <p>{valid
        ? `Total: ${total}, Average: ${(total / marks.length).toFixed(2)}, ${passed ? 'Pass' : 'Fail'}`
        : 'Enter all marks between 0 and 100.'}</p>
    </section>
  )
}
