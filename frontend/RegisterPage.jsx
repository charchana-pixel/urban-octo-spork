import { useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import AuthLayout from '../layouts/AuthLayout'
import Button from '../components/ui/Button'
import { TextField } from '../components/ui/Fields'
import { InlineAlert } from '../components/ui/Feedback'
import { useAuth } from '../context/AuthContext'
import { useToast } from '../context/ToastContext'
import { getErrorMessage, getFieldErrors } from '../utils/errors'
import { validateCredentials } from '../utils/validation'

export default function RegisterPage() {
  const { register, login, isAuthenticated } = useAuth()
  const toast = useToast()
  const navigate = useNavigate()

  const [values, setValues] = useState({ username: '', password: '', confirm: '' })
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState(null)
  const [submitting, setSubmitting] = useState(false)

  if (isAuthenticated) return <Navigate to="/" replace />

  const update = (field) => (event) => {
    setValues((current) => ({ ...current, [field]: event.target.value }))
    setErrors((current) => ({ ...current, [field]: undefined }))
  }

  async function handleSubmit(event) {
    event.preventDefault()
    const found = validateCredentials(values, { strict: true })
    if (!found.password && values.password !== values.confirm) {
      found.confirm = 'Passwords do not match'
    }
    setErrors(found)
    if (Object.keys(found).length > 0) return

    setSubmitting(true)
    setFormError(null)
    try {
      await register(values.username, values.password)
    } catch (error) {
      setErrors(getFieldErrors(error))
      setFormError(getErrorMessage(error, 'Unable to create the account.'))
      setSubmitting(false)
      return
    }

    // Account created: sign in straight away
    try {
      await login(values.username, values.password)
      toast.success('Account created. Welcome to FinTrack!')
      navigate('/', { replace: true })
    } catch {
      toast.success('Account created. Please sign in.')
      navigate('/login', { replace: true })
    }
  }

  return (
    <AuthLayout
      title="Create your account"
      subtitle="Start tracking your finances in minutes."
      footer={
        <>
          Already have an account?{' '}
          <Link to="/login" className="font-medium text-emerald-700 hover:underline">
            Sign in
          </Link>
        </>
      }
    >
      <form onSubmit={handleSubmit} noValidate className="space-y-4">
        {formError && <InlineAlert tone="danger">{formError}</InlineAlert>}

        <TextField
          label="Username"
          value={values.username}
          onChange={update('username')}
          error={errors.username}
          hint="3–50 characters: letters, digits, '.', '_' or '-'"
          autoComplete="username"
          autoFocus
        />
        <TextField
          label="Password"
          type="password"
          value={values.password}
          onChange={update('password')}
          error={errors.password}
          hint="8–72 characters with at least one letter and one digit"
          autoComplete="new-password"
        />
        <TextField
          label="Confirm password"
          type="password"
          value={values.confirm}
          onChange={update('confirm')}
          error={errors.confirm}
          autoComplete="new-password"
        />
        <Button type="submit" loading={submitting} className="w-full">
          Create account
        </Button>
      </form>
    </AuthLayout>
  )
}
