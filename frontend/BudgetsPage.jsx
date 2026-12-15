import { useCallback, useMemo, useState } from 'react'
import { PiggyBank, Pencil, Target, Trash2 } from 'lucide-react'
import PageHeader from '../components/ui/PageHeader'
import Card from '../components/ui/Card'
import Button, { IconButton } from '../components/ui/Button'
import PeriodSelector from '../components/ui/PeriodSelector'
import Pagination from '../components/ui/Pagination'
import ProgressBar from '../components/ui/ProgressBar'
import { BudgetStatusBadge } from '../components/ui/Badge'
import { ConfirmDialog } from '../components/ui/Modal'
import { EmptyState, ErrorState, LoadingState } from '../components/ui/Feedback'
import BudgetPanel from '../components/dashboard/BudgetPanel'
import BudgetFormModal from '../components/forms/BudgetFormModal'
import { deleteBudget, listBudgets } from '../api/budgetApi'
import { getSummary } from '../api/dashboardApi'
import { useAsync } from '../hooks/useAsync'
import { useToast } from '../context/ToastContext'
import { getErrorMessage } from '../utils/errors'
import { formatINR, formatMonthYear, formatPercent } from '../utils/format'
import { currentPeriod } from '../utils/periods'

const LIST_PAGE_SIZE = 6

