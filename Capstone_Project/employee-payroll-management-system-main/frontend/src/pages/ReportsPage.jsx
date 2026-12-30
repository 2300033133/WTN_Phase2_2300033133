import React, { useEffect, useRef, useState } from 'react';
import AppLayout from '../layouts/AppLayout';
import { Alert, Badge, Button, Card, Table } from '../components/UI';
import { reportService } from '../services/reportService';

const REPORT_KEYS = ['departmentSalary', 'monthlyPayroll', 'attendance', 'topPaid'];

function getErrorMessage(error, fallback) {
  return error.response?.data?.message || error.message || fallback;
}

function formatAmount(value) {
  return value == null ? '—' : Number(value).toFixed(2);
}

function ReportTableCard({ title, columns, rows, loading, error, loaded, onLoad, emptyMessage }) {
  return (
    <Card
      title={title}
      actions={(
        <div className="flex items-center gap-3">
          {loaded && <Badge variant="success">Loaded</Badge>}
          <Button type="button" variant="secondary" disabled={loading} onClick={onLoad}>
            {loading ? 'Loading…' : 'Load report'}
          </Button>
        </div>
      )}
    >
      {error && <Alert>{error}</Alert>}
      {loading ? (
        <p role="status" className="rounded-xl border border-slate-200 bg-slate-50 px-4 py-10 text-center text-sm text-slate-500">
          Loading report…
        </p>
      ) : loaded ? (
        <Table columns={columns} rows={rows} emptyMessage={emptyMessage} />
      ) : !error ? (
        <p className="rounded-xl border border-dashed border-slate-200 bg-slate-50 px-4 py-8 text-center text-sm text-slate-500">
          Load this report to view its data.
        </p>
      ) : null}
    </Card>
  );
}

