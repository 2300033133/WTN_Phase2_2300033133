import { createContext, useContext, useState } from 'react'
import { BrowserRouter, Routes, Route, NavLink, Navigate, Outlet, useParams, useNavigate } from 'react-router-dom'
import Practice from './Practice.jsx'
import Dashboard from './Dashboard.jsx'
import { RegistrationForm, Extras } from './Extras.jsx'

const Auth = createContext(null)

function Protected() {
  return useContext(Auth).user ? <Outlet /> : <Navigate to="/login" replace />
}
function Login() {
  const { setUser } = useContext(Auth)
  const go = useNavigate()
  return <button onClick={() => { setUser('student'); go('/students') }}>Log in (demo)</button>
}
function Detail() {
  const { id } = useParams()
  return <Dashboard onlyId={id} />
}

export default function App() {
  const [user, setUser] = useState(null)
  return (
    <Auth.Provider value={{ user, setUser }}>
      <BrowserRouter>
        <nav>{['/', '/students', '/courses', '/register', '/extras', '/about'].map(p =>
          <NavLink key={p} to={p} style={{ marginRight: 12 }}>{p === '/' ? 'home' : p.slice(1)}</NavLink>)}
          {user && <button onClick={() => setUser(null)}>Log out</button>}
        </nav>
        <Routes>
          <Route path="/" element={<Practice />} />
          <Route path="/login" element={<Login />} />
          <Route path="/students" element={<Protected />}>
            <Route index element={<Dashboard />} />
            <Route path=":id" element={<Detail />} />
          </Route>
          <Route path="/courses" element={<Extras courses />} />
          <Route path="/register" element={<RegistrationForm />} />
          <Route path="/extras" element={<Extras />} />
          <Route path="/about" element={<p>Student Management practice app.</p>} />
        </Routes>
      </BrowserRouter>
    </Auth.Provider>
  )
}
