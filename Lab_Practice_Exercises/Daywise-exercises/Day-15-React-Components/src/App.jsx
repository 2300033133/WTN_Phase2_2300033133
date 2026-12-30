import { Header, Footer, Welcome } from './components/Layout.jsx'
import { StudentList } from './components/Students.jsx'
import { students } from './data.js'
export default function App() {
  return <><Header /><Welcome name="Rahul" department="CSE" /><StudentList students={students} /><Footer /></>
}
