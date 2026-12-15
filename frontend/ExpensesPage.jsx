import { useCallback, useState } from 'react'
import { Pencil, Plus, Receipt, Trash2 } from 'lucide-react'
import PageHeader from '../components/ui/PageHeader'
import Card from '../components/ui/Card'
import Button, { IconButton } from '../components/ui/Button'
import DataTable from '../components/ui/DataTable'
import Pagination from '../components/ui/Pagination'
import SortControls from '../components/ui/SortControls'
import { CategoryBadge } from '../components/ui/Badge'
import { ConfirmDialog } from '../components/ui/Modal'
import { EmptyState, ErrorState, InlineAlert, LoadingState } from '../components/ui/Feedback'
import ExpenseFilters from '../components/expenses/ExpenseFilters'
import { ExpenseFormModal } from '../components/forms/TransactionForms'
import { deleteExpense, filterExpenses, listExpenses } from '../api/expenseApi'
import { paginateLocal } from '../api/adapters'
import { useAsync } from '../hooks/useAsync'
import { useToast } from '../context/ToastContext'
import { PAGE_SIZE } from '../utils/constants'
import { getErrorMessage } from '../utils/errors'
import { formatDate, formatINR } from '../utils/format'

const ALL = { mode: 'all', params: {} }

export default function ExpensesPage() {
  const toast = useToast()

  const [applied, setApplied] = useState(ALL)
  const [page, setPage] = useState(0)
  const [sort, setSort] = useState({ sortBy: 'date', direction: 'desc' })

  const [formRecord, setFormRecord] = useState(undefined) // undefined=closed, null=new, object=edit
  const [toDelete, setToDelete] = useState(null)
  const [deleting, setDeleting] = useState(false)

  const load = useCallback(async () => {
    const query = { page, size: PAGE_SIZE, ...sort }
    if (applied.mode === 'all') return listExpenses(query)
    // Filter endpoints return the whole matching list; sort and page it locally.
    return paginateLocal(await filterExpenses(applied.mode, applied.params), query)
  }, [applied, page, sort])

  const { data, loading, error, reload } = useAsync(load)

  const filtered = applied.mode !== 'all'

  function applyFilter(next) {
    setApplied(next)
    setPage(0)
  }

  async function confirmDelete() {
    setDeleting(true)
    try {
      await deleteExpense(toDelete.id)
      toast.success('Expense deleted.')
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
    { key: 'amount', header: 'Amount', align: 'right', render: (row) => formatINR(row.amount) },
  ]

  return (
    <>
      <PageHeader
        title="Expenses"
        description="Track, search and manage your spending."
        actions={
          <Button icon={Plus} onClick={() => setFormRecord(null)}>
            Add expense
          </Button>
        }
      />

      <Card className="overflow-hidden [&>div]:p-0">
        <ExpenseFilters onApply={applyFilter} onClear={() => applyFilter(ALL)} />

        <div className="flex flex-wrap items-end justify-between gap-3 px-5 py-3">
          <p className="text-sm text-slate-500">
            {filtered
              ? 'Showing all matches for the selected filter (one filter at a time; only category + minimum amount can be combined).'
              : 'Showing all of your expenses.'}
          </p>
          <SortControls
            sortBy={sort.sortBy}
            direction={sort.direction}
            onChange={(next) => {
              setSort(next)
              setPage(0)
            }}
          />
        </div>

        {!data && loading && <LoadingState label="Loading expenses…" />}
        {error && !data && <ErrorState message={error} onRetry={reload} />}
        {error && data && (
          <div className="px-5 pb-4">
            <InlineAlert tone="danger">{error}</InlineAlert>
          </div>
        )}

        {data && data.items.length === 0 && (
          <EmptyState
            icon={Receipt}
            title={filtered ? 'No expenses match this filter' : 'No expenses yet'}
            description={
              filtered
                ? 'Try different filter values or clear the filter.'
                : 'Add your first expense to start tracking your spending.'
            }
            action={
              !filtered && (
                <Button icon={Plus} onClick={() => setFormRecord(null)}>
                  Add expense
                </Button>
              )
            }
          />
        )}

        {data && data.items.length > 0 && (
          <div aria-busy={loading}>
            <DataTable
              caption="Expenses"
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

      <ExpenseFormModal
        open={formRecord !== undefined}
        record={formRecord ?? null}
        onClose={() => setFormRecord(undefined)}
        onSaved={reload}
      />

      <ConfirmDialog
        open={toDelete !== null}
        title="Delete expense?"
        message={toDelete ? `“${toDelete.title}” (${formatINR(toDelete.amount)}) will be permanently deleted.` : ''}
        loading={deleting}
        onConfirm={confirmDelete}
        onCancel={() => setToDelete(null)}
      />
    </>
  )
}
