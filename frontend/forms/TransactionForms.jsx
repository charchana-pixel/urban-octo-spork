import { useState } from 'react'
import Modal from '../ui/Modal'
import Button from '../ui/Button'
import { SelectField, TextField } from '../ui/Fields'
import { InlineAlert } from '../ui/Feedback'
import { useToast } from '../../context/ToastContext'
import { createExpense, updateExpense } from '../../api/expenseApi'
import { createIncome, updateIncome } from '../../api/incomeApi'
import { EXPENSE_CATEGORIES, INCOME_CATEGORIES } from '../../utils/constants'
import { getErrorMessage, getFieldErrors } from '../../utils/errors'
import { toISODate } from '../../utils/format'
import { validateTransaction } from '../../utils/validation'

function TransactionForm({ record, categories, submitLabel, onSubmit, onCancel }) {
  const [values, setValues] = useState({
    title: record?.title ?? '',
    category: record?.category ?? categories[0],
    amount: record ? String(record.amount) : '',
    date: record?.date ?? toISODate(),
  })
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState(null)
  const [saving, setSaving] = useState(false)

  // Keep a legacy/custom category selectable when editing
  const categoryOptions = categories.includes(values.category)
    ? categories
    : [values.category, ...categories]

  const update = (field) => (event) => {
    setValues((current) => ({ ...current, [field]: event.target.value }))
    setErrors((current) => ({ ...current, [field]: undefined }))
  }

  async function handleSubmit(event) {
    event.preventDefault()
    const found = validateTransaction(values)
    setErrors(found)
    if (Object.keys(found).length > 0) return

    setSaving(true)
    setFormError(null)
    try {
      await onSubmit(values)
    } catch (error) {
      const fieldErrors = getFieldErrors(error)
      if (Object.keys(fieldErrors).length > 0) setErrors(fieldErrors)
      setFormError(getErrorMessage(error))
      setSaving(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="space-y-4">
      {formError && <InlineAlert tone="danger">{formError}</InlineAlert>}

      <TextField
        label="Title"
        value={values.title}
        onChange={update('title')}
        error={errors.title}
        maxLength={100}
        placeholder="e.g. Grocery shopping"
        autoFocus
      />
      <SelectField
        label="Category"
        value={values.category}
        onChange={update('category')}
        error={errors.category}
        options={categoryOptions.map((c) => ({ value: c, label: c }))}
      />
      <div className="grid gap-4 sm:grid-cols-2">
        <TextField
          label="Amount (₹)"
          value={values.amount}
          onChange={update('amount')}
          error={errors.amount}
          inputMode="decimal"
          placeholder="0.00"
        />
        <TextField
          label="Date"
          type="date"
          value={values.date}
          onChange={update('date')}
          error={errors.date}
          max={toISODate()}
        />
      </div>

      <div className="flex justify-end gap-2 pt-2">
        <Button variant="secondary" onClick={onCancel} disabled={saving}>
          Cancel
        </Button>
        <Button type="submit" loading={saving}>
          {submitLabel}
        </Button>
      </div>
    </form>
  )
}

function makeModal({ noun, categories, create, update }) {
  return function TransactionModal({ open, record, onClose, onSaved }) {
    const toast = useToast()
    const editing = Boolean(record)

    async function save(values) {
      if (editing) await update(record.id, values)
      else await create(values)
      toast.success(`${noun} ${editing ? 'updated' : 'added'} successfully.`)
      onClose()
      onSaved?.()
    }

    return (
      <Modal
        open={open}
        onClose={onClose}
        title={editing ? `Edit ${noun.toLowerCase()}` : `Add ${noun.toLowerCase()}`}
      >
        <TransactionForm
          record={record}
          categories={categories}
          submitLabel={editing ? 'Save changes' : `Add ${noun.toLowerCase()}`}
          onSubmit={save}
          onCancel={onClose}
        />
      </Modal>
    )
  }
}

export const ExpenseFormModal = makeModal({
  noun: 'Expense',
  categories: EXPENSE_CATEGORIES,
  create: createExpense,
  update: updateExpense,
})

export const IncomeFormModal = makeModal({
  noun: 'Income',
  categories: INCOME_CATEGORIES,
  create: createIncome,
  update: updateIncome,
})
