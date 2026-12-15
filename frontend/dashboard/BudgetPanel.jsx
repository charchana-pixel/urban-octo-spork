import { Target } from 'lucide-react'
import Button from '../ui/Button'
import { BudgetStatusBadge } from '../ui/Badge'
import { InlineAlert } from '../ui/Feedback'
import ProgressBar from '../ui/ProgressBar'
import { formatINR, formatMonthYear, formatPercent } from '../../utils/format'

/** Budget utilization, remaining budget and status warnings for one month summary. */
export default function BudgetPanel({ summary, onSetBudget }) {
  const { budgetStatus: status, monthlyBudget, remainingBudget, budgetUtilizationPercent } = summary
  const period = formatMonthYear(summary.year, summary.month)

  if (status === 'NOT_SET') {
    return (
      <div className="flex flex-col items-start gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <BudgetStatusBadge status={status} />
          <p className="mt-2 text-sm text-slate-600">
            No budget is set for {period}. Set one to track your spending against a monthly limit.
          </p>
        </div>
        <Button icon={Target} onClick={onSetBudget}>
          Set budget
        </Button>
      </div>
    )
  }

  const over = Number(remainingBudget) < 0

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <BudgetStatusBadge status={status} />
        <span className="text-sm font-medium tabular-nums text-slate-700">
          {formatPercent(budgetUtilizationPercent)} used
        </span>
      </div>

      <ProgressBar
        percent={budgetUtilizationPercent}
        status={status}
        label={`Budget utilization for ${period}`}
      />

      <dl className="grid grid-cols-2 gap-4 text-sm">
        <div>
          <dt className="text-slate-500">Monthly budget</dt>
          <dd className="mt-0.5 font-semibold tabular-nums text-slate-900">{formatINR(monthlyBudget)}</dd>
        </div>
        <div>
          <dt className="text-slate-500">{over ? 'Over budget by' : 'Remaining budget'}</dt>
          <dd className={`mt-0.5 font-semibold tabular-nums ${over ? 'text-red-600' : 'text-slate-900'}`}>
            {formatINR(Math.abs(Number(remainingBudget)))}
          </dd>
        </div>
      </dl>

      {status === 'APPROACHING_LIMIT' && (
        <InlineAlert tone="warning">
          You have used {formatPercent(budgetUtilizationPercent)} of this month&apos;s budget. Spending is
          approaching the limit.
        </InlineAlert>
      )}
      {status === 'LIMIT_REACHED' && (
        <InlineAlert tone="warning">You have used exactly 100% of this month&apos;s budget.</InlineAlert>
      )}
      {status === 'EXCEEDED' && (
        <InlineAlert tone="danger">
          This month&apos;s budget is exceeded by {formatINR(Math.abs(Number(remainingBudget)))}.
        </InlineAlert>
      )}
    </div>
  )
}
