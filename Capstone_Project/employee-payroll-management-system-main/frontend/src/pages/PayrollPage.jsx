import React, { useEffect, useRef, useState } from 'react';
import AppLayout from '../layouts/AppLayout';
import { Alert, Badge, Button, Card, Table } from '../components/UI';
import { payrollService } from '../services/payrollService';
import { employeeService } from '../services/employeeService';
import { useAuth } from '../context/AuthContext';

function getErrorMessage(error, fallback) {
  return error.response?.data?.message || error.message || fallback;
}

function formatAmount(value) {
  return value == null ? '—' : Number(value).toFixed(2);
}

export default function PayrollPage() {
  const { user } = useAuth();
  const role = user?.role;
  const isEmployee = role === 'EMPLOYEE';
  const canGenerate = role === 'ADMIN' || role === 'HR';

  const [history, setHistory] = useState([]);
  const [historyLoading, setHistoryLoading] = useState(true);
  const [historyError, setHistoryError] = useState('');
  const [employees, setEmployees] = useState([]);
  const [employeesLoading, setEmployeesLoading] = useState(false);
  const [employeesError, setEmployeesError] = useState('');
  const [month, setMonth] = useState(new Date().getMonth() + 1);
  const [year, setYear] = useState(new Date().getFullYear());
  const [allowPartialMonth, setAllowPartialMonth] = useState(false);
  const [employeeId, setEmployeeId] = useState('');
  const [generating, setGenerating] = useState(false);
  const [downloadingId, setDownloadingId] = useState(null);
  const [formError, setFormError] = useState('');
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const historyRequestIdRef = useRef(0);
  const employeeRequestIdRef = useRef(0);
  const isMountedRef = useRef(false);

  const loadHistory = async (selectedEmployeeId = employeeId) => {
    if (!isMountedRef.current) return;
    const requestId = ++historyRequestIdRef.current;

    if (canGenerate && !selectedEmployeeId) {
      if (requestId !== historyRequestIdRef.current) return;
      setHistory([]);
      setHistoryError('');
      setHistoryLoading(false);
      return;
    }

    setHistoryLoading(true);
    setHistoryError('');
    try {
      const { data } = isEmployee
        ? await payrollService.myHistory()
        : await payrollService.historyForEmployee(Number(selectedEmployeeId));
      if (!Array.isArray(data.data?.content)) {
        throw new Error('Invalid payroll history response');
      }
      if (!isMountedRef.current || requestId !== historyRequestIdRef.current) return;
      setHistory(data.data.content);
    } catch (loadError) {
      if (!isMountedRef.current || requestId !== historyRequestIdRef.current) return;
      setHistoryError(getErrorMessage(loadError, 'Failed to load payroll history'));
    } finally {
      if (isMountedRef.current && requestId === historyRequestIdRef.current) {
        setHistoryLoading(false);
      }
    }
  };

  const loadEmployees = async () => {
    if (!canGenerate || !isMountedRef.current) return;
    const requestId = ++employeeRequestIdRef.current;
    setEmployeesLoading(true);
    setEmployeesError('');
    try {
      const { data } = await employeeService.getAll(0, 100);
      if (!isMountedRef.current || requestId !== employeeRequestIdRef.current) return;
      if (!Array.isArray(data.data?.content)) {
        throw new Error('Invalid employee list response');
      }
      const employeeRows = data.data.content;
      setEmployees(employeeRows);
      historyRequestIdRef.current += 1;
      setEmployeeId('');
      historyRequestIdRef.current += 1;
      setHistory([]);
      setHistoryError('');
      setHistoryLoading(false);
    } catch (employeeLoadError) {
      if (!isMountedRef.current || requestId !== employeeRequestIdRef.current) return;
      setEmployeesError(getErrorMessage(employeeLoadError, 'Failed to load employees'));
      setHistoryLoading(false);
    } finally {
      if (isMountedRef.current && requestId === employeeRequestIdRef.current) {
        setEmployeesLoading(false);
      }
    }
  };

  useEffect(() => {
    isMountedRef.current = true;
    if (canGenerate) {
      loadEmployees();
    } else if (isEmployee) {
      loadHistory();
    } else {
      setHistory([]);
      setHistoryError('You do not have permission to view payroll history.');
      setHistoryLoading(false);
    }
    return () => {
      isMountedRef.current = false;
      historyRequestIdRef.current += 1;
      employeeRequestIdRef.current += 1;
    };
  }, []);

  const handleGenerate = async (e) => {
    e.preventDefault();
    setFormError('');
    setError('');
    setSuccess('');

    const numericMonth = Number(month);
    const numericYear = Number(year);
    if (!Number.isInteger(numericMonth) || numericMonth < 1 || numericMonth > 12) {
      setFormError('Enter a month from 1 to 12.');
      return;
    }
    if (!Number.isInteger(numericYear) || numericYear < 2000) {
      setFormError('Enter a year of 2000 or later.');
      return;
    }

    setGenerating(true);
    try {
      const payload = { month: numericMonth, year: numericYear };
      payload.allowPartialMonth = allowPartialMonth;
      if (employeeId) payload.employeeId = Number(employeeId);
      const { data } = await payrollService.generate(payload);
      if (!Array.isArray(data.data)) throw new Error('Invalid payroll generation response');
      setSuccess(`Payroll generated for ${data.data.length} employee(s)`);
      await loadHistory(employeeId);
    } catch (generateError) {
      setError(getErrorMessage(generateError, 'Failed to generate payroll'));
    } finally {
      setGenerating(false);
    }
  };

  const handleDownload = async (payrollId) => {
    setError('');
    setDownloadingId(payrollId);
    try {
      const response = await payrollService.downloadPayslip(payrollId);
      const url = window.URL.createObjectURL(new Blob([response.data], { type: 'application/pdf' }));
      const link = document.createElement('a');
      link.href = url;
      link.setAttribute('download', `payslip-${payrollId}.pdf`);
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.setTimeout(() => window.URL.revokeObjectURL(url), 1000);
    } catch (downloadError) {
      setError(getErrorMessage(downloadError, 'Failed to download payslip'));
    } finally {
      setDownloadingId(null);
    }
  };

  const firstListedPayroll = history[0];
  const columns = [
    { key: 'employeeName', header: 'Employee', render: (row) => row.employeeName || '—' },
    {
      key: 'period',
      header: 'Pay period',
      render: (row) => `${row.payMonth}/${row.payYear}`
    },
    { key: 'basicSalary', header: 'Basic', render: (row) => formatAmount(row.basicSalary) },
    { key: 'hra', header: 'HRA', render: (row) => formatAmount(row.hra) },
    { key: 'allowances', header: 'Allowances', render: (row) => formatAmount(row.allowances) },
    { key: 'grossSalary', header: 'Gross', render: (row) => formatAmount(row.grossSalary) },
    { key: 'taxDeduction', header: 'Tax', render: (row) => formatAmount(row.taxDeduction) },
    { key: 'otherDeductions', header: 'Other deductions', render: (row) => formatAmount(row.otherDeductions) },
    { key: 'netSalary', header: 'Net salary', render: (row) => formatAmount(row.netSalary) },
    {
      key: 'status',
      header: 'Status',
      render: (row) => <Badge variant="info">{row.status || 'Unknown'}</Badge>
    },
    {
      key: 'actions',
      header: 'Payslip',
      render: (row) => (
        <Button
          type="button"
          variant="secondary"
          className="px-3 py-1.5 text-xs"
          disabled={downloadingId === row.id}
          onClick={() => handleDownload(row.id)}
        >
          {downloadingId === row.id ? 'Preparing…' : 'Download PDF'}
        </Button>
      )
    }
  ];

  return (
    <AppLayout>
      <div className="space-y-6">
        <header>
          <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">Compensation</p>
          <h1 className="mt-2 text-2xl font-semibold tracking-tight text-slate-900 sm:text-3xl">Payroll</h1>
          <p className="mt-2 max-w-2xl text-sm text-slate-500">
            Review payroll records and download available payslips.
          </p>
        </header>

        {error && <Alert>{error}</Alert>}
        {success && <Alert type="success">{success}</Alert>}

        {!historyLoading && !historyError && (isEmployee || (canGenerate && employeeId)) && (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <Card title="Records loaded">
              <p className="text-2xl font-semibold text-slate-900">{history.length}</p>
            </Card>
            <Card title="First listed period">
              <p className="text-2xl font-semibold text-slate-900">
                {firstListedPayroll ? `${firstListedPayroll.payMonth}/${firstListedPayroll.payYear}` : '—'}
              </p>
            </Card>
            <Card title="First listed net salary">
              <p className="text-2xl font-semibold text-slate-900">
                {firstListedPayroll ? formatAmount(firstListedPayroll.netSalary) : '—'}
              </p>
            </Card>
          </div>
        )}

        {canGenerate && (
          <Card title="Generate payroll">
            {formError && <Alert>{formError}</Alert>}
            <form onSubmit={handleGenerate} className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
              <div>
                <label htmlFor="payroll-month" className="mb-1.5 block text-sm font-medium text-slate-700">Month</label>
                <input
                  id="payroll-month"
                  type="number"
                  min="1"
                  max="12"
                  required
                  value={month}
                  onChange={(event) => setMonth(event.target.value)}
                  disabled={generating}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100 disabled:bg-slate-100"
                />
              </div>
              <div>
                <label htmlFor="payroll-year" className="mb-1.5 block text-sm font-medium text-slate-700">Year</label>
                <input
                  id="payroll-year"
                  type="number"
                  min="2000"
                  required
                  value={year}
                  onChange={(event) => setYear(event.target.value)}
                  disabled={generating}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100 disabled:bg-slate-100"
                />
              </div>
              <label className="flex items-end gap-2 rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-700">
                <input
                  type="checkbox"
                  checked={allowPartialMonth}
                  onChange={(event) => setAllowPartialMonth(event.target.checked)}
                  disabled={generating}
                  className="h-4 w-4 rounded border-slate-300 text-brand-600 focus:ring-brand-500"
                />
                Generate partial month
              </label>
              <div>
                <label htmlFor="payroll-employee-id" className="mb-1.5 block text-sm font-medium text-slate-700">
                  Employee <span className="font-normal text-slate-400">(optional)</span>
                </label>
                <select
                  id="payroll-employee-id"
                  value={employeeId}
                  onChange={(event) => {
                    const selectedEmployeeId = event.target.value;
                    setEmployeeId(selectedEmployeeId);
                    loadHistory(selectedEmployeeId);
                  }}
                  disabled={generating || employeesLoading}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100 disabled:bg-slate-100"
                >
                  <option value="">All active employees</option>
                  {employees.map((employee) => (
                    <option key={employee.id} value={employee.id}>
                      {employee.firstName} {employee.lastName} - {employee.employeeCode}
                    </option>
                  ))}
                </select>
                {employeesError && <p className="mt-1 text-xs text-red-600">{employeesError}</p>}
              </div>
              <div className="flex items-end">
                <Button type="submit" disabled={generating}>
                  {generating ? 'Generating…' : 'Generate payroll'}
                </Button>
              </div>
            </form>
          </Card>
        )}

        <Card
          title="Payroll history"
          actions={(
            <Button type="button" variant="secondary" disabled={historyLoading} onClick={() => loadHistory(employeeId)}>
              {historyLoading ? 'Loading…' : 'Refresh'}
            </Button>
          )}
        >
          {historyError && <Alert>{historyError}</Alert>}
          {canGenerate && !employeeId ? (
            <p className="rounded-xl border border-slate-200 bg-slate-50 px-4 py-10 text-center text-sm text-slate-500">
              Select an individual employee to view employee-specific payroll history.
            </p>
          ) : historyLoading ? (
            <p role="status" className="rounded-xl border border-slate-200 bg-slate-50 px-4 py-10 text-center text-sm text-slate-500">
              Loading payroll history…
            </p>
          ) : !historyError ? (
            <Table
              columns={columns}
              rows={history}
              emptyMessage="No payroll records are available."
            />
          ) : null}
        </Card>
      </div>
    </AppLayout>
  );
}
