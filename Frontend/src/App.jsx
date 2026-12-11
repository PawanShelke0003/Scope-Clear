import { useEffect, useRef, useState } from 'react'
import { analyzeClientRequest, MAX_INPUT_LENGTH } from './api'
import './App.css'

const EXAMPLE_REQUEST = 'Build a modern website quickly.'
const TO_BE_CONFIRMED = 'To be confirmed'
const COPY_FEEDBACK_MS = 2000

const FIELD_LABELS = {
  DEADLINE: 'Deadline',
  PAGES: 'Pages',
  FEATURES: 'Features',
  CONTENT: 'Content',
  STYLE: 'Style',
  REVISIONS: 'Revisions',
  HOSTING: 'Hosting',
  DEFINITION_OF_DONE: 'Definition of Done',
  DELIVERABLE: 'Deliverable',
}

function formatField(field) {
  return FIELD_LABELS[field] ?? field
}

function parseBriefLines(brief) {
  if (!brief) {
    return []
  }
  return brief
    .split(/\r?\n/)
    .filter((line) => line.trim().length > 0)
    .map((line) => {
      const separatorIndex = line.indexOf(': ')
      if (separatorIndex === -1) {
        return { label: '', value: line }
      }
      return {
        label: line.slice(0, separatorIndex),
        value: line.slice(separatorIndex + 2),
      }
    })
}

