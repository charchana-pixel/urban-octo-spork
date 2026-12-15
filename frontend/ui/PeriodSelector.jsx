import { SelectField } from './Fields'
import { MONTH_OPTIONS, yearOptions } from '../../utils/periods'

/** Month + year pickers. onChange receives { year, month }. */
export default function PeriodSelector({ year, month, onChange }) {
  return (
    <div className="flex items-end gap-2">
      <SelectField
        label="Month"
        value={month}
        onChange={(e) => onChange({ year, month: Number(e.target.value) })}
        options={MONTH_OPTIONS}
      />
      <SelectField
        label="Year"
        value={year}
        onChange={(e) => onChange({ year: Number(e.target.value), month })}
        options={yearOptions()}
      />
    </div>
  )
}
