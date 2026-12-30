export function StudentCard({ id, name, department, marks, onSelect }) {
  return (
    <div className="card">
      <h3>{name}</h3>
      <p>ID: {id}<br />Department: {department}<br />Marks: {marks}</p>
      {onSelect && <button onClick={() => onSelect(id)}>View details</button>}
    </div>
  )
}

export function StudentList({ students, onSelect }) {
  if (students.length === 0) return <p>No students match your search.</p>
  return (
    <div className="grid">
      {students.map(s => <StudentCard key={s.id} {...s} onSelect={onSelect} />)}
    </div>
  )
}

export function StudentDetails({ student }) {
  if (!student) return <p>Select a student to see details.</p>
  return <p><b>{student.name}</b> ({student.id}), {student.department}, {student.marks} marks</p>
}
