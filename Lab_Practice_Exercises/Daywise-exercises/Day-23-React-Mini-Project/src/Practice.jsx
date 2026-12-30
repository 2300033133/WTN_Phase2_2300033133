import { useState } from 'react'
import { students } from './data.js'
import { Header, Footer, Welcome } from './components/Layout.jsx'
import { StudentList, StudentDetails } from './components/Students.jsx'
import Counter from './components/Counter.jsx'
import MarksCalculator from './components/MarksCalculator.jsx'

export default function Practice() {
  const [query, setQuery] = useState('')
  const [selectedId, setSelectedId] = useState(null)
  const matches = students.filter(s =>
    s.name.toLowerCase().includes(query.trim().toLowerCase()))

  return (
    <>
      <Header />
      <Welcome name={students[0].name} department={students[0].department} />
      <section>
        <h2>Students</h2>
        <input value={query} onChange={e => setQuery(e.target.value)}
          aria-label="Search by name" placeholder="Search by name" />
        <StudentList students={matches} onSelect={setSelectedId} />
        <StudentDetails student={students.find(s => s.id === selectedId)} />
      </section>
      <Counter />
      <MarksCalculator />
      <Footer />
    </>
  )
}
