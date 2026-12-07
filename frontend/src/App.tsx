import { useCallback, useEffect, useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import { api, messageFrom } from './api'
import type { Settings, Tool } from './api'

type Resource<T> =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'ready'; value: T }

function useResource<T>(load: (signal: AbortSignal) => Promise<T>) {
  const [state, setState] = useState<Resource<T>>({ status: 'loading' })
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    void load(controller.signal)
      .then(value => {
        if (!controller.signal.aborted) setState({ status: 'ready', value })
      })
      .catch(error => {
        if (!controller.signal.aborted) setState({ status: 'error', message: messageFrom(error) })
      })
    return () => controller.abort()
  }, [load, attempt])

  function retry() {
    setState({ status: 'loading' })
    setAttempt(value => value + 1)
  }

  return { state, retry }
}

function PageLoading({ error, retry }: { error?: string; retry: () => void }) {
  return error ? (
    <div role="alert" className="feedback">
      <p>{error}</p>
      <button type="button" className="secondary" onClick={retry}>다시 불러오기</button>
    </div>
  ) : <p role="status" className="muted">불러오는 중이에요…</p>
}

function ToolPicker({
  tools, selected, onChange, disabled,
}: {
  tools: Tool[]
  selected: number[]
  onChange: (value: number[]) => void
  disabled: boolean
}) {
  return (
    <fieldset disabled={disabled} className="tool-picker">
      <legend>받아볼 도구</legend>
      <p className="field-hint">한 개 이상 선택해 주세요.</p>
      <div className="tool-grid">
        {tools.map(tool => (
          <label className="tool-option" key={tool.id}>
            <input
              type="checkbox"
              checked={selected.includes(tool.id)}
              onChange={event => onChange(event.target.checked
                ? [...selected, tool.id]
                : selected.filter(id => id !== tool.id))}
            />
            <span>{tool.displayName}</span>
          </label>
        ))}
      </div>
    </fieldset>
  )
}

function Success({ title, children, link }: { title: string; children: ReactNode; link?: boolean }) {
  const Heading = link ? 'h1' : 'h2'
  return (
    <div className="success" role="status">
      <span className="success-icon" aria-hidden="true">✓</span>
      <Heading>{title}</Heading>
      <p>{children}</p>
      {link && <a className="secondary button-link" href="/">홈으로</a>}
    </div>
  )
}

function Subscribe() {
  const { state: tools, retry } = useResource(api.tools)
  const [email, setEmail] = useState('')
  const [selected, setSelected] = useState<number[]>([])
  const [submitting, setSubmitting] = useState(false)
  const [confirmed, setConfirmed] = useState(false)
  const [error, setError] = useState('')

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (selected.length === 0) {
      setError('받아볼 도구를 한 개 이상 선택해 주세요.')
      return
    }
    setError('')
    setSubmitting(true)
    try {
      await api.subscribe(email.trim(), selected)
      setConfirmed(true)
    } catch (failure) {
      setError(messageFrom(failure))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <main className="landing">
      <section className="intro" aria-labelledby="pitch">
        <p className="eyebrow">AI 업데이트 뉴스레터</p>
        <h1 id="pitch">볼 게 너무 많아서,<br />대신 보고<br />정리해 드립니다<span>.</span></h1>
        <p className="intro-description">매일 쓰는 AI 도구의 공식 변경 이력을 모아, 실제로 달라진 내용을 한국어로 전해 드려요.</p>
        <p className="delivery-note">선택한 도구에 새 업데이트가 있는 날에만 보내요.</p>
      </section>

      <section className="panel signup-panel" aria-label="업데이트 구독">
        {confirmed ? (
          <Success title="인증 메일을 보냈어요">
            <strong>{email.trim()}</strong>의 받은편지함에서 인증 링크를 열어 구독을 완료해 주세요.
          </Success>
        ) : (
          <>
            <h2>업데이트 구독하기</h2>
            {tools.status === 'ready' && tools.value.length > 0 ? (
              <form className="form" onSubmit={submit}>
                <ToolPicker tools={tools.value} selected={selected} onChange={setSelected} disabled={submitting} />
                <label className="email-field">
                  <span>이메일 주소</span>
                  <input required type="email" name="email" autoComplete="email"
                    placeholder="email@example.com" maxLength={255} value={email} disabled={submitting}
                    onChange={event => setEmail(event.target.value)} />
                </label>
                {error && <p className="error" role="alert">{error}</p>}
                <button type="submit" className="primary" disabled={submitting}>
                  {submitting ? '신청 중…' : '인증 메일 받기'}
                </button>
                <p className="field-hint">이메일 인증을 완료하면 구독이 시작돼요.</p>
              </form>
            ) : tools.status === 'ready' ? (
              <PageLoading error="지금 구독할 수 있는 도구가 없어요." retry={retry} />
            ) : <PageLoading error={tools.status === 'error' ? tools.message : undefined} retry={retry} />}
          </>
        )}
      </section>
    </main>
  )
}

