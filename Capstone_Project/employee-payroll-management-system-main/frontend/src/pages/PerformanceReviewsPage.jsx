import React, { useEffect, useRef, useState } from 'react';
import AppLayout from '../layouts/AppLayout';
import { Alert, Badge, Button, Card, Table } from '../components/UI';
import { useAuth } from '../context/AuthContext';
import { employeeService } from '../services/employeeService';
import { performanceReviewService } from '../services/performanceReviewService';

const isManager = (role) => role === 'ADMIN' || role === 'HR';

function getErrorMessage(error, fallback) {
  return error.response?.data?.message || error.message || fallback;
}

export default function PerformanceReviewsPage() {
  const { user } = useAuth();
  const manager = isManager(user?.role);
  const [employees, setEmployees] = useState([]);
  const [reviews, setReviews] = useState([]);
  const [form, setForm] = useState({
    employeeId: '',
    periodStart: '',
    periodEnd: '',
    rating: '3',
    managerFeedback: ''
  });
  const [reviewsLoading, setReviewsLoading] = useState(true);
  const [employeesLoading, setEmployeesLoading] = useState(manager);
  const [saving, setSaving] = useState(false);
  const [reviewsLoaded, setReviewsLoaded] = useState(false);
  const [reviewsError, setReviewsError] = useState('');
  const [employeesError, setEmployeesError] = useState('');
  const [formError, setFormError] = useState('');
  const [success, setSuccess] = useState('');

  const reviewRequestIdRef = useRef(0);
  const employeeRequestIdRef = useRef(0);
  const isMountedRef = useRef(false);

  const loadReviews = async () => {
    if (!isMountedRef.current) return;
    const requestId = ++reviewRequestIdRef.current;
    setReviewsLoading(true);
    setReviewsError('');
    setReviewsLoaded(false);
    try {
      const { data } = manager
        ? await performanceReviewService.getAll()
        : await performanceReviewService.getMine();
      if (!isMountedRef.current || requestId !== reviewRequestIdRef.current) return;
      if (!Array.isArray(data.data?.content)) throw new Error('Invalid performance review response');
      setReviews(data.data.content);
      setReviewsLoaded(true);
    } catch (error) {
      if (!isMountedRef.current || requestId !== reviewRequestIdRef.current) return;
      setReviewsError(getErrorMessage(error, 'Failed to load performance reviews'));
    } finally {
      if (isMountedRef.current && requestId === reviewRequestIdRef.current) {
        setReviewsLoading(false);
      }
    }
  };

  const loadEmployees = async () => {
    if (!manager || !isMountedRef.current) return;
    const requestId = ++employeeRequestIdRef.current;
    setEmployeesLoading(true);
    setEmployeesError('');
    try {
      const { data } = await employeeService.getAll(0, 100);
      if (!isMountedRef.current || requestId !== employeeRequestIdRef.current) return;
      if (!Array.isArray(data.data?.content)) throw new Error('Invalid employee list response');
      setEmployees(data.data.content);
    } catch (error) {
      if (!isMountedRef.current || requestId !== employeeRequestIdRef.current) return;
      setEmployeesError(getErrorMessage(error, 'Failed to load employees'));
    } finally {
      if (isMountedRef.current && requestId === employeeRequestIdRef.current) {
        setEmployeesLoading(false);
      }
    }
  };

  useEffect(() => {
    isMountedRef.current = true;
    loadReviews();
    loadEmployees();
    return () => {
      isMountedRef.current = false;
      reviewRequestIdRef.current += 1;
      employeeRequestIdRef.current += 1;
    };
  }, []);

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (!manager || saving) return;
    setFormError('');
    setSuccess('');

    const rating = Number(form.rating);
    if (!form.employeeId) {
      setFormError('Select an employee.');
      return;
    }
    if (!form.periodStart || !form.periodEnd) {
      setFormError('Enter both review period dates.');
      return;
    }
    if (form.periodEnd < form.periodStart) {
      setFormError('Period end must be on or after period start.');
      return;
    }
    if (!Number.isInteger(rating) || rating < 1 || rating > 5) {
      setFormError('Rating must be a whole number from 1 to 5.');
      return;
    }
    if (!form.managerFeedback.trim() || form.managerFeedback.length > 2000) {
      setFormError('Manager feedback is required and must be 2000 characters or fewer.');
      return;
    }

    setSaving(true);
    try {
      await performanceReviewService.create({
        ...form,
        employeeId: Number(form.employeeId),
        rating
      });
      if (!isMountedRef.current) return;
      setSuccess('Performance review saved');
      setForm({ employeeId: '', periodStart: '', periodEnd: '', rating: '3', managerFeedback: '' });
      await loadReviews();
    } catch (error) {
      if (!isMountedRef.current) return;
      setFormError(getErrorMessage(error, 'Failed to save performance review'));
    } finally {
      if (isMountedRef.current) setSaving(false);
    }
  };

  const columns = [
    { key: 'employeeName', header: 'Employee' },
    {
      key: 'period',
      header: 'Review period',
      render: (review) => `${review.periodStart} – ${review.periodEnd}`
    },
    {
      key: 'rating',
      header: 'Rating',
      render: (review) => <Badge variant="info">{review.rating} / 5</Badge>
    },
    { key: 'managerFeedback', header: 'Manager feedback' },
    { key: 'reviewerUsername', header: 'Reviewer' }
  ];

  return (
    <AppLayout>
      <div className="space-y-6">
        <header>
          <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">People development</p>
          <h1 className="mt-2 text-2xl font-semibold tracking-tight text-slate-900 sm:text-3xl">
            Performance reviews
          </h1>
          <p className="mt-2 max-w-2xl text-sm text-slate-500">
            Record employee feedback and review performance history.
          </p>
        </header>

        {success && <Alert type="success">{success}</Alert>}
        {employeesError && <Alert>{employeesError}</Alert>}

        {manager && (
          <Card title="Record performance review">
            {formError && <Alert>{formError}</Alert>}
            <form onSubmit={handleSubmit} className="grid grid-cols-1 gap-4 md:grid-cols-2">
              <div>
                <label htmlFor="review-employee" className="mb-1.5 block text-sm font-medium text-slate-700">
                  Employee
                </label>
                <select
                  id="review-employee"
                  value={form.employeeId}
                  onChange={(event) => setForm((current) => ({ ...current, employeeId: event.target.value }))}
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
              <Field
                label="Rating (1–5)"
                name="rating"
                type="number"
                min="1"
                max="5"
                step="1"
                value={form.rating}
                onChange={(event) => setForm((current) => ({ ...current, rating: event.target.value }))}
                required
                disabled={saving}
              />
              <Field
                label="Period start"
                name="periodStart"
                type="date"
                value={form.periodStart}
                onChange={(event) => setForm((current) => ({ ...current, periodStart: event.target.value }))}
                required
                disabled={saving}
              />
              <Field
                label="Period end"
                name="periodEnd"
                type="date"
                value={form.periodEnd}
                onChange={(event) => setForm((current) => ({ ...current, periodEnd: event.target.value }))}
                min={form.periodStart || undefined}
                required
                disabled={saving}
              />
              <div className="md:col-span-2">
                <label htmlFor="review-feedback" className="mb-1.5 block text-sm font-medium text-slate-700">
                  Manager feedback
                </label>
                <textarea
                  id="review-feedback"
                  value={form.managerFeedback}
                  onChange={(event) => setForm((current) => ({ ...current, managerFeedback: event.target.value }))}
                  required
                  maxLength={2000}
                  rows={4}
                  disabled={saving}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100 disabled:bg-slate-100"
                />
                <p className="mt-1 text-right text-xs text-slate-400">
                  {form.managerFeedback.length}/2000
                </p>
              </div>
              <div className="md:col-span-2">
                <Button type="submit" disabled={saving || employeesLoading}>
                  {saving ? 'Saving review…' : 'Save review'}
                </Button>
              </div>
            </form>
          </Card>
        )}

        {reviewsLoaded && (
          <Card title="Reviews loaded">
            <p className="text-2xl font-semibold text-slate-900">{reviews.length}</p>
          </Card>
        )}

        <Card
          title={manager ? 'Performance report' : 'My reviews'}
          actions={(
            <Button type="button" variant="secondary" disabled={reviewsLoading} onClick={loadReviews}>
              {reviewsLoading ? 'Loading…' : 'Refresh'}
            </Button>
          )}
        >
          {reviewsError && <Alert>{reviewsError}</Alert>}
          {reviewsLoading ? (
            <p role="status" className="rounded-xl border border-slate-200 bg-slate-50 px-4 py-10 text-center text-sm text-slate-500">
              Loading performance reviews…
            </p>
          ) : !reviewsError ? (
            <Table
              columns={columns}
              rows={reviews}
              emptyMessage={manager ? 'No performance reviews are available.' : 'You have no performance reviews yet.'}
            />
          ) : null}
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
        className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100 disabled:bg-slate-100"
      />
    </div>
  );
}
