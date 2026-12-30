import React, { useEffect, useRef, useState } from 'react';
import AppLayout from '../layouts/AppLayout';
import { Alert, Badge, Button, Card, Table } from '../components/UI';
import { attendanceService } from '../services/attendanceService';
import { useAuth } from '../context/AuthContext';

const HISTORY_PAGE_SIZE = 25;

function getErrorMessage(error, fallback) {
  return error.response?.data?.message || error.message || fallback;
}

function statusVariant(status) {
  switch (status?.toUpperCase()) {
    case 'PRESENT': return 'success';
    case 'ABSENT': return 'danger';
    case 'HALF_DAY': return 'warning';
    case 'ON_LEAVE': return 'info';
    default: return 'neutral';
  }
}

function formatTime(value) {
  return value ? value.split('T')[1]?.slice(0, 5) || '—' : '—';
}

export default function AttendancePage() {
  const { user } = useAuth();
  const [history, setHistory] = useState([]);
  const [historyPage, setHistoryPage] = useState(null);
  const [historyLoading, setHistoryLoading] = useState(true);
  const [historyError, setHistoryError] = useState('');
  const [summary, setSummary] = useState(null);
  const [summaryLoading, setSummaryLoading] = useState(true);
  const [summaryError, setSummaryError] = useState('');
  const [month, setMonth] = useState(new Date().getMonth() + 1);
  const [year, setYear] = useState(new Date().getFullYear());
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [actionError, setActionError] = useState('');
  const [success, setSuccess] = useState('');
  const [actionLoading, setActionLoading] = useState('');

  const historyRequestIdRef = useRef(0);
  const summaryRequestIdRef = useRef(0);
  const isMountedRef = useRef(false);
  const employeeId = user?.employeeId;

  const loadHistory = async (pageNumber = 0) => {
    if (!isMountedRef.current) return;
    const requestId = ++historyRequestIdRef.current;
    setHistoryLoading(true);
    setHistoryError('');
    if (!employeeId) {
      setHistory([]);
      setHistoryPage(null);
      setHistoryError('Your account is not linked to an employee record.');
      setHistoryLoading(false);
      return;
    }

    try {
      const { data } = await attendanceService.history(
        employeeId,
        pageNumber,
        HISTORY_PAGE_SIZE
      );
      const page = data.data;
      if (!page || !Array.isArray(page.content)) {
        throw new Error('Invalid attendance history response');
      }
      if (!isMountedRef.current || requestId !== historyRequestIdRef.current) return;
      setHistory(page.content);
      setHistoryPage(page);
    } catch (error) {
      if (!isMountedRef.current || requestId !== historyRequestIdRef.current) return;
      setHistoryError(getErrorMessage(error, 'Failed to load attendance history'));
    } finally {
      if (isMountedRef.current && requestId === historyRequestIdRef.current) {
        setHistoryLoading(false);
      }
    }
  };

  const loadSummary = async (selectedMonth = month, selectedYear = year) => {
    if (!isMountedRef.current) return;
    const requestId = ++summaryRequestIdRef.current;
    setSummaryLoading(true);
    setSummaryError('');
    setSummary(null);
    if (!employeeId) {
      setSummaryError('Your account is not linked to an employee record.');
      setSummaryLoading(false);
      return;
    }
    if (
      !Number.isInteger(selectedMonth) || selectedMonth < 1 || selectedMonth > 12
      || !Number.isInteger(selectedYear) || selectedYear < 1
    ) {
      setSummaryError('Enter a valid month and year.');
      setSummaryLoading(false);
      return;
    }

    try {
      const { data } = await attendanceService.monthlySummary(
        employeeId,
        selectedMonth,
        selectedYear
      );
      if (!isMountedRef.current || requestId !== summaryRequestIdRef.current) return;
      setSummary(data.data);
    } catch (error) {
      if (!isMountedRef.current || requestId !== summaryRequestIdRef.current) return;
      setSummaryError(getErrorMessage(error, 'Failed to load attendance summary'));
    } finally {
      if (isMountedRef.current && requestId === summaryRequestIdRef.current) {
        setSummaryLoading(false);
      }
    }
  };

  useEffect(() => {
    isMountedRef.current = true;
    loadHistory();
    loadSummary();
    return () => {
      isMountedRef.current = false;
      historyRequestIdRef.current += 1;
      summaryRequestIdRef.current += 1;
    };
  }, []);

  const runAttendanceAction = async (action) => {
    setActionError('');
    setSuccess('');
    setActionLoading(action);
    try {
      if (action === 'check-in') {
        await attendanceService.checkIn();
        setSuccess('Checked in successfully');
      } else {
        await attendanceService.checkOut();
        setSuccess('Checked out successfully');
      }
      await Promise.all([loadHistory(0), loadSummary(month, year)]);
    } catch (error) {
      setActionError(getErrorMessage(
        error,
        action === 'check-in' ? 'Check-in failed' : 'Check-out failed'
      ));
    } finally {
      setActionLoading('');
    }
  };

  const filteredHistory = history.filter((record) => (
    (!fromDate || record.attendanceDate >= fromDate)
    && (!toDate || record.attendanceDate <= toDate)
  ));
  const invalidDateRange = Boolean(fromDate && toDate && fromDate > toDate);

  const columns = [
    { key: 'attendanceDate', header: 'Date' },
    { key: 'checkInTime', header: 'Check in', render: (row) => formatTime(row.checkInTime) },
    { key: 'checkOutTime', header: 'Check out', render: (row) => formatTime(row.checkOutTime) },
    {
      key: 'status',
      header: 'Status',
      render: (row) => row.status
        ? <Badge variant={statusVariant(row.status)}>{row.status.replaceAll('_', ' ')}</Badge>
        : '—'
    }
  ];

  return (
    <AppLayout>
      <div className="space-y-6">
        <header>
          <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">Time & attendance</p>
          <h1 className="mt-2 text-2xl font-semibold tracking-tight text-slate-900 sm:text-3xl">Attendance</h1>
          <p className="mt-2 max-w-2xl text-sm text-slate-500">
            Record today’s attendance and review your attendance history and monthly summary.
          </p>
        </header>

        {actionError && <Alert>{actionError}</Alert>}
        {success && <Alert type="success">{success}</Alert>}

        <div className="grid grid-cols-1 gap-6 xl:grid-cols-[0.8fr_1.2fr]">
          <Card title="Today’s attendance">
            <p className="mb-5 text-sm text-slate-500">
              Check in when you start work and check out when you finish.
            </p>
            <div className="flex flex-col gap-3 sm:flex-row">
              <Button
                type="button"
                disabled={Boolean(actionLoading)}
                onClick={() => runAttendanceAction('check-in')}
              >
                {actionLoading === 'check-in' ? 'Checking in…' : 'Check in'}
              </Button>
              <Button
                type="button"
                variant="secondary"
                disabled={Boolean(actionLoading)}
                onClick={() => runAttendanceAction('check-out')}
              >
                {actionLoading === 'check-out' ? 'Checking out…' : 'Check out'}
              </Button>
            </div>
          </Card>

          <Card
            title="Monthly summary"
            actions={summary && (
              <Badge variant="info">
                {summary.month}/{summary.year}
              </Badge>
            )}
          >
            <div className="mb-5 grid grid-cols-1 gap-3 sm:grid-cols-[1fr_1fr_auto]">
              <div>
                <label htmlFor="summary-month" className="mb-1.5 block text-xs font-semibold uppercase tracking-wide text-slate-500">
                  Month
                </label>
                <input
                  id="summary-month"
                  type="number"
                  min="1"
                  max="12"
                  value={month}
                  onChange={(event) => {
                    summaryRequestIdRef.current += 1;
                    setSummaryLoading(false);
                    setMonth(Number(event.target.value));
                  }}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100"
                />
              </div>
              <div>
                <label htmlFor="summary-year" className="mb-1.5 block text-xs font-semibold uppercase tracking-wide text-slate-500">
                  Year
                </label>
                <input
                  id="summary-year"
                  type="number"
                  min="1"
                  value={year}
                  onChange={(event) => {
                    summaryRequestIdRef.current += 1;
                    setSummaryLoading(false);
                    setYear(Number(event.target.value));
                  }}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100"
                />
              </div>
              <div className="flex items-end">
                <Button
                  type="button"
                  variant="secondary"
                  disabled={summaryLoading}
                  onClick={() => loadSummary(month, year)}
                >
                  {summaryLoading ? 'Loading…' : 'Load summary'}
                </Button>
              </div>
            </div>

            {summaryError && <Alert>{summaryError}</Alert>}
            {summaryLoading ? (
              <p role="status" className="py-5 text-sm text-slate-500">Loading monthly summary…</p>
            ) : summary ? (
              <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
                {[
                  ['Present', summary.presentDays, 'success'],
                  ['Absent', summary.absentDays, 'danger'],
                  ['Half days', summary.halfDays, 'warning'],
                  ['On leave', summary.onLeaveDays, 'info'],
                  ['Working days', summary.totalWorkingDays, 'neutral']
                ].map(([label, value, variant]) => (
                  <div key={label} className="rounded-xl border border-slate-200 bg-slate-50 p-4">
                    <p className="text-xs font-medium text-slate-500">{label}</p>
                    <p className="mt-2 text-2xl font-semibold tracking-tight text-slate-900">
                      <Badge variant={variant}>{value}</Badge>
                    </p>
                  </div>
                ))}
              </div>
            ) : !summaryError ? (
              <p className="py-5 text-sm text-slate-500">No summary data is available.</p>
            ) : null}
          </Card>
        </div>

        <Card
          title="Attendance history"
          actions={(
            <Button
              type="button"
              variant="secondary"
              disabled={historyLoading}
              onClick={() => loadHistory(historyPage?.pageNumber ?? 0)}
            >
              {historyLoading ? 'Loading…' : 'Refresh'}
            </Button>
          )}
        >
          {historyError && <Alert>{historyError}</Alert>}
          <div className="mb-5 grid grid-cols-1 gap-3 sm:grid-cols-[1fr_1fr_auto] sm:items-end">
            <div>
              <label htmlFor="attendance-from-date" className="mb-1.5 block text-xs font-semibold uppercase tracking-wide text-slate-500">
                From date
              </label>
              <input
                id="attendance-from-date"
                type="date"
                value={fromDate}
                onChange={(event) => setFromDate(event.target.value)}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100"
              />
            </div>
            <div>
              <label htmlFor="attendance-to-date" className="mb-1.5 block text-xs font-semibold uppercase tracking-wide text-slate-500">
                To date
              </label>
              <input
                id="attendance-to-date"
                type="date"
                value={toDate}
                onChange={(event) => setToDate(event.target.value)}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-100"
              />
            </div>
            <Button
              type="button"
              variant="secondary"
              disabled={historyLoading || (!fromDate && !toDate)}
              onClick={() => {
                setFromDate('');
                setToDate('');
              }}
            >
              Clear dates
            </Button>
          </div>
          <p className="mb-3 text-xs text-slate-500">
            Date filters apply to the records on the currently loaded page.
          </p>
          {invalidDateRange && <Alert>From date must be on or before the to date.</Alert>}

          {historyLoading ? (
            <p role="status" className="rounded-xl border border-slate-200 bg-slate-50 px-4 py-10 text-center text-sm text-slate-500">
              Loading attendance history…
            </p>
          ) : !historyError || history.length > 0 ? (
            <>
              <Table
                columns={columns}
                rows={invalidDateRange ? [] : filteredHistory}
                emptyMessage={historyPage?.totalElements === 0
                  ? 'No attendance records are available.'
                  : 'No records on this page match the selected dates.'}
              />
              <div className="mt-4 flex flex-wrap items-center justify-between gap-3">
                <p className="text-sm text-slate-500">
                  {filteredHistory.length} shown on this page
                  {historyPage
                    ? ` · ${historyPage.totalElements} total · Page ${historyPage.pageNumber + 1} of ${Math.max(historyPage.totalPages, 1)}`
                    : ''}
                </p>
                {historyPage && (
                  <div className="flex gap-2">
                    <Button
                      type="button"
                      variant="secondary"
                      className="px-3 py-1.5 text-xs"
                      disabled={historyLoading || historyPage.pageNumber <= 0}
                      onClick={() => loadHistory(historyPage.pageNumber - 1)}
                    >
                      Previous
                    </Button>
                    <Button
                      type="button"
                      variant="secondary"
                      className="px-3 py-1.5 text-xs"
                      disabled={historyLoading || historyPage.last}
                      onClick={() => loadHistory(historyPage.pageNumber + 1)}
                    >
                      Next
                    </Button>
                  </div>
                )}
              </div>
            </>
          ) : null}
        </Card>
      </div>
    </AppLayout>
  );
}
