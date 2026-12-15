/**
 * Responsive table: a regular table from `md` up and a stacked card list on small screens.
 * columns: [{ key, header, render?(row), align?: 'right', primary?: boolean, hideOnCard?: boolean }]
 */
export default function DataTable({ columns, rows, rowKey, caption, actions }) {
  const cell = (column, row) => (column.render ? column.render(row) : row[column.key])

  return (
    <>
      <div className="hidden overflow-x-auto md:block">
        <table className="min-w-full text-sm">
          <caption className="sr-only">{caption}</caption>
          <thead>
            <tr className="border-b border-slate-100 bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
              {columns.map((column) => (
                <th
                  key={column.key}
                  scope="col"
                  className={`px-5 py-3 font-medium ${column.align === 'right' ? 'text-right' : ''}`}
                >
                  {column.header}
                </th>
              ))}
              {actions && (
                <th scope="col" className="px-5 py-3 text-right font-medium">
                  <span className="sr-only">Actions</span>
                </th>
              )}
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {rows.map((row) => (
              <tr key={rowKey(row)} className="hover:bg-slate-50/60">
                {columns.map((column) => (
                  <td
                    key={column.key}
                    className={`px-5 py-3 ${column.align === 'right' ? 'text-right tabular-nums' : ''} ${
                      column.primary ? 'font-medium text-slate-900' : 'text-slate-600'
                    }`}
                  >
                    {cell(column, row)}
                  </td>
                ))}
                {actions && (
                  <td className="px-5 py-3">
                    <div className="flex justify-end gap-1">{actions(row)}</div>
                  </td>
                )}
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <ul className="divide-y divide-slate-100 md:hidden">
        {rows.map((row) => (
          <li key={rowKey(row)} className="space-y-2 px-4 py-3">
            {columns
              .filter((column) => !column.hideOnCard)
              .map((column) => (
                <div key={column.key} className="flex items-center justify-between gap-4 text-sm">
                  <span className="text-slate-500">{column.header}</span>
                  <span
                    className={`text-right ${column.primary ? 'font-medium text-slate-900' : 'text-slate-700'}`}
                  >
                    {cell(column, row)}
                  </span>
                </div>
              ))}
            {actions && <div className="flex justify-end gap-1 pt-1">{actions(row)}</div>}
          </li>
        ))}
      </ul>
    </>
  )
}
