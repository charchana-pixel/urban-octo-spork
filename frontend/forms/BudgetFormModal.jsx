import { useState } from 'react'
import Modal from '../ui/Modal'
import Button from '../ui/Button'
import { SelectField, TextField } from '../ui/Fields'
import { InlineAlert } from '../ui/Feedback'
import { useToast } from '../../context/ToastContext'
import { saveBudget } from '../../api/budgetApi'
import { getErrorMessage, getFieldErrors } from '../../utils/errors'
import { formatMonthYear } from '../../utils/format'
import { MONTH_OPTIONS, yearOptions } from '../../utils/periods'
import { validateAmount } from '../../utils/validation'

function BudgetForm({ initialYear, initialMonth, initialAmount, lockPeriod, onSaved, onCancel }) {
  const toast = useToast()
  const [year, setYear] = useState(initialYear)
  const [month, setMonth] = useState(initialMonth)
  const [amount, setAmount] = useState(initialAmount ? String(initialAmount) : '')
  const [error, setError] = useState(null)
  const [formError, setFormError] = useState(null)
  const [saving, setSaving] = useState(false)

  async function handleSubmit(event) {
    event.preventDefault()
    const found = validateAmount(amount)
    setError(found)
    if (found) return

    setSaving(true)
    setFormError(null)
    try {
      await saveBudget(year, month, amount)
      toast.success(`Budget for ${formatMonthYear(year, month)} saved.`)
      onSaved()
    } catch (err) {
      setError(getFieldErrors(err).amount ?? null)
      setFormError(getErrorMessage(err))
      setSaving(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="space-y-4">
      {formError && <InlineAlert tone="danger">{formError}</InlineAlert>}
      <div className="grid gap-4 sm:grid-cols-2">
        <SelectField
          label="Month"
          value={month}
          onChange={(e) => setMonth(Number(e.target.value))}
          options={MONTH_OPTIONS}
          disabled={lockPeriod}
        />
        <SelectField
          label="Year"
          value={year}
          onChange={(e) => setYear(Number(e.target.value))}
          options={yearOptions(initialYear)}
          disabled={lockPeriod}
        />
      </div>
      <TextField
        label="Budget amount (₹)"
        value={amount}
        onChange={(e) => {
          setAmount(e.target.value)
          setError(null)
        }}
        error={error}
        inputMode="decimal"
        placeholder="e.g. 40000"
        hint="Saving replaces any existing budget for the selected month."
        autoFocus
      />
      <div className="flex justify-end gap-2 pt-2">
        <Button variant="secondary" onClick={onCancel} disabled={saving}>
          Cancel
        </Button>
        <Button type="submit" loading={saving}>
          Save budget
        </Button>
      </div>
    </form>
  )
}

export default function BudgetFormModal({
  open,
  year,
  month,
  existingAmount,
  lockPeriod = false,
  onClose,
  onSaved,
}) {
  return (
    <Modal
      open={open}
      onClose={onClose}
      title={existingAmount ? 'Edit monthly budget' : 'Set monthly budget'}
    >
      <BudgetForm
        initialYear={year}
        initialMonth={month}
        initialAmount={existingAmount}
        lockPeriod={lockPeriod}
        onCancel={onClose}
        onSaved={() => {
          onClose()
          onSaved?.()
        }}
      />
    </Modal>
  )
}
