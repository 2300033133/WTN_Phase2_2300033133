import { useEffect, useState } from 'react';
import AppLayout from '../layouts/AppLayout';
import { Alert, Badge, Card, Table } from '../components/UI';
import { useAuth } from '../context/AuthContext';
import { reportService } from '../services/reportService';
import { departmentService } from '../services/departmentService';

const salaryColumns = [
  {
    key: 'departmentName',
    header: 'Department',
    render: (row) => row.departmentName ?? '—'
  },
  {
    key: 'employeeCount',
    header: 'Employees',
    render: (row) => row.employeeCount ?? '—'
  },
  {
    key: 'totalNetSalary',
    header: 'Total net salary',
    render: (row) => formatAmount(row.totalNetSalary)
  },
  {
    key: 'averageNetSalary',
    header: 'Average net salary',
    render: (row) => formatAmount(row.averageNetSalary)
  }
];

function getNumericValue(value) {
  if (value === null || value === undefined || value === '') return null;
  const numericValue = Number(value);
  return Number.isFinite(numericValue) ? numericValue : null;
}

function formatAmount(value) {
  const numericValue = getNumericValue(value);
  if (numericValue === null) return value === null || value === undefined || value === '' ? '—' : String(value);

  return new Intl.NumberFormat(undefined, { maximumFractionDigits: 2 }).format(numericValue);
}

