import React, { useEffect, useState } from 'react';
import AppLayout from '../layouts/AppLayout';
import { Alert, Badge, Button, Card, Table } from '../components/UI';
import { leaveService } from '../services/leaveService';
import { useAuth } from '../context/AuthContext';

const EMPTY_FORM = { startDate: '', endDate: '', reason: '' };

function getErrorMessage(error, fallback) {
  return error.response?.data?.message || error.message || fallback;
}

function getToday() {
  const today = new Date();
  const month = String(today.getMonth() + 1).padStart(2, '0');
  const day = String(today.getDate()).padStart(2, '0');
  return `${today.getFullYear()}-${month}-${day}`;
}

function statusVariant(status) {
  switch (status?.toUpperCase()) {
    case 'APPROVED': return 'success';
    case 'REJECTED': return 'danger';
    case 'PENDING': return 'warning';
    default: return 'neutral';
  }
}

export default function LeavesPage() {
  const { user } = useAuth();
  const canApprove = user?.role === 'ADMIN' || user?.role === 'HR';

  const [myLeaves, setMyLeaves] = useState([]);
  const [pendingLeaves, setPendingLeaves] = useState([]);
  const [balance, setBalance] = useState(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [myLoading, setMyLoading] = useState(true);
  const [pendingLoading, setPendingLoading] = useState(canApprove);
  const [balanceLoading, setBalanceLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [decision, setDecision] = useState(null);
  const [myError, setMyError] = useState('');
  const [pendingError, setPendingError] = useState('');
  const [balanceError, setBalanceError] = useState('');
  const [formError, setFormError] = useState('');
  const [actionError, setActionError] = useState('');
  const [success, setSuccess] = useState('');

  const loadMyLeaves = async () => {
    setMyLoading(true);
    setMyError('');
    try {
      const { data } = await leaveService.myLeaves();
      if (!Array.isArray(data.data?.content)) {
        throw new Error('Invalid leave history response');
      }
      setMyLeaves(data.data.content);
    } catch (error) {
      setMyError(getErrorMessage(error, 'Failed to load your leave requests'));
    } finally {
      setMyLoading(false);
    }
  };

  const loadPending = async () => {
    if (!canApprove) {
      setPendingLoading(false);
      return;
    }

    setPendingLoading(true);
    setPendingError('');
    try {
      const { data } = await leaveService.pending();
      if (!Array.isArray(data.data?.content)) {
        throw new Error('Invalid pending leave response');
      }
      setPendingLeaves(data.data.content);
    } catch (error) {
      setPendingError(getErrorMessage(error, 'Failed to load pending leave requests'));
    } finally {
      setPendingLoading(false);
    }
  };

  const loadBalance = async () => {
    setBalanceLoading(true);
    setBalanceError('');
    try {
      const { data } = await leaveService.balance();
      if (!data.data) throw new Error('Invalid leave balance response');
      setBalance(data.data);
    } catch (error) {
      setBalanceError(getErrorMessage(error, 'Failed to load leave balance'));
    } finally {
      setBalanceLoading(false);
    }
  };

  useEffect(() => {
    loadMyLeaves();
    loadPending();
    loadBalance();
  }, []);

  const handleApply = async (event) => {
    event.preventDefault();
    setFormError('');
    setActionError('');
    setSuccess('');

    const today = getToday();
    if (form.startDate < today) {
      setFormError('Start date cannot be in the past.');
      return;
    }
    if (form.endDate < form.startDate) {
      setFormError('End date must be on or after the start date.');
      return;
    }

    setSaving(true);
    try {
      await leaveService.apply(form);
      setSuccess('Leave request submitted successfully.');
      setForm(EMPTY_FORM);
      await Promise.all([loadMyLeaves(), loadBalance()]);
    } catch (error) {
      setFormError(getErrorMessage(error, 'Failed to submit leave request'));
    } finally {
      setSaving(false);
    }
  };

  const handleDecision = async (id, result) => {
    if (!canApprove) return;

    setDecision({ id, result });
    setActionError('');
    setSuccess('');
    try {
      if (result === 'approve') {
        await leaveService.approve(id);
        setSuccess('Leave request approved.');
      } else {
        await leaveService.reject(id);
        setSuccess('Leave request rejected.');
      }
      await Promise.all([loadPending(), loadMyLeaves()]);
    } catch (error) {
      setActionError(getErrorMessage(
        error,
        result === 'approve' ? 'Failed to approve leave' : 'Failed to reject leave'
      ));
    } finally {
      setDecision(null);
    }
  };

  const myColumns = [
    { key: 'startDate', header: 'Start date' },
    { key: 'endDate', header: 'End date' },
    { key: 'totalDays', header: 'Days' },
    {
      key: 'reason',
      header: 'Reason',
      render: (leave) => <span className="block min-w-40 whitespace-pre-wrap">{leave.reason || '—'}</span>
    },
    {
      key: 'status',
      header: 'Status',
      render: (leave) => (
        <Badge variant={statusVariant(leave.status)}>{leave.status || 'Unknown'}</Badge>
      )
    }
  ];

  const pendingColumns = [
    { key: 'employeeName', header: 'Employee', render: (leave) => leave.employeeName || '—' },
    { key: 'startDate', header: 'Start date' },
    { key: 'endDate', header: 'End date' },
    { key: 'totalDays', header: 'Days' },
    {
      key: 'reason',
      header: 'Reason',
      render: (leave) => <span className="block min-w-40 whitespace-pre-wrap">{leave.reason || '—'}</span>
    },
    {
      key: 'actions',
      header: 'Actions',
      render: (leave) => (
        <div className="flex flex-wrap gap-2">
          <Button
            type="button"
            variant="success"
            className="px-3 py-1.5 text-xs"
            disabled={Boolean(decision)}
            onClick={() => handleDecision(leave.id, 'approve')}
          >
            {decision?.id === leave.id && decision.result === 'approve' ? 'Approving…' : 'Approve'}
          </Button>
          <Button
            type="button"
            variant="danger"
            className="px-3 py-1.5 text-xs"
            disabled={Boolean(decision)}
            onClick={() => handleDecision(leave.id, 'reject')}
          >
            {decision?.id === leave.id && decision.result === 'reject' ? 'Rejecting…' : 'Reject'}
          </Button>
        </div>
      )
    }
  ];

  return (
    <AppLayout>
      <div className="space-y-6">
        <header>
          <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">Time away</p>
          <h1 className="mt-2 text-2xl font-semibold tracking-tight text-slate-900 sm:text-3xl">
            Leave management
          </h1>
          <p className="mt-2 max-w-2xl text-sm text-slate-500">
            Apply for time off, track your requests, and review leave balances.
          </p>
        </header>

        {actionError && <Alert>{actionError}</Alert>}
        {success && <Alert type="success">{success}</Alert>}

        <div className="grid grid-cols-1 gap-6 xl:grid-cols-[1.2fr_0.8fr]">
          <Card title="Apply for leave">
            {formError && <Alert>{formError}</Alert>}
            <form onSubmit={handleApply} className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <div>
                <label htmlFor="leave-start-date" className="mb-1.5 block text-sm font-medium text-slate-700">
                  Start date
                </label>
                <input
                  id="leave-start-date"
                  type="date"
                  name="startDate"
                  value={form.startDate}
                  min={getToday()}
                  onChange={(event) => setForm((current) => ({ ...current, startDate: event.target.value }))}
                  required
                  disabled={saving}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100 disabled:bg-slate-100"
                />
              </div>
              <div>
                <label htmlFor="leave-end-date" className="mb-1.5 block text-sm font-medium text-slate-700">
                  End date
                </label>
                <input
                  id="leave-end-date"
                  type="date"
                  name="endDate"
                  value={form.endDate}
                  min={form.startDate || getToday()}
                  onChange={(event) => setForm((current) => ({ ...current, endDate: event.target.value }))}
                  required
                  disabled={saving}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100 disabled:bg-slate-100"
                />
              </div>
              <div className="sm:col-span-2">
                <label htmlFor="leave-reason" className="mb-1.5 block text-sm font-medium text-slate-700">
                  Reason <span className="font-normal text-slate-400">(optional)</span>
                </label>
                <textarea
                  id="leave-reason"
                  name="reason"
                  value={form.reason}
                  onChange={(event) => setForm((current) => ({ ...current, reason: event.target.value }))}
                  maxLength={500}
                  rows={4}
                  disabled={saving}
                  className="w-full resize-y rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100 disabled:bg-slate-100"
                />
                <p className="mt-1 text-right text-xs text-slate-400">{form.reason.length}/500</p>
              </div>
              <div className="sm:col-span-2">
                <Button type="submit" disabled={saving}>
                  {saving ? 'Submitting…' : 'Submit leave request'}
                </Button>
              </div>
            </form>
          </Card>

          <Card title="Leave balance">
            {balanceError && <Alert>{balanceError}</Alert>}
            {balanceLoading ? (
              <p role="status" className="py-5 text-sm text-slate-500">Loading leave balance…</p>
            ) : balance ? (
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-3 xl:grid-cols-1 2xl:grid-cols-3">
                <div className="rounded-xl border border-slate-200 bg-slate-50 p-4">
                  <p className="text-xs font-medium text-slate-500">Entitlement · {balance.year}</p>
                  <p className="mt-2 text-2xl font-semibold text-slate-900">{balance.totalEntitlement}</p>
                </div>
                <div className="rounded-xl border border-slate-200 bg-slate-50 p-4">
                  <p className="text-xs font-medium text-slate-500">Taken</p>
                  <p className="mt-2 text-2xl font-semibold text-slate-900">{balance.leavesTaken}</p>
                </div>
                <div className="rounded-xl border border-brand-100 bg-brand-50 p-4">
                  <p className="text-xs font-medium text-brand-700">Remaining</p>
                  <p className="mt-2 text-2xl font-semibold text-brand-900">{balance.leavesRemaining}</p>
                </div>
              </div>
            ) : (
              <p className="py-5 text-sm text-slate-500">No leave balance data is available.</p>
            )}
          </Card>
        </div>

        <Card title="My leave requests">
          {myError && <Alert>{myError}</Alert>}
          {myLoading ? (
            <p role="status" className="rounded-xl border border-slate-200 bg-slate-50 px-4 py-10 text-center text-sm text-slate-500">
              Loading your leave requests…
            </p>
          ) : (
            <Table
              columns={myColumns}
              rows={myLeaves}
              emptyMessage="You have not submitted any leave requests."
            />
          )}
        </Card>

        {canApprove && (
          <Card title="Pending approvals">
            {pendingError && <Alert>{pendingError}</Alert>}
            {pendingLoading ? (
              <p role="status" className="rounded-xl border border-slate-200 bg-slate-50 px-4 py-10 text-center text-sm text-slate-500">
                Loading pending requests…
              </p>
            ) : (
              <Table
                columns={pendingColumns}
                rows={pendingLeaves}
                emptyMessage="There are no pending leave requests."
              />
            )}
          </Card>
        )}
      </div>
    </AppLayout>
  );
}
