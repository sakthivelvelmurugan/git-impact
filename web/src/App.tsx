import { useEffect, useRef, useState } from 'react'
import {
  ArrowRight, Check, ChevronDown, ChevronLeft, ChevronRight, Coffee, FileCode2, FileText,
  Files, FolderGit2, FolderOpen, GitCommitHorizontal, History, Info, Network, Plus,
  RefreshCw, Search, TestTubeDiagonal, X
} from 'lucide-react'
import { api, dateLabel, errorText } from './api'
import type { Commit, HistoryRow, Report, Snapshot, Suggestion } from './api'

function FileIcon({ path }: { path: string }) {
  if (/Test\.java$|\.spec\.|\.test\./i.test(path)) return <TestTubeDiagonal className="purple" />
  if (path.endsWith('.java')) return <Coffee className="orange" />
  if (path.endsWith('.md')) return <FileText className="blue" />
  return <FileCode2 />
}

function CommitLine({ commit }: { commit: Commit }) {
  return <span className="commit-line">
    <GitCommitHorizontal />
    <code title={commit.id}>{commit.id.slice(0, 7)}</code>
    <span>{commit.subject || 'Untitled commit'}</span>
    <time dateTime={commit.committedAt}>{dateLabel(commit.committedAt)}</time>
  </span>
}

function Recommendation({ item, expanded }: { item: Suggestion; expanded: boolean }) {
  const percent = Math.round(item.together / item.observations * 100)
  return <details className="recommendation" open={expanded}>
    <summary>
      <span className={'meter' + (item.likelyTest ? ' teal' : '')}>
        <svg viewBox="0 0 44 44" aria-hidden="true">
          <circle cx="22" cy="22" r="19" />
          <circle cx="22" cy="22" r="19" pathLength={100} strokeDasharray={percent + ' 100'} />
        </svg>
        {percent}%
      </span>
      <span className="suggestion-copy">
        <span className="filename">{item.path}{item.likelyTest && <span className="test-label">Test</span>}</span>
        <span>Changed with <strong>{item.triggeredBy}</strong> in <strong>{item.together} of {item.observations}</strong> commits</span>
      </span>
      <ChevronDown className="chevron" />
    </summary>
    <div className="evidence">
      <h3>Supporting commits</h3>
      {item.evidence.map(c => <CommitLine commit={c} key={c.id} />)}
    </div>
  </details>
}

function FilePicker({ selected, change, analyze, busy, snapshot }: {
  selected: string[]; change: (paths: string[]) => void; analyze: () => void; busy: boolean; snapshot: Snapshot
}) {
  const [filter, setFilter] = useState('')
  const [paths, setPaths] = useState<string[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    const timer = setTimeout(async () => {
      try {
        const rows = await api<{path: string}[]>('files?q=' + encodeURIComponent(filter), undefined, controller.signal)
        setPaths(rows.map(row => row.path))
        setError('')
      } catch (err) {
        if (!controller.signal.aborted) setError(errorText(err))
      } finally {
        if (!controller.signal.aborted) setLoading(false)
      }
    }, filter ? 150 : 0)
    return () => { clearTimeout(timer); controller.abort() }
  }, [filter, snapshot])

  const toggle = (path: string) => change(selected.includes(path)
    ? selected.filter(p => p !== path) : [...selected, path])
  return <section className="panel picker">
    <div className="section-head">
      <h2>Changed files</h2>
      <button type="button" className="link" onClick={() => change([])} disabled={busy || !selected.length}>Clear</button>
    </div>
    <div className="search">
      <Search />
      <input type="search" aria-label="Filter files" placeholder="Search files…" value={filter}
             onChange={e => setFilter(e.target.value)} />
    </div>
    <div className="file-list" aria-label="Repository files" role="group" aria-busy={loading}>
      {loading ? <p role="status">Loading files…</p> : error ? <p role="alert">{error}</p>
        : paths.length === 0 ? <p>No files match this search.</p> : paths.map(path =>
          <button key={path} aria-pressed={selected.includes(path)} title={path} disabled={busy}
                  className="file" onClick={() => toggle(path)}>
            <span className="check">{selected.includes(path) && <Check />}</span>
            <FileIcon path={path} /><span>{path}</span>
          </button>)}
      {paths.length === 200 && <p>Showing the first 200 results. Try a narrower search.</p>}
    </div>
    {selected.filter(p => !paths.includes(p)).map(path =>
      <button disabled={busy} key={path} className="chip" onClick={() => toggle(path)}>{path}<X /></button>)}
    <div className="picker-action">
      <span aria-live="polite">{selected.length} of {snapshot.files} selected</span>
      <button className="primary" disabled={busy || !selected.length} onClick={analyze}>
        {busy ? 'Working…' : 'Analyze impact'} <ArrowRight />
      </button>
    </div>
  </section>
}

