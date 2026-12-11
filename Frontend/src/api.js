export const MAX_INPUT_LENGTH = 3000

const ANALYZE_ENDPOINT = '/api/analyze'
const RATE_LIMIT_STATUS = 429

export async function analyzeClientRequest(text) {
  let response
  try {
    response = await fetch(ANALYZE_ENDPOINT, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ text }),
    })
  } catch {
    throw new Error('Could not reach the ScopeClear server. Make sure the backend is running on port 9090.')
  }

  if (!response.ok) {
    const message = await extractErrorMessage(response)
    throw new Error(message)
  }

  try {
    return await response.json()
  } catch {
    throw new Error('Received an unexpected response from the ScopeClear server.')
  }
}

async function extractErrorMessage(response) {
  if (response.status === RATE_LIMIT_STATUS) {
    return 'Rate limit reached (10 requests per minute). Please wait a moment before trying again.'
  }

  try {
    const data = await response.json()
    if (typeof data?.message === 'string' && data.message.trim()) {
      return data.message
    }
    if (typeof data?.error === 'string' && data.error.trim()) {
      return data.error
    }
  } catch {
    // Non-JSON error body; fall back to status message below.
  }

  return `Request failed (${response.status}).`
}
