import { ArrowDownWideNarrow, ArrowUpNarrowWide } from 'lucide-react'
import { SelectField } from './Fields'
import { SORT_FIELDS } from '../../utils/constants'

export default function SortControls({ sortBy, direction, onChange }) {
  const asc = direction === 'asc'
  const Icon = asc ? ArrowUpNarrowWide : ArrowDownWideNarrow

  return (
    <div className="flex items-end gap-2">
      <SelectField
        label="Sort by"
        value={sortBy}
        onChange={(e) => onChange({ sortBy: e.target.value, direction })}
        options={SORT_FIELDS}
      />
      <button
        type="button"
        onClick={() => onChange({ sortBy, direction: asc ? 'desc' : 'asc' })}
        className="inline-flex h-[38px] items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 text-sm text-slate-700 hover:bg-slate-50"
        aria-label={`Sort direction: ${asc ? 'ascending' : 'descending'}. Click to reverse.`}
      >
        <Icon className="h-4 w-4" aria-hidden="true" />
        {asc ? 'Asc' : 'Desc'}
      </button>
    </div>
  )
}
