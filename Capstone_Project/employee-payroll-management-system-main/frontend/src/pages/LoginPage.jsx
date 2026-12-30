import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { Alert, Button } from '../components/UI';

const featureItems = [
  { name: 'Employees', description: 'People and profiles', icon: 'employees' },
  { name: 'Departments', description: 'Teams and structure', icon: 'departments' },
  { name: 'Attendance', description: 'Time and presence', icon: 'attendance' },
  { name: 'Salary', description: 'Compensation', icon: 'salary' },
  { name: 'Payroll', description: 'Pay cycles and calculations', icon: 'payroll' },
  { name: 'Payslips', description: 'Clear employee statements', icon: 'payslips' }
];

const roleItems = [
  { name: 'ADMIN', description: 'Manage the entire system.' },
  { name: 'HR', description: 'Manage employees and HR operations.' },
  {
    name: 'EMPLOYEE',
    description: 'Access personal details, attendance, leave, and payslips.'
  }
];

const iconShapes = {
  employees: (
    <>
      <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" />
      <circle cx="9" cy="7" r="4" />
      <path d="M22 21v-2a4 4 0 0 0-3-3.87" />
      <path d="M16 3.13a4 4 0 0 1 0 7.75" />
    </>
  ),
  departments: (
    <>
      <path d="M3 21h18" />
      <path d="M5 21V6l7-3 7 3v15" />
      <path d="M9 9h.01M15 9h.01M9 13h.01M15 13h.01" />
      <path d="M10 21v-4h4v4" />
    </>
  ),
  attendance: (
    <>
      <circle cx="12" cy="12" r="9" />
      <path d="M12 7v5l3 2" />
    </>
  ),
  salary: (
    <>
      <rect x="3" y="5" width="18" height="14" rx="2" />
      <path d="M3 10h18" />
      <path d="M12 11v6m2-4.5c0-.83-.9-1.5-2-1.5s-2 .67-2 1.5.9 1.5 2 1.5 2 .67 2 1.5-.9 1.5-2 1.5-2-.67-2-1.5" />
    </>
  ),
  payroll: (
    <>
      <rect x="5" y="2" width="14" height="20" rx="2" />
      <path d="M8 6h8v4H8z" />
      <path d="M8 14h.01M12 14h.01M16 14h.01M8 18h.01M12 18h.01M16 18h.01" />
    </>
  ),
  payslips: (
    <>
      <path d="M7 3h7l5 5v13H7z" />
      <path d="M14 3v5h5M10 13h6m-6 3h6" />
      <path d="m9 19 1.5 1.5L13 18" />
    </>
  ),
  arrowRight: (
    <>
      <path d="M5 12h14" />
      <path d="m12 5 7 7-7 7" />
    </>
  )
};

function Icon({ name, className = 'h-5 w-5' }) {
  return (
    <svg
      aria-hidden="true"
      focusable="false"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.7"
      strokeLinecap="round"
      strokeLinejoin="round"
      className={className}
    >
      {iconShapes[name]}
    </svg>
  );
}

