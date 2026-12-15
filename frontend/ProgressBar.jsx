const BAR_COLORS = {
  NOT_SET: 'bg-slate-300',
  WITHIN_BUDGET: 'bg-emerald-500',
  APPROACHING_LIMIT: 'bg-amber-500',
  LIMIT_REACHED: 'bg-orange-500',
  EXCEEDED: 'bg-red-500',
}

/** Budget utilization bar; the fill is capped at 100% while the label shows the real value. */
export default function ProgressBar({ percent, status, label }) {
  const value = Math.max(0, Math.min(100, Number(percent) || 0))
  return (
    <div
      role="progressbar"
      aria-label={label}
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuenow={Math.round(value)}
      className="h-2.5 w-full overflow-hidden rounded-full bg-slate-100"
    >
      <div
        className={`h-full rounded-full transition-[width] ${BAR_COLORS[status] ?? BAR_COLORS.NOT_SET}`}
        style={{ width: `${value}%` }}
      />
    </div>
  )
}
