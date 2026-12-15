import { Wallet } from 'lucide-react'

export default function AuthLayout({ title, subtitle, children, footer }) {
  return (
    <div className="flex min-h-screen flex-col items-center justify-center px-4 py-10">
      <div className="mb-6 flex items-center gap-2.5">
        <span className="rounded-lg bg-emerald-600 p-2 text-white">
          <Wallet className="h-6 w-6" aria-hidden="true" />
        </span>
        <span className="text-2xl font-semibold tracking-tight text-slate-900">FinTrack</span>
      </div>

      <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
        <h1 className="text-xl font-semibold text-slate-900">{title}</h1>
        <p className="mt-1 text-sm text-slate-500">{subtitle}</p>
        <div className="mt-6">{children}</div>
      </div>

      <p className="mt-6 text-sm text-slate-600">{footer}</p>
    </div>
  )
}
