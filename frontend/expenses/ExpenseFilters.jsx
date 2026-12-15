import { useState } from 'react'
import { FilterX, Search } from 'lucide-react'
import Button from '../ui/Button'
import { SelectField, TextField } from '../ui/Fields'
import { EXPENSE_CATEGORIES } from '../../utils/constants'
import { validatePathText } from '../../utils/validation'

// One filter at a time: the backend has no endpoint combining filters,
// except "category + minimum amount".
const MODES = [
  { value: 'all', label: 'All expenses' },
  { value: 'category', label: 'Category' },
  { value: 'title', label: 'Title contains' },
  { value: 'dateRange', label: 'Date range' },
  { value: 'amountGreater', label: 'Amount greater than' },
  { value: 'amountLess', label: 'Amount less than' },
  { value: 'categoryAmount', label: 'Category + minimum amount' },
]

const EMPTY = { mode: 'all', category: EXPENSE_CATEGORIES[0], title: '', from: '', to: '', amount: '' }

function validateNonNegativeAmount(value) {
  const text = value.trim()
  if (!text) return 'Amount is required'
  if (!/^\d{1,10}(\.\d{1,2})?$/.test(text)) return 'Enter a valid amount (up to 2 decimal places)'
  return null
}

export default function ExpenseFilters({ onApply, onClear }) {
  const [draft, setDraft] = useState(EMPTY)
  const [errors, setErrors] = useState({})

  const set = (field) => (event) => {
    setDraft((current) => ({ ...current, [field]: event.target.value }))
    setErrors((current) => ({ ...current, [field]: undefined }))
  }

  function handleSubmit(event) {
    event.preventDefault()
    const { mode } = draft
    const found = {}

    if (mode === 'title') {
      const message = validatePathText(draft.title, 'Search text')
      if (message) found.title = message
    }
    if (mode === 'dateRange') {
      if (!draft.from) found.from = 'Start date is required'
      if (!draft.to) found.to = 'End date is required'
      if (draft.from && draft.to && draft.from > draft.to) found.to = 'End date must not be before the start date'
    }
    if (['amountGreater', 'amountLess', 'categoryAmount'].includes(mode)) {
      const message = validateNonNegativeAmount(draft.amount)
      if (message) found.amount = message
    }

    setErrors(found)
    if (Object.keys(found).length > 0) return

    onApply({
      mode,
      params: {
        category: draft.category,
        title: draft.title.trim(),
        from: draft.from,
        to: draft.to,
        amount: draft.amount.trim(),
      },
    })
  }

  function handleClear() {
    setDraft(EMPTY)
    setErrors({})
    onClear()
  }

  const { mode } = draft

  return (
    <form
      onSubmit={handleSubmit}
      noValidate
      className="grid items-start gap-3 border-b border-slate-100 p-5 sm:grid-cols-2 lg:grid-cols-4"
    >
      <SelectField label="Filter by" value={mode} onChange={set('mode')} options={MODES} />

      {(mode === 'category' || mode === 'categoryAmount') && (
        <SelectField
          label="Category"
          value={draft.category}
          onChange={set('category')}
          options={EXPENSE_CATEGORIES.map((c) => ({ value: c, label: c }))}
        />
      )}

      {mode === 'title' && (
        <TextField
          label="Title contains"
          value={draft.title}
          onChange={set('title')}
          error={errors.title}
          placeholder="e.g. grocery"
        />
      )}

      {mode === 'dateRange' && (
        <>
          <TextField label="From" type="date" value={draft.from} onChange={set('from')} error={errors.from} />
          <TextField label="To" type="date" value={draft.to} onChange={set('to')} error={errors.to} />
        </>
      )}

      {['amountGreater', 'amountLess', 'categoryAmount'].includes(mode) && (
        <TextField
          label={mode === 'amountLess' ? 'Amount below (₹)' : 'Amount above (₹)'}
          value={draft.amount}
          onChange={set('amount')}
          error={errors.amount}
          inputMode="decimal"
          placeholder="0.00"
        />
      )}

      <div className="flex items-end gap-2 lg:col-start-4 lg:justify-end">
        <Button type="submit" icon={Search} className="mt-6">
          Apply
        </Button>
        <Button variant="secondary" icon={FilterX} onClick={handleClear} className="mt-6">
          Clear
        </Button>
      </div>
    </form>
  )
}
