import { useCallback, useState } from 'react'
import { FilterX, Pencil, Plus, Trash2, TrendingUp } from 'lucide-react'
import PageHeader from '../components/ui/PageHeader'
import Card from '../components/ui/Card'
import Button, { IconButton } from '../components/ui/Button'
import DataTable from '../components/ui/DataTable'
import Pagination from '../components/ui/Pagination'
import SortControls from '../components/ui/SortControls'
import { SelectField } from '../components/ui/Fields'
import { CategoryBadge } from '../components/ui/Badge'
import { ConfirmDialog } from '../components/ui/Modal'
import { EmptyState, ErrorState, InlineAlert, LoadingState } from '../components/ui/Feedback'
import { IncomeFormModal } from '../components/forms/TransactionForms'
import { deleteIncome, listIncomes } from '../api/incomeApi'
import { useAsync } from '../hooks/useAsync'
import { useToast } from '../context/ToastContext'
import { PAGE_SIZE } from '../utils/constants'
import { getErrorMessage } from '../utils/errors'
import { formatDate, formatINR } from '../utils/format'
import { MONTH_OPTIONS, yearOptions } from '../utils/periods'

export default function IncomesPage() {
  const toast = useToast()

  const [period, setPeriod] = useState({ year: '', month: '' }) // '' = no filter
  const [page, setPage] = useState(0)
  const [sort, setSort] = useState({ sortBy: 'date', direction: 'desc' })

  const [formRecord, setFormRecord] = useState(undefined) // undefined=closed, null=new, object=edit
  const [toDelete, setToDelete] = useState(null)
  const [deleting, setDeleting] = useState(false)

  const load = useCallback(
    () => listIncomes({ page, size: PAGE_SIZE, ...sort, year: period.year, month: period.month }),
    [page, sort, period],
  )
  const { data, loading, error, reload } = useAsync(load)

  const filtered = period.year !== ''

  const changeYear = (event) => {
    const year = event.target.value
    // The backend only accepts a month together with a year
    setPeriod({ year, month: year ? period.month : '' })
    setPage(0)
  }
  const changeMonth = (event) => {
    setPeriod({ ...period, month: event.target.value })
    setPage(0)
  }

  async function confirmDelete() {
    setDeleting(true)
    try {
      await deleteIncome(toDelete.id)
      toast.success('Income deleted.')
      setToDelete(null)
      if (data.items.length === 1 && page > 0) setPage(page - 1)
      else reload()
    } catch (err) {
      toast.error(getErrorMessage(err))
    } finally {
      setDeleting(false)
    }
  }

  const columns = [
    { key: 'date', header: 'Date', render: (row) => formatDate(row.date) },
    { key: 'title', header: 'Title', primary: true },
    { key: 'category', header: 'Category', render: (row) => <CategoryBadge category={row.category} /> },
    {
      key: 'amount',
      header: 'Amount',
      align: 'right',
      render: (row) => <span className="font-medium text-emerald-700">{formatINR(row.amount)}</span>,
    },
  ]

  return (
    <>
      <PageHeader
        title="Income"
        description="Record and review everything you earn."
        actions={
          <Button icon={Plus} onClick={() => setFormRecord(null)}>
            Add income
          </Button>
        }
      />

      <Card className="overflow-hidden [&>div]:p-0">
        <div className="flex flex-wrap items-end justify-between gap-3 border-b border-slate-100 p-5">
          <div className="flex flex-wrap items-end gap-2">
            <SelectField
              label="Year"
              value={period.year}
              onChange={changeYear}
              placeholder="All years"
              options={yearOptions()}
            />
            <SelectField
              label="Month"
              value={period.month}
              onChange={changeMonth}
              placeholder="All months"
              options={MONTH_OPTIONS}
              disabled={!period.year}
            />
            {filtered && (
              <Button
                variant="secondary"
                icon={FilterX}
                onClick={() => {
                  setPeriod({ year: '', month: '' })
                  setPage(0)
                }}
              >
                Clear
              </Button>
            )}
          </div>
          <SortControls
            sortBy={sort.sortBy}
            direction={sort.direction}
            onChange={(next) => {
              setSort(next)
              setPage(0)
            }}
          />
        </div>

        {!data && loading && <LoadingState label="Loading income…" />}
        {error && !data && <ErrorState message={error} onRetry={reload} />}
        {error && data && (
          <div className="px-5 pt-4">
            <InlineAlert tone="danger">{error}</InlineAlert>
          </div>
        )}

        {data && data.items.length === 0 && (
          <EmptyState
            icon={TrendingUp}
            title={filtered ? 'No income for this period' : 'No income recorded yet'}
            description={
              filtered
                ? 'Choose a different period or clear the filter.'
                : 'Add your salary or other earnings to see your balance.'
            }
            action={
              !filtered && (
                <Button icon={Plus} onClick={() => setFormRecord(null)}>
                  Add income
                </Button>
              )
            }
          />
        )}

        {data && data.items.length > 0 && (
          <div aria-busy={loading}>
            <DataTable
              caption="Income"
              columns={columns}
              rows={data.items}
              rowKey={(row) => row.id}
              actions={(row) => (
                <>
                  <IconButton icon={Pencil} label={`Edit ${row.title}`} onClick={() => setFormRecord(row)} />
                  <IconButton
                    icon={Trash2}
                    tone="danger"
                    label={`Delete ${row.title}`}
                    onClick={() => setToDelete(row)}
                  />
                </>
              )}
            />
            <Pagination
              page={data.page}
              totalPages={data.totalPages}
              totalItems={data.totalItems}
              size={PAGE_SIZE}
              onChange={setPage}
            />
          </div>
        )}
      </Card>

      <IncomeFormModal
        open={formRecord !== undefined}
        record={formRecord ?? null}
        onClose={() => setFormRecord(undefined)}
        onSaved={reload}
      />

      <ConfirmDialog
        open={toDelete !== null}
        title="Delete income?"
        message={toDelete ? `“${toDelete.title}” (${formatINR(toDelete.amount)}) will be permanently deleted.` : ''}
        loading={deleting}
        onConfirm={confirmDelete}
        onCancel={() => setToDelete(null)}
      />
    </>
  )
}