export default function DashboardPage() {
  const { user } = useAuth();
  const canViewSalary = user?.role === 'ADMIN' || user?.role === 'HR';
  const [departmentCount, setDepartmentCount] = useState(null);
  const [departmentLoading, setDepartmentLoading] = useState(true);
  const [departmentError, setDepartmentError] = useState('');
  const [salaryReport, setSalaryReport] = useState(null);
  const [salaryLoading, setSalaryLoading] = useState(canViewSalary);
  const [salaryError, setSalaryError] = useState('');

  useEffect(() => {
    let active = true;

    const load = async () => {
      setDepartmentLoading(true);
      setDepartmentError('');
      setDepartmentCount(null);

      try {
        const { data } = await departmentService.getAll();
        if (!Array.isArray(data.data)) throw new Error('Invalid department response');
        if (active) setDepartmentCount(data.data.length);
      } catch (err) {
        if (active) {
          setDepartmentError(err.response?.data?.message || 'Could not load departments');
        }
      } finally {
        if (active) setDepartmentLoading(false);
      }

      if (!active) return;

      if (user?.role === 'ADMIN' || user?.role === 'HR') {
        setSalaryLoading(true);
        setSalaryError('');
        setSalaryReport(null);
        try {
          const { data } = await reportService.departmentSalary();
          if (!Array.isArray(data.data)) throw new Error('Invalid department salary report response');
          if (active) setSalaryReport(data.data);
        } catch (err) {
          if (active) {
            setSalaryError(err.response?.data?.message || 'Could not load salary report');
          }
        } finally {
          if (active) setSalaryLoading(false);
        }
      } else if (active) {
        setSalaryReport(null);
        setSalaryError('');
        setSalaryLoading(false);
      }
    };

    load();

    return () => {
      active = false;
    };
  }, [user]);

  const chartRows = (salaryReport ?? [])
    .map((row, index) => ({
      key: `${row.departmentName ?? 'department'}-${index}`,
      departmentName: row.departmentName,
      totalNetSalary: row.totalNetSalary,
      amount: getNumericValue(row.totalNetSalary)
    }))
    .filter((row) => row.amount !== null);
  const maxSalaryMagnitude = Math.max(0, ...chartRows.map((row) => Math.abs(row.amount)));

  return (
    <AppLayout>
      <div className="space-y-6 sm:space-y-8">
        <header className="overflow-hidden rounded-2xl bg-gradient-to-r from-navy-950 via-slate-900 to-brand-800 px-6 py-7 text-white shadow-sm sm:px-8 sm:py-9">
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-blue-200">Dashboard overview</p>
          <h1 className="mt-3 text-2xl font-semibold tracking-tight sm:text-3xl">
            {user?.username ? `Welcome, ${user.username}` : 'Welcome'}
          </h1>
          <p className="mt-2 max-w-2xl text-sm leading-6 text-slate-300 sm:text-base">
            Review your department directory and, where your role allows, department salary reporting.
          </p>
        </header>

        <section aria-label="Account and department summary" className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
          <Card title="Departments" className="h-full">
            {departmentLoading ? (
              <p role="status" className="text-sm text-slate-500">Loading department count…</p>
            ) : departmentError ? (
              <>
                <p className="text-2xl font-semibold text-slate-500">Unavailable</p>
                <Alert>{departmentError}</Alert>
              </>
            ) : (
              <>
                <p className="text-3xl font-semibold tracking-tight text-brand-700">{departmentCount ?? '—'}</p>
                <p className="mt-2 text-sm text-slate-500">
                  {departmentCount === 0 ? 'No departments are currently returned.' : 'Departments returned by the directory.'}
                </p>
              </>
            )}
          </Card>

          <Card title="Your role" className="h-full">
            <div className="flex min-h-12 items-center">
              <Badge variant="info" className="px-3 py-1.5 text-sm">{user?.role ?? '—'}</Badge>
            </div>
            <p className="mt-2 text-sm text-slate-500">Role assigned to your signed-in account.</p>
          </Card>

          <Card title="Signed in as" className="h-full sm:col-span-2 xl:col-span-1">
            <p className="break-all text-base font-semibold text-slate-800">{user?.email || 'Email not available'}</p>
            <p className="mt-2 text-sm text-slate-500">Account: {user?.username ?? '—'}</p>
          </Card>
        </section>

        {canViewSalary && (
          <Card title="Department salary overview">
            <p className="mb-5 text-sm text-slate-500">
              Reported employee counts and net salary totals and averages by department.
            </p>

            {salaryLoading ? (
              <p role="status" className="py-8 text-center text-sm text-slate-500">Loading department salary report…</p>
            ) : salaryError ? (
              <Alert>{salaryError}</Alert>
            ) : salaryReport?.length === 0 ? (
              <div className="rounded-xl border border-dashed border-slate-300 bg-slate-50 px-5 py-10 text-center">
                <p className="text-sm font-medium text-slate-700">No department salary data is available.</p>
                <p className="mt-1 text-sm text-slate-500">The report returned no department rows.</p>
              </div>
            ) : salaryReport && (
              <div className="grid min-w-0 gap-6 xl:grid-cols-[minmax(0,0.9fr)_minmax(0,1.1fr)]">
                <figure
                     aria-label="Net salary comparison by department"
                     className="min-w-0 rounded-xl border border-slate-200 bg-slate-50/70 p-4 sm:p-5">
                  <figcaption className="text-sm font-semibold text-slate-800">Net salary by department</figcaption>
                  <p className="mt-1 text-xs leading-5 text-slate-500">
                    Bar length is relative to the largest absolute numeric total; direction reflects the value&apos;s sign.
                  </p>

                  {chartRows.length === 0 ? (
                    <p className="mt-6 text-sm text-slate-500">No numeric net salary totals are available to chart.</p>
                  ) : (
                    <ul className="mt-6 space-y-5">
                      {chartRows.map((row) => {
                        const barWidth = maxSalaryMagnitude === 0
                          ? 0
                          : (Math.abs(row.amount) / maxSalaryMagnitude) * 50;

                        return (
                          <li key={row.key}>
                            <div className="mb-2 flex min-w-0 items-center justify-between gap-3 text-sm">
                              <span className="truncate font-medium text-slate-700">{row.departmentName ?? '—'}</span>
                              <span className="shrink-0 font-semibold tabular-nums text-slate-900">
                                {formatAmount(row.totalNetSalary)}
                              </span>
                            </div>
                            <div aria-hidden="true" className="relative h-2.5 overflow-hidden rounded-full bg-slate-200/80">
                              <span className="absolute inset-y-0 left-1/2 z-10 w-px bg-slate-400" />
                              {barWidth > 0 && (
                                <span
                                  className={`absolute inset-y-0 rounded-full ${row.amount < 0 ? 'right-1/2 bg-rose-500' : 'left-1/2 bg-brand-600'}`}
                                  style={{ width: `${barWidth}%` }}
                                />
                              )}
                            </div>
                          </li>
                        );
                      })}
                    </ul>
                  )}
                </figure>

                <div className="min-w-0">
                  <h3 className="mb-3 text-sm font-semibold text-slate-800">Report details</h3>
                  <Table columns={salaryColumns} rows={salaryReport} />
                </div>
              </div>
            )}
          </Card>
        )}
      </div>
    </AppLayout>
  );
}
