import { useCallback, useEffect, useId, useRef, useState } from 'react'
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

type Submission =
  | { status: 'idle' | 'submitting' | 'success' }
  | { status: 'error'; message: string }

function useSubmission() {
  const [state, setState] = useState<Submission>({ status: 'idle' })
  const busy = state.status === 'submitting'

  async function submit(request: () => Promise<void>) {
    if (busy) return
    setState({ status: 'submitting' })
    try {
      await request()
      setState({ status: 'success' })
    } catch (error) {
      setState({ status: 'error', message: messageFrom(error) })
    }
  }

  return {
    busy,
    succeeded: state.status === 'success',
    error: state.status === 'error' ? state.message : '',
    submit,
    reset: () => setState({ status: 'idle' }),
  }
}

function PageLoading({ error, retry }: { error?: string; retry: () => void }) {
  return error ? (
    <div className="load-feedback">
      <p role="alert">{error}</p>
      <button type="button" className="button button--secondary" onClick={retry}>다시 불러오기</button>
    </div>
  ) : (
    <p role="status" className="loading-message"><span className="spinner" aria-hidden="true" />불러오는 중이에요…</p>
  )
}

const toolLogos = new Map([
  ['codex', '/images/tools/codex.png'],
  ['claude-code', '/images/tools/claude-code.png'],
  ['claude-platform', '/images/tools/claude-platform.png'],
  ['gemini-cli', '/images/tools/gemini-cli.png'],
  ['gemini-api', '/images/tools/gemini-api.png'], // Google AI Studio icon from the Gemini API docs.
  ['antigravity', '/images/tools/antigravity.png'],
])

function ToolPicker({ tools, selected, onChange, disabled, invalid }: {
  tools: Tool[]
  selected: number[]
  onChange: (value: number[]) => void
  disabled: boolean
  invalid: boolean
}) {
  const errorId = useId()

  return (
    <fieldset disabled={disabled} className="tool-picker" aria-describedby={invalid ? errorId : undefined}>
      <legend>받아볼 도구</legend>
      <div className="tool-grid">
        {tools.map(tool => {
          const logo = toolLogos.get(tool.slug)

          return (
            <label className="tool-option" key={tool.id}>
              <span className="tool-mark" aria-hidden="true">
                {logo && <img src={logo} alt="" width={28} height={28} />}
              </span>
              <span className="tool-name">{tool.displayName}</span>
              <input
                type="checkbox"
                checked={selected.includes(tool.id)}
                aria-invalid={invalid || undefined}
                aria-describedby={invalid ? errorId : undefined}
                onChange={event => onChange(event.target.checked
                  ? [...selected, tool.id]
                  : selected.filter(id => id !== tool.id))}
              />
            </label>
          )
        })}
      </div>
      {invalid && <p className="field-error" id={errorId} role="alert">받아볼 도구를 한 개 이상 선택해 주세요.</p>}
    </fieldset>
  )
}

function NewsletterArt({ className }: { className: string }) {
  return <img className={className} src="/images/newsletter-envelope.avif" alt="" width={1120} height={488} />
}

function Success({ title, children, home }: { title: string; children: ReactNode; home?: boolean }) {
  const titleRef = useRef<HTMLHeadingElement>(null)
  const Heading = home ? 'h1' : 'h2'

  useEffect(() => titleRef.current?.focus(), [])

  return (
    <div className="success">
      <span className="success-mark" aria-hidden="true" />
      <Heading ref={titleRef} tabIndex={-1} className="display-title">{title}</Heading>
      <p>{children}</p>
      {home && <a className="button button--secondary" href="/">홈으로</a>}
    </div>
  )
}

