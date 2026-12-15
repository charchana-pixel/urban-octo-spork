// Centralized extraction of user-facing messages from backend/Axios errors.
//
// Backend error shapes:
//   - ErrorResponse: { timestamp, status, error, message }
//   - Bean validation (400): { fieldName: "message", ... }

function isValidationMap(data) {
  return (
    data &&
    typeof data === 'object' &&
    !Array.isArray(data) &&
    typeof data.status === 'undefined' &&
    Object.values(data).every((v) => typeof v === 'string')
  )
}

export function getFieldErrors(error) {
  const data = error?.response?.data
  return error?.response?.status === 400 && isValidationMap(data) ? data : {}
}

export function getErrorMessage(error, fallback = 'Something went wrong. Please try again.') {
  if (!error) return fallback

  if (error.code === 'ECONNABORTED') {
    return 'The server took too long to respond. Please try again.'
  }

  if (!error.response) {
    return 'Cannot reach the server. Check that the backend is running and try again.'
  }

  const { status, data } = error.response

  if (data && typeof data.message === 'string' && data.message) return data.message

  if (isValidationMap(data)) {
    const messages = Object.values(data)
    if (messages.length > 0) return messages.join(' ')
  }

  if (status === 401) return 'Your session has expired. Please sign in again.'
  if (status === 403) return 'You do not have permission to do that.'
  if (status === 404) return 'The requested record was not found.'
  if (status >= 500) return 'The server ran into a problem. Please try again later.'

  return fallback
}