export default function App() {
  const [text, setText] = useState('')
  const [result, setResult] = useState(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [copiedTarget, setCopiedTarget] = useState('')
  const copyTimerRef = useRef(null)

  useEffect(() => {
    return () => {
      if (copyTimerRef.current) {
        clearTimeout(copyTimerRef.current)
      }
    }
  }, [])

  const trimmedLength = text.trim().length
  const charCount = text.length
  const isOverLimit = charCount > MAX_INPUT_LENGTH
  const canSubmit = trimmedLength > 0 && !isOverLimit && !loading

  async function handleSubmit(event) {
    event.preventDefault()
    if (trimmedLength === 0) {
      setError('Please paste a client request before analyzing.')
      return
    }
    if (isOverLimit) {
      setError(`Client request must not exceed ${MAX_INPUT_LENGTH.toLocaleString()} characters.`)
      return
    }

    setLoading(true)
    setError('')
    try {
      const data = await analyzeClientRequest(text)
      setResult(data)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Something went wrong.')
    } finally {
      setLoading(false)
    }
  }

  function handleExample() {
    setText(EXAMPLE_REQUEST)
    setError('')
  }

  function handleClear() {
    setText('')
    setResult(null)
    setError('')
    setCopiedTarget('')
  }

  async function handleCopy(target, content) {
    if (!content) {
      return
    }
    try {
      await navigator.clipboard.writeText(content)
      setCopiedTarget(target)
      if (copyTimerRef.current) {
        clearTimeout(copyTimerRef.current)
      }
      copyTimerRef.current = setTimeout(() => setCopiedTarget(''), COPY_FEEDBACK_MS)
    } catch {
      setError('Clipboard access was blocked by your browser.')
    }
  }

  const items = result?.items ?? []
  const missing = result?.missing ?? []
  const questions = result?.questions ?? []
  const confirmedCount = items.filter((item) => item.label === 'CONFIRMED').length
  const unclearCount = items.filter((item) => item.label === 'UNCLEAR').length
  const briefRows = parseBriefLines(result?.brief)
  const formattedQuestions = questions.map((q, index) => `${index + 1}. ${q}`).join('\n')

  return (
    <div className="page">
      <header className="topbar">
        <div className="topbar-inner">
          <div className="brand">
            <span className="brand-mark" aria-hidden="true">SC</span>
            <div>
              <h1>ScopeClear</h1>
              <p className="tagline">Turn a vague client request into a clear project brief — zero assumptions.</p>
            </div>
          </div>
          <span className="principle-pill">Confirmed facts only</span>
        </div>
      </header>

      <main className="container">
        <section className="card input-card" aria-labelledby="input-heading">
          <div className="card-header">
            <h2 id="input-heading">Client Request</h2>
            <div className="input-actions-inline">
              <button type="button" className="btn-ghost" onClick={handleExample} disabled={loading}>
                Try example
              </button>
              {(text.length > 0 || result) && (
                <button type="button" className="btn-ghost" onClick={handleClear} disabled={loading}>
                  Clear
                </button>
              )}
            </div>
          </div>

          <form onSubmit={handleSubmit} noValidate>
            <label htmlFor="client-request" className="sr-only">
              Paste client request
            </label>
            <textarea
              id="client-request"
              className={`request-textarea ${isOverLimit ? 'is-invalid' : ''}`}
              rows={5}
              value={text}
              onChange={(e) => setText(e.target.value)}
              placeholder='Paste one client message here, e.g. "Build a modern website quickly."'
              aria-invalid={isOverLimit}
              disabled={loading}
            />

            <div className="form-footer">
              <span className={`char-counter ${isOverLimit ? 'is-over' : ''}`}>
                {charCount.toLocaleString()} / {MAX_INPUT_LENGTH.toLocaleString()} characters
              </span>
              <button type="submit" className="btn-primary" disabled={!canSubmit}>
                {loading ? 'Analyzing...' : 'Analyze Request'}
              </button>
            </div>
          </form>

          {error && (
            <div className="alert alert-error" role="alert">
              {error}
            </div>
          )}
        </section>

        <div className="sr-only" aria-live="polite">
          {loading ? 'Analyzing client request...' : result ? 'Analysis complete.' : ''}
        </div>

        {result && (
          <div className="results-region">
            {!result.aiOk && (
              <div className="alert alert-warning" role="status">
                <strong>AI extraction unavailable:</strong> Showing deterministic vague-term checks, missing fields, and follow-up questions without AI assumptions.
              </div>
            )}

            <section className="summary-strip" aria-label="Analysis summary">
              <div className="stat stat-confirmed">
                <span className="stat-value">{confirmedCount}</span>
                <span className="stat-label">Confirmed</span>
              </div>
              <div className="stat stat-unclear">
                <span className="stat-value">{unclearCount}</span>
                <span className="stat-label">Unclear</span>
              </div>
              <div className="stat stat-missing">
                <span className="stat-value">{missing.length}</span>
                <span className="stat-label">Missing</span>
              </div>
              <div className="stat stat-questions">
                <span className="stat-value">{questions.length}</span>
                <span className="stat-label">Questions</span>
              </div>
            </section>

            <div className="results-grid">
              <section className="card" aria-labelledby="items-heading">
                <div className="card-header">
                  <h2 id="items-heading">Extracted &amp; Missing Items</h2>
                </div>

                {items.length === 0 && missing.length === 0 ? (
                  <p className="empty-state">No extracted or missing items to display.</p>
                ) : (
                <ul className="item-list">
                  {items.map((item, index) => {
                    const badgeClass =
                      item.label === 'CONFIRMED'
                        ? 'badge-confirmed'
                        : item.label === 'UNCLEAR'
                          ? 'badge-unclear'
                          : 'badge-missing'
                    return (
                      <li key={`${item.field}-${item.quote}-${index}`} className="item-row">
                        <div className="item-meta">
                          <span className="item-field">{formatField(item.field)}</span>
                          <span className={`badge ${badgeClass}`}>{item.label}</span>
                        </div>
                        {item.quote && <blockquote className="item-quote">&ldquo;{item.quote}&rdquo;</blockquote>}
                      </li>
                    )
                  })}

                  {missing.map((field) => (
                    <li key={`missing-${field}`} className="item-row item-row-missing">
                      <div className="item-meta">
                        <span className="item-field">{formatField(field)}</span>
                        <span className="badge badge-missing">MISSING</span>
                      </div>
                      <p className="item-missing-note">Not mentioned in the client&apos;s request.</p>
                    </li>
                  ))}
                </ul>
                )}
              </section>

              <div className="right-column">
                <section className="card" aria-labelledby="brief-heading">
                  <div className="card-header">
                    <div>
                      <h2 id="brief-heading">Project Brief</h2>
                      <p className="card-subtitle">Built strictly from confirmed quotes only.</p>
                    </div>
                    {result.brief && (
                      <button
                        type="button"
                        className="btn-secondary"
                        onClick={() => handleCopy('brief', result.brief)}
                      >
                        {copiedTarget === 'brief' ? 'Copied!' : 'Copy Brief'}
                      </button>
                    )}
                  </div>

                  <dl className="brief-list">
                    {briefRows.map((row, index) => {
                      const isPending = row.value === TO_BE_CONFIRMED
                      return (
                        <div key={`${row.label}-${index}`} className="brief-row">
                          <dt className="brief-label">{row.label}</dt>
                          <dd className={`brief-value ${isPending ? 'is-pending' : 'is-confirmed'}`}>
                            {row.value}
                          </dd>
                        </div>
                      )
                    })}
                  </dl>
                </section>

                <section className="card" aria-labelledby="questions-heading">
                  <div className="card-header">
                    <div>
                      <h2 id="questions-heading">Questions for the Client</h2>
                      <p className="card-subtitle">Prioritised by scope risk (max 8).</p>
                    </div>
                    {questions.length > 0 && (
                      <button
                        type="button"
                        className="btn-secondary"
                        onClick={() => handleCopy('questions', formattedQuestions)}
                      >
                        {copiedTarget === 'questions' ? 'Copied!' : 'Copy Questions'}
                      </button>
                    )}
                  </div>

                  {questions.length === 0 ? (
                    <p className="empty-state">All checklist items are confirmed — no follow-up questions needed.</p>
                  ) : (
                    <ol className="question-list">
                      {questions.map((question, index) => (
                        <li key={index} className="question-item">
                          {question}
                        </li>
                      ))}
                    </ol>
                  )}
                </section>
              </div>
            </div>
          </div>
        )}
      </main>
    </div>
  )
}
