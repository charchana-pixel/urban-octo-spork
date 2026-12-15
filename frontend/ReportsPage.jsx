import { useCallback, useState } from 'react'
import { ChartColumn, Scale, TrendingDown, TrendingUp, Wallet } from 'lucide-react'
import PageHeader from '../components/ui/PageHeader'
import Card from '../components/ui/Card'
import DataTable from '../components/ui/DataTable'
import { SelectField } from '../components/ui/Fields'
import { EmptyState, ErrorState, LoadingState } from '../components/ui/Feedback'
import SummaryCard from '../components/dashboard/SummaryCard'
import {
  BreakdownBars,
  DonutChart,
  IncomeExpenseChart,
  NetBalanceChart,
  breakdownEntries,
} from '../components/charts/Charts'
import { getHistory, getSummary } from '../api/dashboardApi'
import { useAsync } from '../hooks/useAsync'
import { formatINR, formatMonthYear } from '../utils/format'

const RANGE_OPTIONS = [
  { value: 3, label: 'Last 3 months' },
  { value: 6, label: 'Last 6 months' },
  { value: 9, label: 'Last 9 months' },
  { value: 12, label: 'Last 12 months' },
]

function mergeCategories(target, source) {
  Object.entries(source ?? {}).forEach(([name, value]) => {
    target[name] = (target[name] ?? 0) + Number(value)
  })
}

function sortedTotals(map) {
  return Object.fromEntries(Object.entries(map).sort((a, b) => b[1] - a[1]))
}

// Category breakdowns are not exposed as a range endpoint, so they are summed from
// the per-month dashboard summaries of the months that have any activity.
async function loadReport(months) {
  const history = await getHistory(months)
  const active = history.filter((m) => Number(m.income) > 0 || Number(m.expenses) > 0)
  const summaries = await Promise.all(active.map((m) => getSummary(m.year, m.month)))

  const expenseByCategory = {}
  const incomeByCategory = {}
  summaries.forEach((s) => {
    mergeCategories(expenseByCategory, s.expenseByCategory)
    mergeCategories(incomeByCategory, s.incomeByCategory)
  })

  const totalIncome = history.reduce((sum, m) => sum + Number(m.income), 0)
  const totalExpenses = history.reduce((sum, m) => sum + Number(m.expenses), 0)

  return {
    history,
    hasData: active.length > 0,
    expenseByCategory: sortedTotals(expenseByCategory),
    incomeByCategory: sortedTotals(incomeByCategory),
    totalIncome,
    totalExpenses,
    net: totalIncome - totalExpenses,
    averageExpenses: history.length ? totalExpenses / history.length : 0,
  }
}

export default function ReportsPage() {
  const [months, setMonths] = useState(6)
  const load = useCallback(() => loadReport(months), [months])
  const { data, loading, error, reload } = useAsync(load)

  const columns = [
    { key: 'period', header: 'Month', primary: true, render: (m) => formatMonthYear(m.year, m.month) },
    { key: 'income', header: 'Income', align: 'right', render: (m) => formatINR(m.income) },
    { key: 'expenses', header: 'Expenses', align: 'right', render: (m) => formatINR(m.expenses) },
    {
      key: 'net',
      header: 'Net balance',
      align: 'right',
      render: (m) => (
        <span className={Number(m.remainingBalance) < 0 ? 'font-medium text-red-600' : ''}>
          {formatINR(m.remainingBalance)}
        </span>
      ),
    },
  ]

  return (
    <>
      <PageHeader title="Reports" description="Trends and category breakdowns across your recent months." />

      <div className="mb-6">
        <SelectField
          label="Period"
          value={months}
          onChange={(e) => setMonths(Number(e.target.value))}
          options={RANGE_OPTIONS}
          className="w-48"
        />
      </div>

      {!data && loading && <LoadingState label="Building your report…" />}
      {!data && error && <ErrorState message={error} onRetry={reload} />}

      {data && !data.hasData && (
        <Card>
          <EmptyState
            icon={ChartColumn}
            title="No activity in this period"
            description="Add income or expenses, or choose a longer period, to see reports."
          />
        </Card>
      )}

      {data && data.hasData && (
        <div className="space-y-6" aria-busy={loading}>
          <section aria-label="Period totals" className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <SummaryCard label="Total income" value={formatINR(data.totalIncome)} icon={TrendingUp} />
            <SummaryCard
              label="Total expenses"
              value={formatINR(data.totalExpenses)}
              icon={TrendingDown}
              tone="amber"
            />
            <SummaryCard
              label="Net balance"
              value={formatINR(data.net)}
              hint="Income minus expenses"
              icon={Scale}
              tone={data.net < 0 ? 'red' : 'sky'}
              valueClassName={data.net < 0 ? 'text-red-600' : ''}
            />
            <SummaryCard
              label="Average monthly spend"
              value={formatINR(data.averageExpenses)}
              hint={`Over ${data.history.length} months`}
              icon={Wallet}
              tone="slate"
            />
          </section>

          <div className="grid gap-6 lg:grid-cols-2">
            <Card title="Income vs expenses" subtitle="Monthly comparison">
              <IncomeExpenseChart
                history={data.history}
                ariaLabel={`Monthly income versus expenses for the last ${months} months`}
              />
            </Card>
            <Card title="Net balance trend" subtitle="Income minus expenses each month">
              <NetBalanceChart
                history={data.history}
                ariaLabel={`Net balance trend for the last ${months} months`}
              />
            </Card>
          </div>

          <div className="grid gap-6 lg:grid-cols-2">
            <Card title="Expenses by category" subtitle={`Last ${months} months`}>
              {Object.keys(data.expenseByCategory).length === 0 ? (
                <EmptyState title="No expenses in this period" />
              ) : (
                <DonutChart
                  data={breakdownEntries(data.expenseByCategory)}
                  ariaLabel="Expense breakdown by category"
                />
              )}
            </Card>
            <Card title="Income by category" subtitle={`Last ${months} months`}>
              {Object.keys(data.incomeByCategory).length === 0 ? (
                <EmptyState title="No income in this period" />
              ) : (
                <BreakdownBars data={breakdownEntries(data.incomeByCategory)} />
              )}
            </Card>
          </div>

          <Card title="Monthly breakdown" className="overflow-hidden [&>div]:p-0">
            <DataTable
              caption="Monthly income, expenses and net balance"
              columns={columns}
              rows={[...data.history].reverse()}
              rowKey={(m) => `${m.year}-${m.month}`}
            />
          </Card>
        </div>
      )}
    </>
  )
}
