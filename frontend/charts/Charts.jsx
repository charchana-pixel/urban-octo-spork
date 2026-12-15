import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Line,
  LineChart,
  Pie,
  PieChart,
  ReferenceLine,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import { CHART_COLORS } from '../../utils/constants'
import { formatCompactINR, formatINR, formatPercent, shortMonthName } from '../../utils/format'

const tooltipFormatter = (value) => formatINR(value)

/** { FOOD: 120.5, RENT: 18000 } -> [{ name, value }] sorted by value (backend already sorts). */
export function breakdownEntries(map) {
  return Object.entries(map ?? {})
    .map(([name, value]) => ({ name, value: Number(value) }))
    .filter((entry) => entry.value > 0)
}

export function historyChartData(history) {
  return (history ?? []).map((m) => ({
    label: `${shortMonthName(m.month)} ${String(m.year).slice(2)}`,
    Income: Number(m.income),
    Expenses: Number(m.expenses),
    Net: Number(m.remainingBalance),
  }))
}

/** Donut chart plus a text legend (the legend doubles as an accessible data table). */
export function DonutChart({ data, ariaLabel }) {
  const total = data.reduce((sum, entry) => sum + entry.value, 0)

  return (
    <div className="grid items-center gap-4 sm:grid-cols-2">
      <div className="h-52" role="img" aria-label={ariaLabel}>
        <ResponsiveContainer width="100%" height="100%">
          <PieChart>
            <Pie
              data={data}
              dataKey="value"
              nameKey="name"
              innerRadius="60%"
              outerRadius="90%"
              paddingAngle={2}
              stroke="none"
            >
              {data.map((entry, index) => (
                <Cell key={entry.name} fill={CHART_COLORS[index % CHART_COLORS.length]} />
              ))}
            </Pie>
            <Tooltip formatter={tooltipFormatter} />
          </PieChart>
        </ResponsiveContainer>
      </div>
      <ul className="space-y-2 text-sm">
        {data.map((entry, index) => (
          <li key={entry.name} className="flex items-center justify-between gap-3">
            <span className="flex items-center gap-2 text-slate-700">
              <span
                className="h-2.5 w-2.5 rounded-full"
                style={{ backgroundColor: CHART_COLORS[index % CHART_COLORS.length] }}
                aria-hidden="true"
              />
              {entry.name}
            </span>
            <span className="text-right tabular-nums text-slate-900">
              {formatINR(entry.value)}
              <span className="ml-1 text-xs text-slate-500">
                ({formatPercent((entry.value / total) * 100)})
              </span>
            </span>
          </li>
        ))}
      </ul>
    </div>
  )
}

/** Horizontal share bars, used for income categories. */
export function BreakdownBars({ data }) {
  const total = data.reduce((sum, entry) => sum + entry.value, 0)
  return (
    <ul className="space-y-3">
      {data.map((entry, index) => {
        const share = total > 0 ? (entry.value / total) * 100 : 0
        return (
          <li key={entry.name}>
            <div className="mb-1 flex items-center justify-between text-sm">
              <span className="text-slate-700">{entry.name}</span>
              <span className="tabular-nums text-slate-900">
                {formatINR(entry.value)}
                <span className="ml-1 text-xs text-slate-500">({formatPercent(share)})</span>
              </span>
            </div>
            <div className="h-2 overflow-hidden rounded-full bg-slate-100">
              <div
                className="h-full rounded-full"
                style={{ width: `${share}%`, backgroundColor: CHART_COLORS[index % CHART_COLORS.length] }}
              />
            </div>
          </li>
        )
      })}
    </ul>
  )
}

export function IncomeExpenseChart({ history, ariaLabel }) {
  const data = historyChartData(history)
  return (
    <div className="h-72" role="img" aria-label={ariaLabel}>
      <ResponsiveContainer width="100%" height="100%">
        <BarChart data={data} margin={{ top: 8, right: 8, left: 0, bottom: 0 }}>
          <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#e2e8f0" />
          <XAxis dataKey="label" tickLine={false} axisLine={false} fontSize={12} />
          <YAxis tickFormatter={formatCompactINR} tickLine={false} axisLine={false} fontSize={12} width={56} />
          <Tooltip formatter={tooltipFormatter} />
          <Legend />
          <Bar dataKey="Income" fill="#059669" radius={[4, 4, 0, 0]} />
          <Bar dataKey="Expenses" fill="#f59e0b" radius={[4, 4, 0, 0]} />
        </BarChart>
      </ResponsiveContainer>
    </div>
  )
}

export function NetBalanceChart({ history, ariaLabel }) {
  const data = historyChartData(history)
  return (
    <div className="h-72" role="img" aria-label={ariaLabel}>
      <ResponsiveContainer width="100%" height="100%">
        <LineChart data={data} margin={{ top: 8, right: 8, left: 0, bottom: 0 }}>
          <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#e2e8f0" />
          <XAxis dataKey="label" tickLine={false} axisLine={false} fontSize={12} />
          <YAxis tickFormatter={formatCompactINR} tickLine={false} axisLine={false} fontSize={12} width={56} />
          <Tooltip formatter={tooltipFormatter} />
          <ReferenceLine y={0} stroke="#94a3b8" />
          <Line
            type="monotone"
            dataKey="Net"
            name="Net balance"
            stroke="#059669"
            strokeWidth={2.5}
            dot={{ r: 3 }}
          />
        </LineChart>
      </ResponsiveContainer>
    </div>
  )
}
