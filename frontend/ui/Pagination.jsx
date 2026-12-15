import { ChevronLeft, ChevronRight } from 'lucide-react'
import Button from './Button'

/** `page` is zero-based (matches the backend). */
export default function Pagination({ page, totalPages, totalItems, size, onChange }) {
  if (totalItems === 0) return null

  const from = page * size + 1
  const to = Math.min(totalItems, (page + 1) * size)

  return (
    <nav
      className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 px-5 py-3"
      aria-label="Pagination"
    >
      <p className="text-sm text-slate-500">
        Showing <span className="font-medium text-slate-700">{from}</span>–
        <span className="font-medium text-slate-700">{to}</span> of{' '}
        <span className="font-medium text-slate-700">{totalItems}</span>
      </p>
      <div className="flex items-center gap-2">
        <Button
          variant="secondary"
          size="sm"
          icon={ChevronLeft}
          onClick={() => onChange(page - 1)}
          disabled={page <= 0}
          aria-label="Previous page"
        >
          Prev
        </Button>
        <span className="text-sm text-slate-600" aria-live="polite">
          Page {page + 1} of {Math.max(totalPages, 1)}
        </span>
        <Button
          variant="secondary"
          size="sm"
          onClick={() => onChange(page + 1)}
          disabled={page + 1 >= totalPages}
          aria-label="Next page"
        >
          Next
          <ChevronRight className="h-4 w-4" aria-hidden="true" />
        </Button>
      </div>
    </nav>
  )
}
