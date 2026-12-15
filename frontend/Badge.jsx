import { BUDGET_STATUS } from '../../utils/constants'

const TONES = {
  slate: 'bg-slate-100 text-slate-700',
  emerald: 'bg-emerald-50 text-emerald-700',
  amber: 'bg-amber-50 text-amber-800',
  orange: 'bg-orange-50 text-orange-800',
  red: 'bg-red-50 text-red-700',
  sky: 'bg-sky-50 text-sky-700',
}

export default function Badge({ tone = 'slate', children }) {
  return (
    <span className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ${TONES[tone]}`}>
      {children}
    </span>
  )
}

export function BudgetStatusBadge({ status }) {
  const meta = BUDGET_STATUS[status] ?? BUDGET_STATUS.NOT_SET
  return <Badge tone={meta.tone}>{meta.label}</Badge>
}

export function CategoryBadge({ category }) {
  return <Badge tone="slate">{category}</Badge>
}
