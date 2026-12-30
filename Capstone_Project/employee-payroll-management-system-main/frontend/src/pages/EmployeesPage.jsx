import React, { useEffect, useState } from 'react';
import AppLayout from '../layouts/AppLayout';
import { Alert, Badge, Button, Card, Table } from '../components/UI';
import { useAuth } from '../context/AuthContext';
import { employeeService } from '../services/employeeService';
import { departmentService } from '../services/departmentService';

const EMPTY_FORM = {
  employeeCode: '',
  firstName: '',
  lastName: '',
  email: '',
  phone: '',
  designation: '',
  departmentId: '',
  dateOfJoining: '',
  basicSalary: '',
  hra: '',
  allowances: '',
  address: ''
};

function getErrorMessage(error, fallback) {
  return error.response?.data?.message || fallback;
}

export default function EmployeesPage() {
  const { user } = useAuth();
  const canManageEmployees = user?.role === 'ADMIN' || user?.role === 'HR';
  const [employees, setEmployees] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [form, setForm] = useState(EMPTY_FORM);
  const [editingId, setEditingId] = useState(null);
  const [keyword, setKeyword] = useState('');
  const [departmentFilter, setDepartmentFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [listError, setListError] = useState('');
  const [departmentError, setDepartmentError] = useState('');
  const [formError, setFormError] = useState('');
  const [success, setSuccess] = useState('');
  const [showForm, setShowForm] = useState(false);
  const [listLoading, setListLoading] = useState(true);
  const [departmentsLoading, setDepartmentsLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [deletingId, setDeletingId] = useState(null);

  const loadEmployees = async (searchTerm = '') => {
    setListLoading(true);
    setListError('');

    try {
      const { data } = searchTerm.trim()
        ? await employeeService.search(searchTerm)
        : await employeeService.getAll(0, 50);
      const rows = data.data.content;
      if (!Array.isArray(rows)) throw new Error('Invalid employee list response');
      setEmployees(rows);
    } catch (error) {
      setListError(getErrorMessage(error, 'Failed to load employees'));
    } finally {
      setListLoading(false);
    }
  };

  const loadDepartments = async () => {
    setDepartmentsLoading(true);
    setDepartmentError('');

    try {
      const { data } = await departmentService.getAll();
      if (!Array.isArray(data.data)) throw new Error('Invalid department list response');
      setDepartments(data.data);
    } catch (error) {
      setDepartmentError(getErrorMessage(error, 'Failed to load departments'));
    } finally {
      setDepartmentsLoading(false);
    }
  };

  useEffect(() => {
    loadEmployees();
    loadDepartments();
  }, []);

  const resetForm = () => {
    setForm(EMPTY_FORM);
    setEditingId(null);
    setFormError('');
    setShowForm(false);
  };

  const handleChange = (event) => {
    setForm({ ...form, [event.target.name]: event.target.value });
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (!canManageEmployees) return;
    setFormError('');
    setListError('');
    setSuccess('');

    const payload = {
      ...form,
      departmentId: Number(form.departmentId),
      basicSalary: Number(form.basicSalary),
      hra: Number(form.hra || 0),
      allowances: Number(form.allowances || 0)
    };

    setSaving(true);
    try {
      if (editingId) {
        await employeeService.update(editingId, payload);
        setSuccess('Employee updated successfully');
      } else {
        await employeeService.create(payload);
        setSuccess('Employee added successfully');
      }
      resetForm();
      setKeyword('');
      setDepartmentFilter('');
      setStatusFilter('');
      await loadEmployees();
    } catch (error) {
      setFormError(getErrorMessage(error, 'Failed to save employee'));
    } finally {
      setSaving(false);
    }
  };

  const handleEdit = (employee) => {
    if (!canManageEmployees) return;

    setForm({
      employeeCode: employee.employeeCode,
      firstName: employee.firstName,
      lastName: employee.lastName,
      email: employee.email,
      phone: employee.phone || '',
      designation: employee.designation || '',
      departmentId: employee.departmentId || '',
      dateOfJoining: employee.dateOfJoining || '',
      basicSalary: employee.basicSalary || '',
      hra: employee.hra || '',
      allowances: employee.allowances || '',
      address: employee.address || ''
    });
    setEditingId(employee.id);
    setFormError('');
    setShowForm(true);
  };

  const handleDelete = async (id) => {
    if (!canManageEmployees) return;
    if (!window.confirm('Deactivate this employee?')) return;

    setListError('');
    setSuccess('');
    setDeletingId(id);
    try {
      await employeeService.remove(id);
      setSuccess('Employee deactivated successfully');
      await loadEmployees();
    } catch (error) {
      setListError(getErrorMessage(error, 'Failed to deactivate employee'));
    } finally {
      setDeletingId(null);
    }
  };

  const handleSearch = async (event) => {
    event.preventDefault();
    setSuccess('');
    await loadEmployees(keyword);
  };

  const handleClearFilters = async () => {
    setKeyword('');
    setDepartmentFilter('');
    setStatusFilter('');
    setSuccess('');
    await loadEmployees();
  };

  const statusOptions = [...new Set(employees.map((employee) => employee.status).filter(Boolean))].sort();
  const filteredEmployees = employees.filter((employee) => (
    (!departmentFilter || employee.departmentName === departmentFilter)
    && (!statusFilter || employee.status === statusFilter)
  ));
  const hasActiveFilters = Boolean(keyword.trim() || departmentFilter || statusFilter);
  const emptyMessage = listError && employees.length === 0
    ? 'Employee records could not be loaded.'
    : employees.length === 0
      ? keyword.trim() ? 'No employees match your search.' : 'No employee records are available.'
      : 'No employees match the selected filters.';

  const columns = [
    {
      key: 'employee',
      header: 'Employee',
      render: (row) => (
        <div className="min-w-40">
          <p className="font-semibold text-slate-900">
            {[row.firstName, row.lastName].filter(Boolean).join(' ') || '—'}
          </p>
          <p className="mt-1 text-xs font-medium text-slate-500">{row.employeeCode || '—'}</p>
        </div>
      )
    },
    { key: 'email', header: 'Email', render: (row) => row.email || '—' },
    { key: 'departmentName', header: 'Department', render: (row) => row.departmentName || '—' },
    { key: 'designation', header: 'Designation', render: (row) => row.designation || '—' },
    {
      key: 'status',
      header: 'Status',
      render: (row) => row.status
        ? <Badge variant="neutral">{row.status}</Badge>
        : '—'
    },
    ...(canManageEmployees ? [{
      key: 'actions',
      header: 'Actions',
      render: (row) => (
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="secondary"
            className="px-3 py-1.5 text-xs"
            onClick={() => handleEdit(row)}
          >
            Edit
          </Button>
          <Button
            type="button"
            variant="danger"
            className="px-3 py-1.5 text-xs"
            disabled={deletingId === row.id}
            onClick={() => handleDelete(row.id)}
          >
            {deletingId === row.id ? 'Deactivating…' : 'Deactivate'}
          </Button>
        </div>
      )
    }] : [])
  ];

  return (
    <AppLayout>
      <div className="space-y-6">
        <header className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
          <div>
            <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">People</p>
            <h1 className="mt-2 text-2xl font-semibold tracking-tight text-slate-900 sm:text-3xl">Employees</h1>
            <p className="mt-2 max-w-2xl text-sm text-slate-500">
              Manage employee records and keep directory details up to date.
            </p>
          </div>
          {canManageEmployees && (
            <Button
              type="button"
              onClick={() => {
                if (showForm) {
                  resetForm();
                } else {
                  setForm(EMPTY_FORM);
                  setEditingId(null);
                  setFormError('');
                  setShowForm(true);
                }
              }}
            >
              {showForm ? 'Cancel' : 'Add employee'}
            </Button>
          )}
        </header>

        {departmentError && <Alert>{departmentError}</Alert>}
        {listError && <Alert>{listError}</Alert>}
        {success && <Alert type="success">{success}</Alert>}

        {showForm && canManageEmployees && (
          <Card title={editingId ? 'Edit employee' : 'Add employee'}>
            {formError && <Alert>{formError}</Alert>}
            <form onSubmit={handleSubmit} className="grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-3">
              <Input label="Employee code" name="employeeCode" value={form.employeeCode} onChange={handleChange} required />
              <Input label="First name" name="firstName" value={form.firstName} onChange={handleChange} required />
              <Input label="Last name" name="lastName" value={form.lastName} onChange={handleChange} required />
              <Input label="Email" name="email" type="email" value={form.email} onChange={handleChange} required />
              <Input label="Phone" name="phone" type="tel" value={form.phone} onChange={handleChange} />
              <Input label="Designation" name="designation" value={form.designation} onChange={handleChange} />
              <div>
                <label htmlFor="departmentId" className="mb-1.5 block text-sm font-medium text-slate-700">Department</label>
                <select
                  id="departmentId"
                  name="departmentId"
                  value={form.departmentId}
                  onChange={handleChange}
                  required
                  disabled={departmentsLoading || departments.length === 0}
                  className="w-full border border-slate-300 rounded-lg px-3 py-2 text-sm disabled:cursor-not-allowed disabled:bg-slate-100"
                >
                  <option value="">{departmentsLoading ? 'Loading departments…' : 'Select department'}</option>
                  {departments.map((department) => (
                    <option key={department.id} value={department.id}>
                      {department.name}
                    </option>
                  ))}
                </select>
                {!departmentsLoading && departments.length === 0 && (
                  <p className="mt-1.5 text-xs text-slate-500">A department is required to save an employee.</p>
                )}
              </div>
              <Input label="Date of joining" name="dateOfJoining" type="date" value={form.dateOfJoining} onChange={handleChange} />
              <Input label="Basic salary" name="basicSalary" type="number" min="0" step="0.01" value={form.basicSalary} onChange={handleChange} required />
              <Input label="HRA" name="hra" type="number" min="0" step="0.01" value={form.hra} onChange={handleChange} />
              <Input label="Allowances" name="allowances" type="number" min="0" step="0.01" value={form.allowances} onChange={handleChange} />
              <Input label="Address" name="address" value={form.address} onChange={handleChange} className="md:col-span-2 xl:col-span-3" />
              <div className="flex flex-wrap gap-3 md:col-span-2 xl:col-span-3">
                <Button type="submit" disabled={saving || departmentsLoading || departments.length === 0}>
                  {saving ? 'Saving…' : editingId ? 'Update employee' : 'Save employee'}
                </Button>
                <Button type="button" variant="secondary" disabled={saving} onClick={resetForm}>
                  Cancel
                </Button>
              </div>
            </form>
          </Card>
        )}

        <Card title="Employee directory">
          <div className="mb-5 space-y-4">
            <form onSubmit={handleSearch} className="flex flex-col gap-3 sm:flex-row">
              <div className="min-w-0 flex-1">
                <label htmlFor="employee-search" className="sr-only">Search employees</label>
                <input
                  id="employee-search"
                  type="search"
                  value={keyword}
                  onChange={(event) => setKeyword(event.target.value)}
                  placeholder="Search by name, email or employee code"
                  className="w-full border border-slate-300 rounded-lg px-3 py-2 text-sm"
                />
              </div>
              <Button type="submit" disabled={listLoading}>
                {listLoading ? 'Searching…' : 'Search'}
              </Button>
            </form>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div>
                <label htmlFor="department-filter" className="mb-1.5 block text-xs font-semibold uppercase tracking-wide text-slate-500">
                  Department
                </label>
                <select
                  id="department-filter"
                  value={departmentFilter}
                  onChange={(event) => setDepartmentFilter(event.target.value)}
                  disabled={departmentsLoading || departments.length === 0}
                  className="w-full border border-slate-300 rounded-lg px-3 py-2 text-sm disabled:cursor-not-allowed disabled:bg-slate-100"
                >
                  <option value="">All departments</option>
                  {departments.map((department) => (
                    <option key={department.id} value={department.name}>
                      {department.name}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label htmlFor="status-filter" className="mb-1.5 block text-xs font-semibold uppercase tracking-wide text-slate-500">
                  Status
                </label>
                <select
                  id="status-filter"
                  value={statusFilter}
                  onChange={(event) => setStatusFilter(event.target.value)}
                  disabled={statusOptions.length === 0}
                  className="w-full border border-slate-300 rounded-lg px-3 py-2 text-sm disabled:cursor-not-allowed disabled:bg-slate-100"
                >
                  <option value="">All statuses</option>
                  {statusOptions.map((status) => (
                    <option key={status} value={status}>{status}</option>
                  ))}
                </select>
              </div>
            </div>
          </div>

          <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm text-slate-500">
              Showing {filteredEmployees.length} of {employees.length} loaded records
            </p>
            <Button
              type="button"
              variant="secondary"
              className="px-3 py-1.5 text-xs"
              disabled={!hasActiveFilters || listLoading}
              onClick={handleClearFilters}
            >
              Clear search and filters
            </Button>
          </div>

          {listLoading ? (
            <p role="status" className="rounded-xl border border-slate-200 bg-slate-50 px-4 py-10 text-center text-sm text-slate-500">
              Loading employees…
            </p>
          ) : (
            <Table columns={columns} rows={filteredEmployees} emptyMessage={emptyMessage} />
          )}
        </Card>
      </div>
    </AppLayout>
  );
}

function Input({ label, className = '', ...props }) {
  const id = props.id ?? props.name;

  return (
    <div className={className}>
      <label htmlFor={id} className="mb-1.5 block text-sm font-medium text-slate-700">{label}</label>
      <input
        id={id}
        {...props}
        className="w-full border border-slate-300 rounded-lg px-3 py-2 text-sm"
      />
    </div>
  );
}