function TokenAction({ token, action }: { token: string; action: 'verify' | 'unsubscribe' }) {
  const [busy, setBusy] = useState(false)
  const [completed, setCompleted] = useState(false)
  const [error, setError] = useState('')
  const verifying = action === 'verify'

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      await api[action](token)
      setCompleted(true)
    } catch (failure) {
      setError(messageFrom(failure))
    } finally {
      setBusy(false)
    }
  }

  return (
    <main className="centered">
      <section className="panel action-panel" aria-label={verifying ? '이메일 인증' : '수신거부'}>
        {completed ? (
          <Success link title={verifying ? '구독이 완료됐어요' : '수신거부가 완료됐어요'}>
            {verifying ? '선택한 도구에 새 업데이트가 나오면 이메일로 보내드릴게요.' : '이 주소로 업데이트 메일을 보내지 않아요.'}
          </Success>
        ) : (
          <>
            <h1>{verifying ? '이메일 인증' : '수신거부'}</h1>
            <p className="muted">
              {verifying ? '이메일을 인증하고 선택한 도구의 업데이트를 받아보세요.' : '수신거부하면 볼게많아의 업데이트 메일 발송이 중단돼요.'}
            </p>
            <form className="form" onSubmit={submit}>
              {error && <p className="error" role="alert">{error}</p>}
              <button type="submit" className={verifying ? 'primary' : 'danger'} disabled={busy}>
                {busy ? '처리 중…' : verifying ? '구독 인증하기' : '수신거부하기'}
              </button>
              {verifying && error && <a className="text-link" href="/">다시 구독 신청하기</a>}
            </form>
          </>
        )}
      </section>
    </main>
  )
}

function Manage({ token }: { token: string }) {
  const load = useCallback(
    (signal: AbortSignal) => Promise.all([api.settings(token, signal), api.tools(signal)]),
    [token],
  )
  const { state, retry } = useResource(load)

  return (
    <main className="centered">
      <section className="panel action-panel">
        <h1>구독 설정</h1>
        {state.status === 'ready' ? (
          <ManageForm settings={state.value[0]} tools={state.value[1]} token={token} />
        ) : <PageLoading error={state.status === 'error' ? state.message : undefined} retry={retry} />}
      </section>
    </main>
  )
}

function ManageForm({ settings, tools, token }: { settings: Settings; tools: Tool[]; token: string }) {
  const [selected, setSelected] = useState(() => settings.toolIds.filter(id => tools.some(tool => tool.id === id)))
  const [saving, setSaving] = useState(false)
  const [saved, setSaved] = useState(false)
  const [error, setError] = useState('')

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (selected.length === 0) {
      setError('받아볼 도구를 한 개 이상 선택해 주세요.')
      return
    }
    setSaving(true)
    setError('')
    setSaved(false)
    try {
      await api.update(token, selected)
      setSaved(true)
    } catch (failure) {
      setError(messageFrom(failure))
    } finally {
      setSaving(false)
    }
  }

  if (settings.status === 'UNSUBSCRIBED') {
    return (
      <div className="feedback">
        <p>{settings.email}은 수신거부 상태예요.</p>
        <a className="primary button-link" href="/">다시 구독 신청하기</a>
      </div>
    )
  }

  return (
    <>
      <p className="muted account">{settings.email}</p>
      {settings.status === 'PENDING' && <p className="field-hint">구독을 시작하려면 먼저 이메일을 인증해 주세요.</p>}
      <form className="form" onSubmit={submit}>
        <ToolPicker tools={tools} selected={selected} onChange={ids => {
          setSelected(ids)
          setSaved(false)
        }} disabled={saving} />
        {tools.length === 0 && <p className="field-hint">지금 선택할 수 있는 도구가 없어요.</p>}
        {error && <p role="alert" className="error">{error}</p>}
        {saved && <p role="status" className="saved">구독 설정을 저장했어요.</p>}
        <button type="submit" className="primary" disabled={saving || tools.length === 0}>
          {saving ? '저장 중…' : '구독 설정 저장'}
        </button>
      </form>
      <a className="text-link" href={`/unsubscribe?${new URLSearchParams({ token })}`}>수신거부</a>
    </>
  )
}

function MissingPage({ tokenRequired }: { tokenRequired: boolean }) {
  return (
    <main className="centered">
      <section className="panel action-panel">
        <h1>{tokenRequired ? '메일의 링크를 열어 주세요' : '페이지를 찾을 수 없어요'}</h1>
        <p className="muted">
          {tokenRequired ? '받은 메일에서 인증, 구독 설정 또는 수신거부 링크를 다시 열어 주세요.' : '주소를 확인하거나 홈으로 돌아가 주세요.'}
        </p>
        <a className="secondary button-link" href="/">홈으로</a>
      </section>
    </main>
  )
}

export function App() {
  const path = window.location.pathname.replace(/\/+$/, '')
  const token = new URLSearchParams(window.location.search).get('token')
  const tokenPage = path === '/verify' || path === '/manage' || path === '/unsubscribe'
  let page = <MissingPage tokenRequired={tokenPage} />

  if (!path) {
    page = <Subscribe />
  } else if (token && path === '/verify') {
    page = <TokenAction token={token} action="verify" />
  } else if (token && path === '/unsubscribe') {
    page = <TokenAction token={token} action="unsubscribe" />
  } else if (token && path === '/manage') {
    page = <Manage token={token} />
  }

  return (
    <>
      <header className="site-header">
        <a href="/" className="wordmark" aria-label="볼게많아 홈">볼게많아<span>.</span></a>
      </header>
      {page}
    </>
  )
}
