import { useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import AuthLayout from '../layouts/AuthLayout'
import Button from '../components/ui/Button'
import { TextField } from '../components/ui/Fields'
import { InlineAlert } from '../components/ui/Feedback'
import { useAuth } from '../context/AuthContext'
import { getErrorMessage, getFieldErrors } from '../utils/errors'
import { validateCredentials } from '../utils/validation'

export default function LoginPage() {
  const { login, isAuthenticated, notice, clearNotice } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const redirectTo = location.state?.from ?? '/'

  const [values, setValues] = useState({ username: '', password: '' })
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState(null)
  const [submitting, setSubmitting] = useState(false)

  if (isAuthenticated) return <Navigate to={redirectTo} replace />

  const update = (field) => (event) => {
    setValues((current) => ({ ...current, [field]: event.target.value }))
    setErrors((current) => ({ ...current, [field]: undefined }))
  }

  async function handleSubmit(event) {
    event.preventDefault()
    const found = validateCredentials(values, { strict: false })
    setErrors(found)
    if (Object.keys(found).length > 0) return

    setSubmitting(true)
    setFormError(null)
    clearNotice()
    try {
      await login(values.username, values.password)
      navigate(redirectTo, { replace: true })
    } catch (error) {
      setErrors(getFieldErrors(error))
      setFormError(getErrorMessage(error, 'Unable to sign in. Please try again.'))
      setSubmitting(false)
    }
  }

  return (
    <AuthLayout
      title="Welcome back"
      subtitle="Sign in to manage your income, expenses and budgets."
      footer={
        <>
          New to FinTrack?{' '}
          <Link to="/register" className="font-medium text-emerald-700 hover:underline">
            Create an account
          </Link>
        </>
      }
    >
      <form onSubmit={handleSubmit} noValidate className="space-y-4">
        {notice && <InlineAlert tone="warning">{notice}</InlineAlert>}
        {formError && <InlineAlert tone="danger">{formError}</InlineAlert>}

        <TextField
          label="Username"
          value={values.username}
          onChange={update('username')}
          error={errors.username}
          autoComplete="username"
          autoFocus
        />
        <TextField
          label="Password"
          type="password"
          value={values.password}
          onChange={update('password')}
          error={errors.password}
          autoComplete="current-password"
        />
        <Button type="submit" loading={submitting} className="w-full">
          Sign in
        </Button>
      </form>
    </AuthLayout>
  )
}
