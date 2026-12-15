import { useCallback, useState } from 'react'
import { Banknote, ChartColumn, Plus, Scale, Target, TrendingDown, TrendingUp } from 'lucide-react'
import PageHeader from '../components/ui/PageHeader'
import Card from '../components/ui/Card'
import Button from '../components/ui/Button'
import PeriodSelector from '../components/ui/PeriodSelector'
import { EmptyState, ErrorState, LoadingState } from '../components/ui/Feedback'
import SummaryCard from '../components/dashboard/SummaryCard'
import BudgetPanel from '../components/dashboard/BudgetPanel'
import {
  BreakdownBars,
  DonutChart,
  IncomeExpenseChart,
  breakdownEntries,
} from '../components/charts/Charts'
import { ExpenseFormModal, IncomeFormModal } from '../components/forms/TransactionForms'
import BudgetFormModal from '../components/forms/BudgetFormModal'
import { getHistory, getSummary } from '../api/dashboardApi'
import { useAsync } from '../hooks/useAsync'
import { formatINR, formatMonthYear } from '../utils/format'
import { currentPeriod } from '../utils/periods'

const HISTORY_MONTHS = 6

export default function DashboardPage() {
  const [period, setPeriod] = useState(currentPeriod)
  const [modal, setModal] = useState(null) // 'expense' | 'income' | 'budget'

  const loadSummary = useCallback(() => getSummary(period.year, period.month), [period])
  const loadHistory = useCallback(() => getHistory(HISTORY_MONTHS), [])

  const summary = useAsync(loadSummary)
  const history = useAsync(loadHistory)

  const refresh = () => {
    summary.reload()
    history.reload()
  }

  const closeModal = () => setModal(null)
  const periodLabel = formatMonthYear(period.year, period.month)
  const data = summary.data

  const hasHistoryData = (history.data ?? []).some(
    (m) => Number(m.income) > 0 || Number(m.expenses) > 0,
  )

  return (
    <>
      <PageHeader
        title="Dashboard"
        description={`Your financial overview for ${periodLabel}.`}
        actions={
          <>
            <Button icon={Plus} onClick={() => setModal('expense')}>
              Add expense
            </Button>
            <Button variant="secondary" icon={Plus} onClick={() => setModal('income')}>
              Add income
            </Button>
            <Button variant="secondary" icon={Target} onClick={() => setModal('budget')}>
              Set budget
            </Button>
          </>
        }
      />

      <div className="mb-6">
        <PeriodSelector year={period.year} month={period.month} onChange={setPeriod} />
      </div>

      {!data && summary.loading && <LoadingState label="Loading your dashboard…" />}
      {!data && summary.error && <ErrorState message={summary.error} onRetry={summary.reload} />}

      {data && (
        <div className="space-y-6" aria-busy={summary.loading}>
          <section aria-label="Monthly totals" className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <SummaryCard
              label="Total income"
              value={formatINR(data.totalIncome)}
              hint={`${data.incomeCount} ${data.incomeCount === 1 ? 'entry' : 'entries'}`}
              icon={TrendingUp}
            />
            <SummaryCard
              label="Total expenses"
              value={formatINR(data.totalExpenses)}
              hint={`${data.expenseCount} ${data.expenseCount === 1 ? 'transaction' : 'transactions'}`}
              icon={TrendingDown}
              tone="amber"
            />
            <SummaryCard
              label="Remaining balance"
              value={formatINR(data.remainingBalance)}
              hint={
                Number(data.remainingBalance) < 0
                  ? 'Spending is higher than income this month'
                  : 'Income minus expenses'
              }
              icon={Scale}
              tone={Number(data.remainingBalance) < 0 ? 'red' : 'sky'}
              valueClassName={Number(data.remainingBalance) < 0 ? 'text-red-600' : ''}
            />
            <SummaryCard
              label="Monthly budget"
              value={data.monthlyBudget === null ? 'Not set' : formatINR(data.monthlyBudget)}
              hint={
                data.monthlyBudget === null
                  ? 'No budget for this month'
                  : `Remaining: ${formatINR(data.remainingBudget)}`
              }
              icon={Banknote}
              tone="slate"
            />
          </section>

          <div className="grid gap-6 lg:grid-cols-2">
            <Card title="Budget utilization" subtitle={periodLabel}>
              <BudgetPanel summary={data} onSetBudget={() => setModal('budget')} />
            </Card>

            <Card title="Expenses by category" subtitle={periodLabel}>
              {data.expenseCount === 0 ? (
                <EmptyState
                  title="No expenses this month"
                  description="Add an expense to see where your money goes."
                  action={
                    <Button icon={Plus} size="sm" onClick={() => setModal('expense')}>
                      Add expense
                    </Button>
                  }
                />
              ) : (
                <DonutChart
                  data={breakdownEntries(data.expenseByCategory)}
                  ariaLabel={`Expense breakdown by category for ${periodLabel}`}
                />
              )}
            </Card>
          </div>

          <div className="grid gap-6 lg:grid-cols-2">
            <Card title="Income by category" subtitle={periodLabel}>
              {data.incomeCount === 0 ? (
                <EmptyState
                  title="No income this month"
                  description="Record income to track your earnings by source."
                  action={
                    <Button icon={Plus} size="sm" onClick={() => setModal('income')}>
                      Add income
                    </Button>
                  }
                />
              ) : (
                <BreakdownBars data={breakdownEntries(data.incomeByCategory)} />
              )}
            </Card>

            <Card title="Income vs expenses" subtitle={`Last ${HISTORY_MONTHS} months`}>
              {history.loading && !history.data && <LoadingState />}
              {history.error && !history.data && (
                <ErrorState message={history.error} onRetry={history.reload} />
              )}
              {history.data &&
                (hasHistoryData ? (
                  <IncomeExpenseChart
                    history={history.data}
                    ariaLabel={`Income versus expenses for the last ${HISTORY_MONTHS} months`}
                  />
                ) : (
                  <EmptyState
                    icon={ChartColumn}
                    title="No activity yet"
                    description="Your monthly trend will appear once you add income or expenses."
                  />
                ))}
            </Card>
          </div>
        </div>
      )}

      <ExpenseFormModal open={modal === 'expense'} onClose={closeModal} onSaved={refresh} />
      <IncomeFormModal open={modal === 'income'} onClose={closeModal} onSaved={refresh} />
      <BudgetFormModal
        open={modal === 'budget'}
        year={period.year}
        month={period.month}
        existingAmount={data?.monthlyBudget ?? null}
        onClose={closeModal}
        onSaved={refresh}
      />
    </>
  )
}
