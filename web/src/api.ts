export type Snapshot = {
  meta: { repository?: string; revision?: string; imported_at?: string }
  commits: number
  files: number
}

export type Commit = { id: string; subject: string; committedAt: string }
export type HistoryRow = Commit & { paths: string[] }
export type Suggestion = {
  path: string
  triggeredBy: string
  together: number
  observations: number
  likelyTest: boolean
  evidence: Commit[]
}
export type Report = { outcome: string; suggestions: Suggestion[] }

export async function api<T>(route: string, body?: unknown, signal?: AbortSignal): Promise<T> {
  const response = await fetch('/api/' + route, {
    signal,
    ...(body ? {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body)
    } : {})
  })
  if (!response.ok) {
    const problem = await response.json().catch(() => ({}))
    throw new Error(problem.error || 'Unable to contact the local server. Retry in a moment.')
  }
  return response.json()
}

export function errorText(error: unknown) {
  return error instanceof Error ? error.message : 'Unable to reach GitImpact.'
}

export function dateLabel(timestamp: string) {
  return new Intl.DateTimeFormat('en-US', {
    day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC'
  }).format(new Date(timestamp))
}