function CommitHistory({ count, inspect, preview = false }: {
  count: number; inspect: () => void; preview?: boolean
}) {
  const [offset, setOffset] = useState(0)
  const [rows, setRows] = useState<HistoryRow[]>([])
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const limit = preview ? 3 : 10
  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    api<HistoryRow[]>('commits?limit=' + limit + '&offset=' + offset, undefined, controller.signal)
      .then(data => { setRows(data); setError('') })
      .catch(err => { if (!controller.signal.aborted) setError(errorText(err)) })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [offset, limit])
  return <section className="panel history">
    <div className="section-head">
      <h2>{preview ? 'Recent commits' : 'Indexed commits'}</h2>
      {preview && <button className="link" onClick={inspect}>View history <ArrowRight /></button>}
    </div>
    {loading ? <p>Loading history…</p> : error ? <p role="alert">{error}</p> :
      rows.length === 0 ? <p>No eligible commits in this snapshot.</p> :
        rows.map(c => <details key={c.id}>
          <summary><CommitLine commit={c} /><span className="file-count">{c.paths.length} {c.paths.length === 1 ? 'file' : 'files'}</span><ChevronDown className="chevron" /></summary>
          <ul>{c.paths.map(path => <li key={path}><FileIcon path={path} />{path}</li>)}</ul>
        </details>)}
    {!preview && count > limit && <div className="pager">
      <button className="secondary" aria-label="Previous page" disabled={offset === 0} onClick={() => setOffset(offset - limit)}><ChevronLeft /></button>
      {offset + 1}–{Math.min(offset + limit, count)} of {count}
      <button className="secondary" aria-label="Next page" disabled={offset + limit >= count} onClick={() => setOffset(offset + limit)}><ChevronRight /></button>
    </div>}
  </section>
}

function ImportDialog({ initial, onImport, close }: {
  initial: string; onImport: (path: string) => Promise<void>; close: () => void
}) {
  const dialog = useRef<HTMLDialogElement>(null)
  const [path, setPath] = useState(initial)
  const [repos, setRepos] = useState<string[]>([])
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  function dismiss() {
    // Let the native dialog restore focus to its opener before React removes it.
    dialog.current?.close()
    close()
  }
  useEffect(() => {
    const el = dialog.current!
    el.showModal()
    api<string[]>('repositories').then(setRepos).catch(err => setError(errorText(err)))
    return () => el.close()
  }, [])
  return <dialog ref={dialog} aria-labelledby="import-title" onCancel={e => { e.preventDefault(); if (!loading) dismiss() }}>
    <div className="section-head"><h2 id="import-title">Import repository</h2>
      <button className="icon" aria-label="Close dialog" disabled={loading} onClick={dismiss}><X /></button>
    </div>
    <form onSubmit={async e => {
      e.preventDefault()
      setError('')
      setLoading(true)
      try { await onImport(path.trim()); dismiss() }
      catch (err) { setError(errorText(err)); setLoading(false) }
    }}>
      <p>Choose a checkout under the configured import root. Importing replaces the current snapshot.</p>
      {repos.length > 0 && <div className="repo-options">{repos.map(repo =>
        <button type="button" key={repo} className="secondary" disabled={loading} aria-pressed={path === repo}
                onClick={() => setPath(repo)}><FolderGit2 />{repo}</button>)}</div>}
      <label htmlFor="path">Repository directory</label>
      <input id="path" value={path} disabled={loading} onChange={e => setPath(e.target.value)} placeholder="e.g. demo" />
      {error && <p role="alert">{error}</p>}
      <button className="primary" disabled={loading || !path.trim()}>{loading ? 'Importing…' : 'Import snapshot'}<ArrowRight /></button>
    </form>
  </dialog>
}

const emptyReports: Record<string, string> = {
  NO_HISTORY: 'No eligible commits in this repository yet.',
  INSUFFICIENT_HISTORY: 'The selected files need at least two historical changes to suggest a companion.',
  NO_MATCHES: 'No other file meets the two-commit minimum for this selection.'
}

