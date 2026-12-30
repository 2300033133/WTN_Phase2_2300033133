import React, { useEffect, useRef, useState } from 'react';
import AppLayout from '../layouts/AppLayout';
import { Alert, Button, Card, Table } from '../components/UI';
import { employeeService } from '../services/employeeService';
import { salaryStructureService } from '../services/salaryStructureService';

const now = new Date();
const today = new Date(now.getTime() - now.getTimezoneOffset() * 60000).toISOString().slice(0, 10);

function getErrorMessage(error, fallback) {
  return error.response?.data?.message || error.message || fallback;
}

function formatAmount(value) {
  return value == null ? '—' : Number(value).toFixed(2);
}

export default function SalaryStructuresPage() {
  const [employees, setEmployees] = useState([]);
  const [employeeId, setEmployeeId] = useState('');
  const [history, setHistory] = useState([]);
  const [employeesLoading, setEmployeesLoading] = useState(true);
  const [historyLoading, setHistoryLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [employeesError, setEmployeesError] = useState('');
  const [historyError, setHistoryError] = useState('');
  const [formError, setFormError] = useState('');
  const [form, setForm] = useState({
    basicSalary: '',
    hra: '',
    allowances: '',
    effectiveFrom: today
  });
  const [success, setSuccess] = useState('');

  const historyRequestIdRef = useRef(0);
  const isMountedRef = useRef(false);

  const loadEmployees = async () => {
    setEmployeesLoading(true);
    setEmployeesError('');
    try {
      const { data } = await employeeService.getAll(0, 100);
      if (!Array.isArray(data.data?.content)) {
        throw new Error('Invalid employee list response');
      }
      setEmployees(data.data.content);
    } catch (error) {
      setEmployeesError(getErrorMessage(error, 'Failed to load employees'));
    } finally {
      setEmployeesLoading(false);
    }
  };

  useEffect(() => {
    isMountedRef.current = true;
    loadEmployees();
    return () => {
      isMountedRef.current = false;
      historyRequestIdRef.current += 1;
    };
  }, []);

  const loadHistory = async (id) => {
    const requestId = ++historyRequestIdRef.current;
    if (!isMountedRef.current) return;
    if (!id) {
      if (requestId !== historyRequestIdRef.current) return;
      setHistory([]);
      setHistoryError('');
      setHistoryLoading(false);
      return;
    }
    if (requestId !== historyRequestIdRef.current) return;
    setHistory([]);
    setHistoryLoading(true);
    setHistoryError('');
    try {
      const { data } = await salaryStructureService.getHistory(id);
      if (!Array.isArray(data.data)) throw new Error('Invalid salary history response');
      if (!isMountedRef.current || requestId !== historyRequestIdRef.current) return;
      setHistory(data.data);
    } catch (error) {
      if (!isMountedRef.current || requestId !== historyRequestIdRef.current) return;
      setHistoryError(getErrorMessage(error, 'Failed to load salary history'));
    } finally {
      if (isMountedRef.current && requestId === historyRequestIdRef.current) {
        setHistoryLoading(false);
      }
    }
  };

  const handleEmployeeChange = (event) => {
    const id = event.target.value;
    setEmployeeId(id);
    setSuccess('');
    setFormError('');
    loadHistory(id);
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setFormError('');
    setSuccess('');
    const amounts = [form.basicSalary, form.hra, form.allowances].map(Number);
    if (!employeeId) {
      setFormError('Select an employee.');
      return;
    }
    if (amounts.some((amount) => !Number.isFinite(amount) || amount < 0)) {
      setFormError('Salary amounts must be valid non-negative numbers.');
      return;
    }
    if (!form.effectiveFrom) {
      setFormError('Select an effective date.');
      return;
    }

    setSaving(true);
    try {
      await salaryStructureService.save({
        employeeId: Number(employeeId),
        ...form,
        basicSalary: Number(form.basicSalary),
        hra: Number(form.hra || 0),
        allowances: Number(form.allowances || 0)
      });
      setSuccess('Salary structure saved successfully.');
      await loadHistory(employeeId);
    } catch (error) {
      setFormError(getErrorMessage(error, 'Failed to save salary structure'));
    } finally {
      setSaving(false);
    }
  };

  const selectedEmployee = employees.find((employee) => String(employee.id) === employeeId);
  const latestStructure = history[0];
  const columns = [
    { key: 'effectiveFrom', header: 'Effective from' },
    { key: 'basicSalary', header: 'Basic salary', render: (row) => formatAmount(row.basicSalary) },
    { key: 'hra', header: 'HRA', render: (row) => formatAmount(row.hra) },
    { key: 'allowances', header: 'Allowances', render: (row) => formatAmount(row.allowances) }
  ];

  return (
    <AppLayout>
      <div className="space-y-6">
        <header>
          <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">Compensation</p>
          <h1 className="mt-2 text-2xl font-semibold tracking-tight text-slate-900 sm:text-3xl">
            Salary structures
          </h1>
          <p className="mt-2 max-w-2xl text-sm text-slate-500">
            Manage effective-dated salary components and review an employee’s structure history.
          </p>
        </header>

        {employeesError && <Alert>{employeesError}</Alert>}
        {historyError && <Alert>{historyError}</Alert>}
        {success && <Alert type="success">{success}</Alert>}

        <Card title="Manage salary structure">
          {formError && <Alert>{formError}</Alert>}
          <form onSubmit={handleSubmit} className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
            <div>
              <label htmlFor="salary-employee" className="mb-1.5 block text-sm font-medium text-slate-700">
                Employee
              </label>
              <select
                id="salary-employee"
                value={employeeId}
                onChange={handleEmployeeChange}
                required
                disabled={employeesLoading || saving}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100 disabled:bg-slate-100"
              >
                <option value="">{employeesLoading ? 'Loading employees…' : 'Select employee'}</option>
                {employees.map((employee) => (
                  <option key={employee.id} value={employee.id}>
                    {employee.employeeCode} - {employee.firstName} {employee.lastName}
                  </option>
                ))}
              </select>
            </div>
            <Field label="Basic salary" name="basicSalary" value={form.basicSalary} onChange={(event) => setForm((current) => ({ ...current, basicSalary: event.target.value }))} required disabled={saving} />
            <Field label="HRA" name="hra" value={form.hra} onChange={(event) => setForm((current) => ({ ...current, hra: event.target.value }))} required disabled={saving} />
            <Field label="Allowances" name="allowances" value={form.allowances} onChange={(event) => setForm((current) => ({ ...current, allowances: event.target.value }))} required disabled={saving} />
            <Field label="Effective from" name="effectiveFrom" type="date" value={form.effectiveFrom} onChange={(event) => setForm((current) => ({ ...current, effectiveFrom: event.target.value }))} required disabled={saving} />
            <div className="flex items-end">
              <Button type="submit" disabled={!employeeId || employeesLoading || saving}>
                {saving ? 'Saving…' : 'Save salary structure'}
              </Button>
            </div>
          </form>
        </Card>

        {employeeId && !historyLoading && !historyError && (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <Card title="Structures in history">
              <p className="text-2xl font-semibold text-slate-900">{history.length}</p>
            </Card>
            <Card title="Latest effective date">
              <p className="text-2xl font-semibold text-slate-900">{latestStructure?.effectiveFrom || '—'}</p>
            </Card>
            <Card title="Latest basic salary">
              <p className="text-2xl font-semibold text-slate-900">
                {latestStructure ? formatAmount(latestStructure.basicSalary) : '—'}
              </p>
            </Card>
          </div>
        )}

        <Card
          title={selectedEmployee ? `Salary history · ${selectedEmployee.firstName} ${selectedEmployee.lastName}` : 'Salary history'}
          actions={(
            <Button
              type="button"
              variant="secondary"
              disabled={!employeeId || historyLoading}
              onClick={() => loadHistory(employeeId)}
            >
              {historyLoading ? 'Loading…' : 'Refresh'}
            </Button>
          )}
        >
          {historyLoading ? (
            <p role="status" className="rounded-xl border border-slate-200 bg-slate-50 px-4 py-10 text-center text-sm text-slate-500">
              Loading salary history…
            </p>
          ) : employeeId ? (
            <Table
              columns={columns}
              rows={history}
              emptyMessage="No salary structures are available for this employee."
            />
          ) : (
            <p className="rounded-xl border border-slate-200 bg-slate-50 px-4 py-10 text-center text-sm text-slate-500">
              Select an employee to view salary history.
            </p>
          )}
        </Card>
      </div>
    </AppLayout>
  );
}

function Field({ label, ...props }) {
  const id = props.id ?? props.name;
  return (
    <div>
      <label htmlFor={id} className="mb-1.5 block text-sm font-medium text-slate-700">{label}</label>
      <input
        id={id}
        {...props}
        type={props.type || 'number'}
        min={props.type === 'date' ? undefined : '0'}
        step={props.type === 'date' ? undefined : '0.01'}
        className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100 disabled:bg-slate-100"
      />
    </div>
  );
}