export default function ReportsPage() {
  const [departmentSalary, setDepartmentSalary] = useState([]);
  const [monthlyPayroll, setMonthlyPayroll] = useState(null);
  const [attendance, setAttendance] = useState([]);
  const [topPaid, setTopPaid] = useState([]);
  const [month, setMonth] = useState(new Date().getMonth() + 1);
  const [year, setYear] = useState(new Date().getFullYear());
  const [loading, setLoading] = useState({
    departmentSalary: false,
    monthlyPayroll: false,
    attendance: false,
    topPaid: false
  });
  const [errors, setErrors] = useState({
    departmentSalary: '',
    monthlyPayroll: '',
    attendance: '',
    topPaid: ''
  });
  const [loaded, setLoaded] = useState({
    departmentSalary: false,
    monthlyPayroll: false,
    attendance: false,
    topPaid: false
  });
  const [periodError, setPeriodError] = useState('');
  const requestIdsRef = useRef({
    departmentSalary: 0,
    monthlyPayroll: 0,
    attendance: 0,
    topPaid: 0
  });
  const isMountedRef = useRef(false);

  useEffect(() => {
    isMountedRef.current = true;
    return () => {
      isMountedRef.current = false;
      REPORT_KEYS.forEach((key) => {
        requestIdsRef.current[key] += 1;
      });
    };
  }, []);

  const runReport = async (key, request, validate, apply, fallback) => {
    if (!isMountedRef.current) return;
    const requestId = ++requestIdsRef.current[key];
    setLoading((current) => ({ ...current, [key]: true }));
    setErrors((current) => ({ ...current, [key]: '' }));
    setLoaded((current) => ({ ...current, [key]: false }));

    try {
      const { data } = await request();
      if (!isMountedRef.current || requestId !== requestIdsRef.current[key]) return;
      if (!validate(data.data)) throw new Error(`Invalid ${key} report response`);
      apply(data.data);
      setLoaded((current) => ({ ...current, [key]: true }));
    } catch (error) {
      if (!isMountedRef.current || requestId !== requestIdsRef.current[key]) return;
      setErrors((current) => ({
        ...current,
        [key]: getErrorMessage(error, fallback)
      }));
    } finally {
      if (isMountedRef.current && requestId === requestIdsRef.current[key]) {
        setLoading((current) => ({ ...current, [key]: false }));
      }
    }
  };

  const loadDepartmentSalary = () => runReport(
    'departmentSalary',
    () => reportService.departmentSalary(),
    Array.isArray,
    setDepartmentSalary,
    'Failed to load department salary report'
  );

  const validPeriod = () => {
    const numericMonth = Number(month);
    const numericYear = Number(year);
    if (!Number.isInteger(numericMonth) || numericMonth < 1 || numericMonth > 12
      || !Number.isInteger(numericYear) || numericYear < 1) {
      setPeriodError('Enter a valid month (1–12) and year.');
      return false;
    }
    setPeriodError('');
    return true;
  };

  const invalidatePeriodReports = (field, value) => {
    ['monthlyPayroll', 'attendance'].forEach((key) => {
      requestIdsRef.current[key] += 1;
    });
    setLoading((current) => ({ ...current, monthlyPayroll: false, attendance: false }));
    setLoaded((current) => ({ ...current, monthlyPayroll: false, attendance: false }));
    setErrors((current) => ({ ...current, monthlyPayroll: '', attendance: '' }));
    setMonthlyPayroll(null);
    setAttendance([]);
    setPeriodError('');
    if (field === 'month') setMonth(value);
    else setYear(value);
  };

  const loadMonthlyPayroll = () => {
    if (!validPeriod()) return;
    return runReport(
      'monthlyPayroll',
      () => reportService.monthlyPayroll(month, year),
      (value) => value !== null && typeof value === 'object',
      setMonthlyPayroll,
      'Failed to load monthly payroll report'
    );
  };

  const loadAttendance = () => {
    if (!validPeriod()) return;
    return runReport(
      'attendance',
      () => reportService.attendance(month, year),
      Array.isArray,
      setAttendance,
      'Failed to load attendance report'
    );
  };

  const loadTopPaid = () => runReport(
    'topPaid',
    () => reportService.topPaidEmployees(10),
    Array.isArray,
    setTopPaid,
    'Failed to load top paid employees report'
  );

  const deptColumns = [
    { key: 'departmentName', header: 'Department' },
    { key: 'employeeCount', header: 'Employees' },
    { key: 'totalBasicSalary', header: 'Total basic', render: (row) => formatAmount(row.totalBasicSalary) },
    { key: 'totalNetSalary', header: 'Total net', render: (row) => formatAmount(row.totalNetSalary) },
    { key: 'averageNetSalary', header: 'Average net', render: (row) => formatAmount(row.averageNetSalary) }
  ];

  const attendanceColumns = [
    { key: 'employeeName', header: 'Employee' },
    { key: 'presentDays', header: 'Present' },
    { key: 'absentDays', header: 'Absent' },
    { key: 'halfDays', header: 'Half days' },
    { key: 'onLeaveDays', header: 'On leave' }
  ];

  const topPaidColumns = [
    { key: 'employeeName', header: 'Employee' },
    { key: 'departmentName', header: 'Department' },
    { key: 'netSalary', header: 'Net salary', render: (row) => formatAmount(row.netSalary) }
  ];

  return (
    <AppLayout>
      <div className="space-y-6">
        <header>
          <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">Insights</p>
          <h1 className="mt-2 text-2xl font-semibold tracking-tight text-slate-900 sm:text-3xl">Reports</h1>
          <p className="mt-2 max-w-2xl text-sm text-slate-500">
            Review department compensation, payroll, attendance, and top-paid employee reports.
          </p>
        </header>

        {periodError && <Alert>{periodError}</Alert>}

        <Card title="Report period">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-[1fr_1fr_auto] sm:items-end">
            <div>
              <label htmlFor="report-month" className="mb-1.5 block text-sm font-medium text-slate-700">Month</label>
              <input
                id="report-month"
                type="number"
                min="1"
                max="12"
                value={month}
                onChange={(event) => invalidatePeriodReports('month', event.target.value)}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100"
              />
            </div>
            <div>
              <label htmlFor="report-year" className="mb-1.5 block text-sm font-medium text-slate-700">Year</label>
              <input
                id="report-year"
                type="number"
                min="1"
                value={year}
                onChange={(event) => invalidatePeriodReports('year', event.target.value)}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100"
              />
            </div>
            <p className="pb-2 text-sm text-slate-500">Used by monthly payroll and attendance reports.</p>
          </div>
        </Card>

        <ReportTableCard
          title="Department salary report"
          columns={deptColumns}
          rows={departmentSalary}
          loading={loading.departmentSalary}
          error={errors.departmentSalary}
          loaded={loaded.departmentSalary}
          onLoad={loadDepartmentSalary}
          emptyMessage="No department salary data is available."
        />

        <Card
          title="Monthly payroll report"
          actions={(
            <div className="flex items-center gap-3">
              {loaded.monthlyPayroll && <Badge variant="success">Loaded</Badge>}
              <Button type="button" variant="secondary" disabled={loading.monthlyPayroll} onClick={loadMonthlyPayroll}>
                {loading.monthlyPayroll ? 'Loading…' : 'Load report'}
              </Button>
            </div>
          )}
        >
          {errors.monthlyPayroll && <Alert>{errors.monthlyPayroll}</Alert>}
          {loading.monthlyPayroll ? (
            <p role="status" className="py-8 text-center text-sm text-slate-500">Loading monthly payroll report…</p>
          ) : loaded.monthlyPayroll && monthlyPayroll ? (
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
              {[
                ['Employees paid', monthlyPayroll.employeesPaid],
                ['Total gross salary', formatAmount(monthlyPayroll.totalGrossSalary)],
                ['Total deductions', formatAmount(monthlyPayroll.totalDeductions)],
                ['Total net salary', formatAmount(monthlyPayroll.totalNetSalary)]
              ].map(([label, value]) => (
                <div key={label} className="rounded-xl border border-slate-200 bg-slate-50 p-4">
                  <p className="text-xs font-medium text-slate-500">{label}</p>
                  <p className="mt-2 text-xl font-semibold text-slate-900">{value}</p>
                </div>
              ))}
            </div>
          ) : !errors.monthlyPayroll ? (
            <p className="rounded-xl border border-dashed border-slate-200 bg-slate-50 px-4 py-8 text-center text-sm text-slate-500">
              Load the report for {month}/{year}.
            </p>
          ) : null}
        </Card>

        <ReportTableCard
          title="Attendance report"
          columns={attendanceColumns}
          rows={attendance}
          loading={loading.attendance}
          error={errors.attendance}
          loaded={loaded.attendance}
          onLoad={loadAttendance}
          emptyMessage="No attendance data is available for this period."
        />

        <ReportTableCard
          title="Top paid employees"
          columns={topPaidColumns}
          rows={topPaid}
          loading={loading.topPaid}
          error={errors.topPaid}
          loaded={loaded.topPaid}
          onLoad={loadTopPaid}
          emptyMessage="No top-paid employee data is available."
        />
      </div>
    </AppLayout>
  );
}
