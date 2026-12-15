import { CircleAlert, Inbox, LoaderCircle, RefreshCw, TriangleAlert } from 'lucide-react'
import Button from './Button'

export function LoadingState({ label = 'Loading…', className = '' }) {
  return (
    <div
      className={`flex items-center justify-center gap-2 py-12 text-sm text-slate-500 ${className}`}
      role="status"
      aria-live="polite"
    >
      <LoaderCircle className="h-5 w-5 animate-spin text-emerald-600" aria-hidden="true" />
      {label}
    </div>
  )
}

export function EmptyState({ title, description, action, icon: Icon = Inbox }) {
  return (
    <div className="flex flex-col items-center justify-center px-4 py-12 text-center">
      <div className="mb-3 rounded-full bg-slate-100 p-3">
        <Icon className="h-6 w-6 text-slate-400" aria-hidden="true" />
      </div>
      <p className="text-sm font-medium text-slate-900">{title}</p>
      {description && <p className="mt-1 max-w-sm text-sm text-slate-500">{description}</p>}
      {action && <div className="mt-4">{action}</div>}
    </div>
  )
}

export function ErrorState({ message, onRetry }) {
  return (
    <div className="flex flex-col items-center justify-center px-4 py-10 text-center" role="alert">
      <div className="mb-3 rounded-full bg-red-50 p-3">
        <CircleAlert className="h-6 w-6 text-red-500" aria-hidden="true" />
      </div>
      <p className="text-sm font-medium text-slate-900">We couldn&apos;t load this data</p>
      <p className="mt-1 max-w-md text-sm text-slate-500">{message}</p>
      {onRetry && (
        <Button variant="secondary" size="sm" icon={RefreshCw} onClick={onRetry} className="mt-4">
          Try again
        </Button>
      )}
    </div>
  )
}

const ALERT_TONES = {
  info: 'border-sky-200 bg-sky-50 text-sky-800',
  warning: 'border-amber-200 bg-amber-50 text-amber-900',
  danger: 'border-red-200 bg-red-50 text-red-800',
  success: 'border-emerald-200 bg-emerald-50 text-emerald-800',
}

export function InlineAlert({ tone = 'info', children, role }) {
  return (
    <div
      role={role ?? (tone === 'danger' || tone === 'warning' ? 'alert' : 'status')}
      className={`flex items-start gap-2 rounded-lg border px-3 py-2.5 text-sm ${ALERT_TONES[tone]}`}
    >
      <TriangleAlert className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
      <div>{children}</div>
    </div>
  )
}
