// The single place that knows the Spring Data PageImpl response shape.

/** Spring PageImpl -> { items, page, size, totalItems, totalPages } */
export function adaptPage(data) {
  return {
    items: data?.content ?? [],
    page: data?.number ?? 0,
    size: data?.size ?? 0,
    totalItems: data?.totalElements ?? 0,
    totalPages: data?.totalPages ?? 0,
  }
}

/**
 * Some backend filter endpoints return a plain list (not a page). This produces the same
 * { items, page, size, totalItems, totalPages } shape by sorting/slicing the full result locally.
 */
export function paginateLocal(list, { page, size, sortBy, direction }) {
  const factor = direction === 'asc' ? 1 : -1
  const sorted = [...list].sort((a, b) => {
    const x = a[sortBy]
    const y = b[sortBy]
    if (typeof x === 'number' && typeof y === 'number') return (x - y) * factor
    return String(x).localeCompare(String(y)) * factor || a.id - b.id
  })
  const totalPages = Math.max(1, Math.ceil(sorted.length / size))
  const safePage = Math.min(page, totalPages - 1)
  return {
    items: sorted.slice(safePage * size, safePage * size + size),
    page: safePage,
    size,
    totalItems: sorted.length,
    totalPages: sorted.length === 0 ? 0 : totalPages,
  }
}

/** Form values -> API payload for expenses and incomes. */
export function toTransactionPayload({ title, category, amount, date }) {
  return {
    title: title.trim(),
    category: category.trim(),
    amount: Number(amount),
    date,
  }
}