function Subscribe() {
  const { state: tools, retry } = useResource(api.tools)
  const [email, setEmail] = useState('')
  const [selected, setSelected] = useState<number[]>([])
  const [selectionInvalid, setSelectionInvalid] = useState(false)
  const submission = useSubmission()

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (selected.length === 0) {
      setSelectionInvalid(true)
      event.currentTarget.querySelector<HTMLInputElement>('input[type="checkbox"]')?.focus()
      return
    }
    void submission.submit(() => api.subscribe(email.trim(), selected))
  }

  return (
    <main className="landing page-width" id="content">
      <section className="intro" aria-labelledby="pitch">
        <p className="eyebrow">AI 업데이트 뉴스레터</p>
        <h1 className="display-title" id="pitch">
          볼 게 너무 많아서,<br />
          <span>대신 보고<br />정리해 드립니다.</span>
        </h1>
        <p className="intro-description">선택한 도구의 변경 사항을 한국어로 전해요.</p>
        <figure className="newsletter-figure">
          <NewsletterArt className="hero-art" />
          <figcaption><span className="clock-mark" aria-hidden="true" />업데이트가 있는 날 오전 9시에 보내요.</figcaption>
        </figure>
      </section>

      <section className="panel signup-panel" id="signup" tabIndex={-1} aria-label="업데이트 구독">
        {submission.succeeded ? (
          <Success title="인증 메일을 보냈어요">
            <strong>{email.trim()}</strong>에서 인증 링크를 확인해 주세요.
          </Success>
        ) : (
          <>
            <h2 className="display-title">뉴스레터 구독</h2>
            {tools.status === 'ready' && tools.value.length > 0 ? (
              <form className="form" onSubmit={submit}>
                <ToolPicker tools={tools.value} selected={selected} disabled={submission.busy} invalid={selectionInvalid}
                  onChange={ids => {
                    setSelected(ids)
                    setSelectionInvalid(false)
                    submission.reset()
                  }} />
                <label className="email-field">
                  <span>이메일 주소</span>
                  <input required type="email" name="email" autoComplete="email" placeholder="email@example.com"
                    maxLength={255} value={email} disabled={submission.busy} onChange={event => setEmail(event.target.value)} />
                </label>
                {submission.error && <p className="feedback feedback--error" role="alert">{submission.error}</p>}
                <button type="submit" className="button button--primary" disabled={submission.busy} aria-busy={submission.busy}>
                  {submission.busy ? '신청 중…' : '인증 메일 받기'}
                  {!submission.busy && <span className="arrow-mark" aria-hidden="true" />}
                </button>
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

const tokenActions = {
  verify: {
    title: '이메일 인증',
    description: '인증을 완료하면 구독이 시작돼요.',
    button: '구독 인증하기',
    successTitle: '구독이 완료됐어요',
    successDescription: '새 업데이트가 있으면 메일로 보내드려요.',
    request: api.verify,
  },
  unsubscribe: {
    title: '수신거부',
    description: '이 주소로 보내는 업데이트 메일을 중단해요.',
    button: '수신거부하기',
    successTitle: '수신거부가 완료됐어요',
    successDescription: '이 주소로 업데이트 메일을 보내지 않아요.',
    request: api.unsubscribe,
  },
}

function TokenAction({ token, action }: { token: string; action: keyof typeof tokenActions }) {
  const submission = useSubmission()
  const page = tokenActions[action]

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    void submission.submit(() => page.request(token))
  }

  return (
    <main className="page-width action-page" id="content">
      <div className="action-layout panel">
        <NewsletterArt className="action-art" />
        <section className="action-panel" aria-label={page.title}>
          {submission.succeeded ? (
            <Success home title={page.successTitle}>{page.successDescription}</Success>
          ) : (
            <>
              <h1 className="display-title">{page.title}</h1>
              <p className="action-description">{page.description}</p>
              <form className="form" onSubmit={submit}>
                {submission.error && <p className="feedback feedback--error" role="alert">{submission.error}</p>}
                <button type="submit" className={`button ${action === 'verify' ? 'button--primary' : 'button--danger'}`}
                  disabled={submission.busy} aria-busy={submission.busy}>
                  {submission.busy ? '처리 중…' : page.button}
                </button>
              </form>
              {action === 'verify' && submission.error && <a className="text-link" href="/">다시 구독 신청하기</a>}
              {action === 'unsubscribe' && (
                <a className="text-link" href={`/manage?${new URLSearchParams({ token })}`}>구독 설정으로 돌아가기</a>
              )}
            </>
          )}
        </section>
      </div>
    </main>
  )
}

function Manage({ token }: { token: string }) {
  const load = useCallback(
    async (signal: AbortSignal) => {
      const [settings, tools] = await Promise.all([api.settings(token, signal), api.tools(signal)])
      return { settings, tools }
    },
    [token],
  )
  const { state, retry } = useResource(load)

  return (
    <main className="page-width settings-page" id="content">
      <h1 className="display-title">구독 설정</h1>
      {state.status === 'ready' ? (
        <ManageForm settings={state.value.settings} tools={state.value.tools} token={token} />
      ) : (
        <section className="panel settings-form">
          <PageLoading error={state.status === 'error' ? state.message : undefined} retry={retry} />
        </section>
      )}
    </main>
  )
}

const statusLabels = { ACTIVE: '구독 중', PENDING: '인증 대기', UNSUBSCRIBED: '수신거부' }

function ManageForm({ settings, tools, token }: { settings: Settings; tools: Tool[]; token: string }) {
  const [selected, setSelected] = useState(() => settings.toolIds.filter(id => tools.some(tool => tool.id === id)))
  const [selectionInvalid, setSelectionInvalid] = useState(false)
  const submission = useSubmission()

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (selected.length === 0) {
      setSelectionInvalid(true)
      event.currentTarget.querySelector<HTMLInputElement>('input[type="checkbox"]')?.focus()
      return
    }
    void submission.submit(() => api.update(token, selected))
  }

  return (
    <div className="settings-layout">
      <section className="panel account-panel" aria-label="구독 계정">
        <div className="account-details">
          <p className="field-label">구독 이메일</p>
          <p className="account-email">{settings.email}</p>
          <span className="account-status" data-status={settings.status}>{statusLabels[settings.status]}</span>
        </div>
        {settings.status !== 'UNSUBSCRIBED' && (
          <a className="text-link unsubscribe-link" href={`/unsubscribe?${new URLSearchParams({ token })}`}>수신거부</a>
        )}
      </section>

      <section className="panel settings-form" aria-label="도구 선택 변경">
        {settings.status === 'UNSUBSCRIBED' ? (
          <>
            <p className="action-description">다시 메일을 받아보려면 새로 구독을 신청해 주세요.</p>
            <a className="button button--primary" href="/">다시 구독 신청하기</a>
          </>
        ) : (
          <>
            {settings.status === 'PENDING' && (
              <p className="feedback">구독을 시작하려면 먼저 이메일을 인증해 주세요.</p>
            )}
            <form className="form" onSubmit={submit}>
              {tools.length > 0 ? (
                <ToolPicker tools={tools} selected={selected} disabled={submission.busy} invalid={selectionInvalid}
                  onChange={ids => {
                    setSelected(ids)
                    setSelectionInvalid(false)
                    submission.reset()
                  }} />
              ) : <p className="field-hint">지금 선택할 수 있는 도구가 없어요.</p>}
              {submission.error && <p role="alert" className="feedback feedback--error">{submission.error}</p>}
              {submission.succeeded && <p role="status" className="feedback feedback--success">구독 설정을 저장했어요.</p>}
              <button type="submit" className="button button--primary" disabled={submission.busy || tools.length === 0}
                aria-busy={submission.busy}>
                {submission.busy ? '저장 중…' : '구독 설정 저장'}
              </button>
            </form>
          </>
        )}
      </section>
    </div>
  )
}

function MissingPage({ tokenRequired }: { tokenRequired: boolean }) {
  return (
    <main className="page-width action-page" id="content">
      <section className="panel missing-panel">
        <h1 className="display-title">{tokenRequired ? '메일의 링크를 열어 주세요' : '페이지를 찾을 수 없어요'}</h1>
        <p className="action-description">
          {tokenRequired ? '받은 메일에서 인증, 구독 설정 또는 수신거부 링크를 다시 열어 주세요.' : '주소를 확인하거나 홈으로 돌아가 주세요.'}
        </p>
        <a className="button button--secondary" href="/">홈으로</a>
      </section>
    </main>
  )
}

export function App() {
  const path = window.location.pathname.replace(/\/+$/, '')
  const token = new URLSearchParams(window.location.search).get('token')
  const tokenPage = path === '/verify' || path === '/manage' || path === '/unsubscribe'
  let page = <MissingPage tokenRequired={tokenPage} />
  let title = '페이지 안내'

  if (!path) {
    page = <Subscribe />
    title = 'AI 업데이트 뉴스레터'
  } else if (token && path === '/verify') {
    page = <TokenAction token={token} action="verify" />
    title = '이메일 인증'
  } else if (token && path === '/unsubscribe') {
    page = <TokenAction token={token} action="unsubscribe" />
    title = '수신거부'
  } else if (token && path === '/manage') {
    page = <Manage token={token} />
    title = '구독 설정'
  }

  useEffect(() => {
    document.title = `볼게많아 · ${title}`
  }, [title])

  return (
    <>
      <a className="skip-link" href="#content">본문으로 건너뛰기</a>
      <header className="site-header">
        <div className="header-inner page-width">
          <a href="/" className="wordmark" aria-label="볼게많아 홈">
            <span className="brand-mark" aria-hidden="true" />볼게많아
          </a>
          {!path && <a className="header-link" href="#signup">구독하기 <span className="arrow-mark" aria-hidden="true" /></a>}
        </div>
      </header>
      {page}
    </>
  )
}