export default function LoginPage() {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const { login } = useAuth();
  const navigate = useNavigate();

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      await login(username, password);
      navigate('/dashboard');
    } catch (err) {
      setError(err.response?.data?.message || 'Invalid username or password');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <main className="grid min-h-screen bg-slate-50 text-slate-900 lg:grid-cols-[minmax(0,0.92fr)_minmax(0,1.08fr)]">
      <section className="flex min-h-[38rem] items-center justify-center px-5 py-12 sm:px-8 lg:min-h-screen lg:px-12 xl:px-20">
        <div className="w-full max-w-md">
          <div className="mb-10 flex items-center gap-3">
            <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-brand-600 text-white shadow-lg shadow-brand-900/20">
              <Icon name="payroll" className="h-6 w-6" />
            </div>
            <div>
              <p className="text-lg font-bold tracking-tight text-navy-950">Employee Management &amp; Payroll System</p>
              <p className="text-xs font-medium text-slate-500">Manage employees, attendance, leave and payroll</p>
            </div>
          </div>

          <div className="mb-8">
            <p className="mb-2 text-sm font-semibold text-brand-700">Welcome back</p>
            <h1 id="login-title" className="text-3xl font-bold tracking-tight text-navy-950 sm:text-4xl">
              Sign in to your account
            </h1>
            <p className="mt-3 text-sm leading-6 text-slate-500">
              Enter your organization credentials to continue to your workspace.
            </p>
          </div>

          <Alert type="error">{error}</Alert>

          <form onSubmit={handleSubmit} aria-labelledby="login-title" className="space-y-5">
            <div>
              <label htmlFor="login-username" className="mb-2 block text-sm font-semibold text-slate-700">
                Username
              </label>
              <input
                id="login-username"
                name="username"
                type="text"
                autoComplete="username"
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                required
                placeholder="Enter your username"
                className="w-full rounded-xl border border-slate-300 bg-white px-4 py-3 text-sm text-slate-900 shadow-sm placeholder:text-slate-400 focus:border-brand-500 focus:outline-none focus:ring-4 focus:ring-brand-100"
              />
            </div>
            <div>
              <label htmlFor="login-password" className="mb-2 block text-sm font-semibold text-slate-700">
                Password
              </label>
              <input
                id="login-password"
                name="password"
                type="password"
                autoComplete="current-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                required
                placeholder="Enter your password"
                className="w-full rounded-xl border border-slate-300 bg-white px-4 py-3 text-sm text-slate-900 shadow-sm placeholder:text-slate-400 focus:border-brand-500 focus:outline-none focus:ring-4 focus:ring-brand-100"
              />
            </div>
            <Button
              type="submit"
              disabled={submitting}
              className="w-full gap-2 py-3.5 text-base shadow-lg shadow-brand-900/20 transition duration-200 hover:-translate-y-0.5 hover:shadow-xl"
            >
              {submitting ? 'Signing in...' : 'Sign In'}
              {!submitting && <Icon name="arrowRight" className="h-4 w-4" />}
            </Button>
          </form>

          <a
            href="/DEMO-LOGIN.md"
            target="_blank"
            rel="noreferrer"
            className="mt-4 block text-center text-xs font-medium text-brand-700 transition-colors hover:text-brand-900 hover:underline"
          >
            Demo Login Instructions
          </a>

          <p className="mt-6 text-center text-xs leading-5 text-slate-500">
            Your access is determined by your assigned organization role.
          </p>
        </div>
      </section>

      <aside className="relative isolate flex min-h-[42rem] items-center overflow-hidden bg-gradient-to-br from-navy-950 via-navy-900 to-brand-800 px-5 py-12 text-white sm:px-8 lg:min-h-screen lg:px-12 xl:px-16">
        <div aria-hidden="true" className="pointer-events-none absolute inset-0 overflow-hidden">
          <div className="absolute -right-24 -top-24 h-80 w-80 rounded-full bg-blue-400/20 blur-3xl" />
          <div className="absolute -bottom-28 -left-24 h-96 w-96 rounded-full bg-indigo-400/20 blur-3xl" />
          <div className="absolute inset-0 bg-[radial-gradient(circle_at_20%_20%,rgba(255,255,255,0.08),transparent_35%)]" />
        </div>

        <div className="relative mx-auto w-full max-w-2xl">
          <div className="mb-8">
            <p className="mb-3 text-xs font-bold uppercase tracking-[0.2em] text-blue-200">
              People · Operations · Payroll
            </p>
            <h2 className="max-w-xl text-3xl font-bold leading-tight tracking-tight sm:text-4xl xl:text-5xl">
              One platform to manage your people and payroll operations.
            </h2>
            <p className="mt-4 max-w-xl text-sm leading-6 text-blue-100/80 sm:text-base">
              Simplify employee management, attendance, leave and payroll with one secure platform.
            </p>
          </div>

          <div aria-label="Payroll system features" className="mb-8 grid grid-cols-2 gap-3 sm:grid-cols-3">
            {featureItems.map((feature) => (
              <div
                key={feature.name}
                className="rounded-2xl border border-white/10 bg-white/[0.07] p-4 backdrop-blur-sm transition duration-200 hover:-translate-y-1 hover:bg-white/[0.12]"
              >
                <div className="mb-3 flex h-10 w-10 items-center justify-center rounded-xl bg-white/10 text-blue-200 ring-1 ring-white/10">
                  <Icon name={feature.icon} className="h-5 w-5" />
                </div>
                <h3 className="text-sm font-semibold text-white">{feature.name}</h3>
                <p className="mt-1 text-xs leading-5 text-blue-100/70">{feature.description}</p>
              </div>
            ))}
          </div>

          <div className="grid gap-3 sm:grid-cols-3">
            {roleItems.map((role) => (
              <div
                key={role.name}
                className="rounded-2xl border border-white/15 bg-white/[0.08] p-4 backdrop-blur-sm transition duration-200 hover:-translate-y-0.5 hover:bg-white/[0.13]"
              >
                <p className="text-xs font-bold tracking-[0.14em] text-blue-200">{role.name}</p>
                <p className="mt-2 text-sm leading-5 text-white/90">{role.description}</p>
              </div>
            ))}
          </div>
        </div>
      </aside>
    </main>
  );
}