export default function App() {
  const [snapshot, setSnapshot] = useState<Snapshot>()
  const [selected, setSelected] = useState<string[]>([])
  const [report, setReport] = useState<Report>()
  const [history, setHistory] = useState(false)
  const [dialog, setDialog] = useState(false)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(true)
  const [notice, setNotice] = useState('')
  const repo = snapshot?.meta.repository
  const revision = snapshot?.meta.revision

  async function load(signal?: AbortSignal) {
    const current = await api<Snapshot>('snapshot', undefined, signal)
    const paths = current.meta.revision === '7a03d6ef00a316e870d42a6caf102a190abb29f2' ? ['UserController.java'] : []
    setSnapshot(current)
    setSelected(paths)
    setReport(undefined)
    if (paths.length) setReport(await api<Report>('impact', { paths }, signal))
  }

  useEffect(() => {
    const controller = new AbortController()
    load(controller.signal)
      .catch(err => { if (!controller.signal.aborted) setError(errorText(err)) })
      .finally(() => { if (!controller.signal.aborted) setBusy(false) })
    return () => controller.abort()
  }, [])

  async function importRepo(path: string, showReport = true) {
    setBusy(true)
    setNotice('')
    setError('')
    try {
      await api('import', { path })
      await load()
      // Refresh can finish after the user has moved to a different view.
      if (showReport) setHistory(false)
      setNotice('Snapshot updated.')
    } finally { setBusy(false) }
  }

  async function analyze() {
    setBusy(true)
    setError('')
    setNotice('')
    try { setReport(await api<Report>('impact', { paths: selected })) }
    catch (err) { setError(errorText(err)) }
    finally { setBusy(false) }
  }

  function navigate(toHistory: boolean) {
    setHistory(toHistory)
    setNotice('')
    window.scrollTo(0, 0)
  }

  return <>
    <header><div className="wrap topbar">
      <div className="brand"><img src="/gitimpact.svg" alt="" />GitImpact</div>
      <nav aria-label="Workspace">
        <button aria-current={!history ? 'page' : undefined} onClick={() => navigate(false)}><Network />Impact report</button>
        <button aria-current={history ? 'page' : undefined} onClick={() => navigate(true)}><History />Commit history</button>
      </nav>
      <button className="secondary import" onClick={() => setDialog(true)} disabled={busy}><Plus />Import repository</button>
    </div></header>

    <main className="wrap">
      <div className="title-row">
        <div><h1>{history ? 'Commit history' : 'Change impact'}</h1>
          <p>{history ? 'Browse the commits behind this snapshot.' : 'Select changed files to find related code and tests worth reviewing.'}</p>
        </div>
        {repo && <button className="secondary refresh" disabled={busy}
          onClick={() => importRepo(repo, false).catch(err => setError(errorText(err)))}><RefreshCw />Refresh</button>}
      </div>
      {error && <p role="alert">{error}</p>}
      {snapshot && repo ? <>
        <div className="repo-bar">
          <strong><FolderGit2 />{repo}</strong>
          <code title={revision}><GitCommitHorizontal />{revision?.slice(0, 8)}</code>
          <span><History />{snapshot.commits} commits</span><span><Files />{snapshot.files} files</span>
          <span className="status" role="status">{notice || 'Indexed'}</span>
        </div>
        {!history && <div className="workspace">
          <FilePicker key={revision} selected={selected} snapshot={snapshot} busy={busy} analyze={analyze}
            change={paths => { setSelected(paths); setReport(undefined); setNotice(''); setError('') }} />
          <section className="panel results" aria-live="polite">
            <div className="section-head"><h2>Suggested files {report && <span className="count">{report.suggestions.length}</span>}</h2>
              <span className="legend">Co-change rate</span>
            </div>
            {report?.suggestions.length ? report.suggestions.map((item, i) =>
              <Recommendation key={item.path} item={item} expanded={i === 0} />)
              : <div className="empty"><Network />
                <h2>{report ? 'No suggestions' : selected.length ? 'Ready to analyze' : 'Choose changed files'}</h2>
                <p>{report ? emptyReports[report.outcome] ?? 'No matching history.' :
                  selected.length ? 'Run the analysis to see related files and supporting commits.' :
                    'Select one or more files to see which paths changed together.'}</p>
              </div>}
            <aside><Info />Suggestions reflect past co-changes and may not be necessary for this change.</aside>
          </section>
        </div>}
        <CommitHistory key={String(history) + revision + snapshot.meta.imported_at}
          count={snapshot.commits} preview={!history} inspect={() => navigate(true)} />
      </> : <section className="panel empty">
        <FolderOpen />
        <h2>{busy ? 'Loading workspace…' : error ? 'Workspace unavailable' : 'Import your first checkout'}</h2>
        {!busy && <button className="primary" onClick={() => error ? window.location.reload() : setDialog(true)}>
          {error ? 'Retry connection' : 'Choose repository'}</button>}
      </section>}
    </main>
    {dialog && <ImportDialog initial={repo ?? ''} onImport={importRepo} close={() => setDialog(false)} />}
  </>
}