export default function BudgetsPage() {
  const toast = useToast()
  const [period, setPeriod] = useState(currentPeriod)
  const [listPage, setListPage] = useState(0)
  const [form, setForm] = useState(null) // { year, month, existingAmount, lockPeriod }
  const [toDelete, setToDelete] = useState(null) // { year, month }
  const [deleting, setDeleting] = useState(false)

  const loadSelected = useCallback(() => getSummary(period.year, period.month), [period])
  const selected = useAsync(loadSelected)
  const budgets = useAsync(listBudgets)

  // Budgets are returned as a plain list; page them locally and load utilization only for the visible page.
  const visible = useMemo(
    () => (budgets.data ?? []).slice(listPage * LIST_PAGE_SIZE, (listPage + 1) * LIST_PAGE_SIZE),
    [budgets.data, listPage],
  )
  const loadUsage = useCallback(async () => {
    const summaries = await Promise.all(visible.map((b) => getSummary(b.year, b.month)))
    return Object.fromEntries(visible.map((b, i) => [b.id, summaries[i]]))
  }, [visible])
  const usage = useAsync(loadUsage)

  const reloadAll = () => {
    selected.reload()
    budgets.reload()
  }

  async function confirmDelete() {
    setDeleting(true)
    try {
      await deleteBudget(toDelete.year, toDelete.month)
      toast.success('Budget deleted.')
      setToDelete(null)
      if (visible.length === 1 && listPage > 0) setListPage(listPage - 1)
      reloadAll()
    } catch (err) {
      toast.error(getErrorMessage(err))
    } finally {
      setDeleting(false)
    }
  }

  const periodLabel = formatMonthYear(period.year, period.month)
  const current = selected.data
  const hasBudget = current && current.monthlyBudget !== null

  return (
    <>
      <PageHeader
        title="Budgets"
        description="Set a monthly spending limit and see how much of it you have used."
      />

      <div className="mb-6 flex flex-wrap items-end gap-3">
        <PeriodSelector year={period.year} month={period.month} onChange={setPeriod} />
      </div>

      <Card
        title={`Budget for ${periodLabel}`}
        action={
          current && (
            <div className="flex gap-2">
              <Button
                size="sm"
                icon={hasBudget ? Pencil : Target}
                onClick={() =>
                  setForm({
                    year: period.year,
                    month: period.month,
                    existingAmount: current.monthlyBudget,
                    lockPeriod: true,
                  })
                }
              >
                {hasBudget ? 'Update budget' : 'Set budget'}
              </Button>
              {hasBudget && (
                <Button
                  size="sm"
                  variant="secondary"
                  icon={Trash2}
                  onClick={() => setToDelete({ year: period.year, month: period.month })}
                >
                  Delete
                </Button>
              )}
            </div>
          )
        }
      >
        {!current && selected.loading && <LoadingState label="Loading budget…" />}
        {!current && selected.error && <ErrorState message={selected.error} onRetry={selected.reload} />}
        {current && (
          <div className="space-y-4">
            <BudgetPanel
              summary={current}
              onSetBudget={() =>
                setForm({
                  year: period.year,
                  month: period.month,
                  existingAmount: null,
                  lockPeriod: true,
                })
              }
            />
            <p className="border-t border-slate-100 pt-3 text-sm text-slate-500">
              Spent so far: <span className="font-medium text-slate-700">{formatINR(current.totalExpenses)}</span>{' '}
              across {current.expenseCount} {current.expenseCount === 1 ? 'transaction' : 'transactions'}.
            </p>
          </div>
        )}
      </Card>

      <section className="mt-8" aria-labelledby="all-budgets">
        <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
          <h2 id="all-budgets" className="text-lg font-semibold text-slate-900">
            All budgets
          </h2>
          <Button
            variant="secondary"
            icon={Target}
            onClick={() => setForm({ year: period.year, month: period.month, existingAmount: null, lockPeriod: false })}
          >
            Add budget
          </Button>
        </div>

        {!budgets.data && budgets.loading && <LoadingState label="Loading budgets…" />}
        {!budgets.data && budgets.error && <ErrorState message={budgets.error} onRetry={budgets.reload} />}

        {budgets.data && budgets.data.length === 0 && (
          <Card>
            <EmptyState
              icon={PiggyBank}
              title="No budgets yet"
              description="Create a monthly budget to get warnings before you overspend."
            />
          </Card>
        )}

        {budgets.data && budgets.data.length > 0 && (
          <>
            <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {visible.map((budget) => {
                const summary = usage.data?.[budget.id]
                const label = formatMonthYear(budget.year, budget.month)
                return (
                  <li key={budget.id} className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
                    <div className="flex items-start justify-between gap-2">
                      <div>
                        <h3 className="font-semibold text-slate-900">{label}</h3>
                        <p className="text-sm tabular-nums text-slate-500">{formatINR(budget.amount)}</p>
                      </div>
                      <div className="flex">
                        <IconButton
                          icon={Pencil}
                          label={`Edit budget for ${label}`}
                          onClick={() =>
                            setForm({
                              year: budget.year,
                              month: budget.month,
                              existingAmount: budget.amount,
                              lockPeriod: true,
                            })
                          }
                        />
                        <IconButton
                          icon={Trash2}
                          tone="danger"
                          label={`Delete budget for ${label}`}
                          onClick={() => setToDelete({ year: budget.year, month: budget.month })}
                        />
                      </div>
                    </div>

                    {summary ? (
                      <div className="mt-4 space-y-2">
                        <div className="flex items-center justify-between text-sm">
                          <BudgetStatusBadge status={summary.budgetStatus} />
                          <span className="tabular-nums text-slate-600">
                            {formatPercent(summary.budgetUtilizationPercent)}
                          </span>
                        </div>
                        <ProgressBar
                          percent={summary.budgetUtilizationPercent}
                          status={summary.budgetStatus}
                          label={`Utilization for ${label}`}
                        />
                        <p className="text-xs text-slate-500">
                          Spent {formatINR(summary.totalExpenses)} ·{' '}
                          {Number(summary.remainingBudget) < 0
                            ? `over by ${formatINR(Math.abs(Number(summary.remainingBudget)))}`
                            : `${formatINR(summary.remainingBudget)} left`}
                        </p>
                      </div>
                    ) : (
                      <p className="mt-4 text-xs text-slate-400">
                        {usage.error ? 'Utilization unavailable' : 'Loading utilization…'}
                      </p>
                    )}
                  </li>
                )
              })}
            </ul>
            <div className="mt-4 overflow-hidden rounded-xl border border-slate-200 bg-white">
              <Pagination
                page={listPage}
                totalPages={Math.ceil(budgets.data.length / LIST_PAGE_SIZE)}
                totalItems={budgets.data.length}
                size={LIST_PAGE_SIZE}
                onChange={setListPage}
              />
            </div>
          </>
        )}
      </section>

      {form && (
        <BudgetFormModal
          open
          year={form.year}
          month={form.month}
          existingAmount={form.existingAmount}
          lockPeriod={form.lockPeriod}
          onClose={() => setForm(null)}
          onSaved={() => {
            reloadAll()
          }}
        />
      )}

      <ConfirmDialog
        open={toDelete !== null}
        title="Delete budget?"
        message={
          toDelete
            ? `The budget for ${formatMonthYear(toDelete.year, toDelete.month)} will be removed. Your expenses are not affected.`
            : ''
        }
        loading={deleting}
        onConfirm={confirmDelete}
        onCancel={() => setToDelete(null)}
      />
    </>
  )
}
