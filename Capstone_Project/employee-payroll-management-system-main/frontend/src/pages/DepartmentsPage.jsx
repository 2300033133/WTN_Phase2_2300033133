import React, { useEffect, useRef, useState } from 'react';
import AppLayout from '../layouts/AppLayout';
import { Alert, Badge, Button, Card, Table } from '../components/UI';
import { useAuth } from '../context/AuthContext';
import { departmentService } from '../services/departmentService';

const EMPLOYEE_PAGE_SIZE = 10;

function getErrorMessage(error, fallback) {
  return error.response?.data?.message || error.message || fallback;
}

export default function DepartmentsPage() {
  const { user } = useAuth();
  const canManage = user?.role === 'ADMIN' || user?.role === 'HR';
  const canDelete = user?.role === 'ADMIN';
  const [departments, setDepartments] = useState([]);
  const [search, setSearch] = useState('');
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [editingId, setEditingId] = useState(null);
  const [showForm, setShowForm] = useState(false);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [deletingId, setDeletingId] = useState(null);
  const [loadError, setLoadError] = useState('');
  const [actionError, setActionError] = useState('');
  const [formError, setFormError] = useState('');
  const [success, setSuccess] = useState('');
  const [selectedDepartment, setSelectedDepartment] = useState(null);
  const [departmentEmployees, setDepartmentEmployees] = useState(null);
  const [employeesLoading, setEmployeesLoading] = useState(false);
  const [employeesError, setEmployeesError] = useState('');
  const employeeRequestIdRef = useRef(0);

  const loadDepartments = async () => {
    setLoading(true);
    setLoadError('');

    try {
      const { data } = await departmentService.getAll();
      if (!Array.isArray(data.data)) throw new Error('Invalid department list response');
      setDepartments(data.data);
    } catch (error) {
      setLoadError(getErrorMessage(error, 'Failed to load departments'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadDepartments();
    return () => {
      employeeRequestIdRef.current += 1;
    };
  }, []);

  const resetForm = () => {
    setName('');
    setDescription('');
    setEditingId(null);
    setFormError('');
    setShowForm(false);
  };

  const clearDepartmentEmployeePanel = () => {
    employeeRequestIdRef.current += 1;
    setSelectedDepartment(null);
    setDepartmentEmployees(null);
    setEmployeesLoading(false);
    setEmployeesError('');
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (!canManage) return;

    setFormError('');
    setActionError('');
    setSuccess('');
    setSaving(true);

    try {
      if (editingId) {
        await departmentService.update(editingId, { name, description });
        setSuccess('Department updated successfully');
      } else {
        await departmentService.create({ name, description });
        setSuccess('Department created successfully');
      }

      resetForm();
      await loadDepartments();
    } catch (error) {
      setFormError(getErrorMessage(error, 'Failed to save department'));
    } finally {
      setSaving(false);
    }
  };

  const handleEdit = (department) => {
    if (!canManage) return;

    setName(department.name);
    setDescription(department.description || '');
    setEditingId(department.id);
    setFormError('');
    setShowForm(true);
  };

  const handleDelete = async (department) => {
    if (!canDelete || !window.confirm(`Delete ${department.name}?`)) return;

    setActionError('');
    setSuccess('');
    setDeletingId(department.id);

    try {
      await departmentService.remove(department.id);
      setSuccess('Department deleted successfully');
      clearDepartmentEmployeePanel();
      await loadDepartments();
    } catch (error) {
      setActionError(getErrorMessage(
        error,
        'Failed to delete department. It may still have employees.'
      ));
    } finally {
      setDeletingId(null);
    }
  };

  const loadDepartmentEmployees = async (department, pageNumber = 0) => {
    const requestId = ++employeeRequestIdRef.current;
    setEmployeesLoading(true);
    setEmployeesError('');

    try {
      const { data } = await departmentService.getEmployees(
        department.id,
        pageNumber,
        EMPLOYEE_PAGE_SIZE
      );
      const page = data.data;
      if (!page || !Array.isArray(page.content)) {
        throw new Error('Invalid department employee response');
      }
      if (requestId !== employeeRequestIdRef.current) return;
      setDepartmentEmployees(page);
    } catch (error) {
      if (requestId !== employeeRequestIdRef.current) return;
      setDepartmentEmployees(null);
      setEmployeesError(getErrorMessage(error, 'Failed to load department employees'));
    } finally {
      if (requestId === employeeRequestIdRef.current) {
        setEmployeesLoading(false);
      }
    }
  };

  const handleViewEmployees = async (department) => {
    if (!canManage) return;
    if (selectedDepartment?.id === department.id) {
      clearDepartmentEmployeePanel();
      return;
    }

    setSelectedDepartment(department);
    setDepartmentEmployees(null);
    await loadDepartmentEmployees(department);
  };

  const filteredDepartments = departments.filter((department) => {
    const query = search.trim().toLowerCase();
    return !query
      || department.name?.toLowerCase().includes(query)
      || department.description?.toLowerCase().includes(query);
  });

  const departmentColumns = [
    {
      key: 'name',
      header: 'Department',
      render: (department) => (
        <div className="min-w-36">
          <p className="font-semibold text-slate-900">{department.name}</p>
          <p className="mt-1 text-xs text-slate-500">Department #{department.id}</p>
        </div>
      )
    },
    {
      key: 'description',
      header: 'Description',
      render: (department) => department.description || '—'
    },
    {
      key: 'employeeCount',
      header: 'Employees',
      render: (department) => (
        <Badge variant="info">{department.employeeCount ?? '—'}</Badge>
      )
    },
    ...(canManage
      ? [{
          key: 'actions',
          header: 'Actions',
          render: (department) => (
            <div className="flex flex-wrap items-center gap-2">
              <Button
                type="button"
                variant="secondary"
                className="px-3 py-1.5 text-xs"
                disabled={employeesLoading}
                onClick={() => handleViewEmployees(department)}
              >
                {selectedDepartment?.id === department.id ? 'Hide employees' : 'View employees'}
              </Button>
              <Button
                type="button"
                variant="secondary"
                className="px-3 py-1.5 text-xs"
                onClick={() => handleEdit(department)}
              >
                Edit
              </Button>
              {canDelete && (
                <Button
                  type="button"
                  variant="danger"
                  className="px-3 py-1.5 text-xs"
                  disabled={deletingId === department.id}
                  onClick={() => handleDelete(department)}
                >
                  {deletingId === department.id ? 'Deleting…' : 'Delete'}
                </Button>
              )}
            </div>
          )
        }]
      : [])
  ];

  const employeeColumns = [
    {
      key: 'employee',
      header: 'Employee',
      render: (employee) => (
        <div className="min-w-40">
          <p className="font-semibold text-slate-900">
            {[employee.firstName, employee.lastName].filter(Boolean).join(' ') || '—'}
          </p>
          <p className="mt-1 text-xs text-slate-500">{employee.employeeCode || '—'}</p>
        </div>
      )
    },
    { key: 'email', header: 'Email', render: (employee) => employee.email || '—' },
    { key: 'designation', header: 'Designation', render: (employee) => employee.designation || '—' },
    {
      key: 'status',
      header: 'Status',
      render: (employee) => employee.status
        ? <Badge variant="neutral">{employee.status}</Badge>
        : '—'
    },
    { key: 'dateOfJoining', header: 'Date joined', render: (employee) => employee.dateOfJoining || '—' }
  ];

  return (
    <AppLayout>
      <div className="space-y-6">
        <header className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
          <div>
            <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">Organization</p>
            <h1 className="mt-2 text-2xl font-semibold tracking-tight text-slate-900 sm:text-3xl">
              Departments
            </h1>
            <p className="mt-2 max-w-2xl text-sm text-slate-500">
              Browse teams, review department size, and manage department details.
            </p>
          </div>
          {canManage && (
            <Button
              type="button"
              onClick={() => {
                if (showForm) {
                  resetForm();
                } else {
                  setName('');
                  setDescription('');
                  setEditingId(null);
                  setFormError('');
                  setShowForm(true);
                }
              }}
            >
              {showForm ? 'Cancel' : 'Add department'}
            </Button>
          )}
        </header>

        {loadError && <Alert>{loadError}</Alert>}
        {actionError && <Alert>{actionError}</Alert>}
        {success && <Alert type="success">{success}</Alert>}

        {canManage && showForm && (
          <Card title={editingId ? 'Edit department' : 'Add department'}>
            {formError && <Alert>{formError}</Alert>}
            <form onSubmit={handleSubmit} className="grid grid-cols-1 gap-4 md:grid-cols-2">
              <div>
                <label htmlFor="department-name" className="mb-1.5 block text-sm font-medium text-slate-700">
                  Department name
                </label>
                <input
                  id="department-name"
                  value={name}
                  onChange={(event) => setName(event.target.value)}
                  required
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100"
                />
              </div>
              <div>
                <label htmlFor="department-description" className="mb-1.5 block text-sm font-medium text-slate-700">
                  Description
                </label>
                <input
                  id="department-description"
                  value={description}
                  onChange={(event) => setDescription(event.target.value)}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100"
                />
              </div>
              <div className="flex flex-wrap gap-3 md:col-span-2">
                <Button type="submit" disabled={saving}>
                  {saving ? 'Saving…' : editingId ? 'Save changes' : 'Create department'}
                </Button>
                <Button type="button" variant="secondary" disabled={saving} onClick={resetForm}>
                  Cancel
                </Button>
              </div>
            </form>
          </Card>
        )}

        <Card
          title="Department directory"
          actions={(
            <span className="text-sm text-slate-500">
              {departments.length} {departments.length === 1 ? 'department' : 'departments'}
            </span>
          )}
        >
          <div className="mb-5">
            <label htmlFor="department-search" className="sr-only">Search departments</label>
            <input
              id="department-search"
              type="search"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="Search by department name or description"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100 sm:max-w-md"
            />
          </div>

          {loading ? (
            <p role="status" className="rounded-xl border border-slate-200 bg-slate-50 px-4 py-10 text-center text-sm text-slate-500">
              Loading departments…
            </p>
          ) : (
            <Table
              columns={departmentColumns}
              rows={filteredDepartments}
              emptyMessage={departments.length === 0
                ? 'No departments are available.'
                : 'No departments match your search.'}
            />
          )}
        </Card>

        {canManage && selectedDepartment && (
          <Card
            title={`Employees · ${selectedDepartment.name}`}
            actions={(
              <Button
                type="button"
                variant="secondary"
                className="px-3 py-1.5 text-xs"
                onClick={() => handleViewEmployees(selectedDepartment)}
              >
                Close
              </Button>
            )}
          >
            {employeesError && <Alert>{employeesError}</Alert>}
            {employeesLoading ? (
              <p role="status" className="rounded-xl border border-slate-200 bg-slate-50 px-4 py-10 text-center text-sm text-slate-500">
                Loading department employees…
              </p>
            ) : departmentEmployees ? (
              <>
                <Table
                  columns={employeeColumns}
                  rows={departmentEmployees.content}
                  emptyMessage="No employees are assigned to this department."
                />
                <div className="mt-4 flex flex-wrap items-center justify-between gap-3">
                  <p className="text-sm text-slate-500">
                    {departmentEmployees.totalElements} total employees
                    {departmentEmployees.totalPages > 0
                      ? ` · Page ${departmentEmployees.pageNumber + 1} of ${departmentEmployees.totalPages}`
                      : ''}
                  </p>
                  <div className="flex gap-2">
                    <Button
                      type="button"
                      variant="secondary"
                      className="px-3 py-1.5 text-xs"
                      disabled={employeesLoading || departmentEmployees.pageNumber <= 0}
                      onClick={() => loadDepartmentEmployees(
                        selectedDepartment,
                        departmentEmployees.pageNumber - 1
                      )}
                    >
                      Previous
                    </Button>
                    <Button
                      type="button"
                      variant="secondary"
                      className="px-3 py-1.5 text-xs"
                      disabled={employeesLoading || departmentEmployees.last}
                      onClick={() => loadDepartmentEmployees(
                        selectedDepartment,
                        departmentEmployees.pageNumber + 1
                      )}
                    >
                      Next
                    </Button>
                  </div>
                </div>
              </>
            ) : null}
          </Card>
        )}
      </div>
    </AppLayout>
  );
}
