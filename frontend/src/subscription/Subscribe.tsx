import { useState } from 'react'
import type { FormEvent } from 'react'
import { api } from '../api'
import type { Tool } from '../api'
import { useResource, useSubmission } from './requestState'
import { NewsletterArt, PageLoading, Success } from './SubscriptionLayout'
import { ToolPicker, useToolSelection } from './ToolPicker'

export function Subscribe() {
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
        <SignupPanel />
      </section>
    </main>
  )
}

function SignupPanel() {
  const { state: tools, retry } = useResource(api.tools)
  if (tools.status === 'ready' && tools.value.length > 0) {
    return <SignupForm tools={tools.value} />
  }

  let error: string | undefined
  if (tools.status === 'error') {
    error = tools.error.message
  } else if (tools.status === 'ready') {
    error = '지금 구독할 수 있는 도구가 없어요.'
  }

  return (
    <>
      <h2 className="display-title">뉴스레터 구독</h2>
      <PageLoading error={error} retry={retry} />
    </>
  )
}

function SignupForm({ tools }: { tools: Tool[] }) {
  const [email, setEmail] = useState('')
  const selection = useToolSelection([])
  const submission = useSubmission()
  const emailError = submission.error?.fieldErrors.email
  const toolError = submission.error?.fieldErrors.toolIds

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!selection.validate(event.currentTarget)) return
    void submission.submit(() => api.subscribe(email.trim(), selection.selected))
  }

  if (submission.succeeded) {
    return (
      <Success title="인증 메일을 보냈어요">
        <strong>{email.trim()}</strong>에서 인증 링크를 확인해 주세요.
      </Success>
    )
  }

  return (
    <>
      <h2 className="display-title">뉴스레터 구독</h2>
      <form className="form" onSubmit={submit}>
        <ToolPicker tools={tools} selected={selection.selected} disabled={submission.busy}
          error={toolError ?? selection.error}
          onChange={ids => {
            selection.change(ids)
            submission.reset()
          }} />
        <label className="email-field">
          <span>이메일 주소</span>
          <input required type="email" name="email" autoComplete="email" placeholder="email@example.com"
            maxLength={255} value={email} disabled={submission.busy}
            aria-invalid={emailError ? true : undefined}
            aria-describedby={emailError ? 'signup-email-error' : undefined}
            onChange={event => {
              setEmail(event.target.value)
              submission.reset()
            }} />
        </label>
        {emailError && <p className="field-error" id="signup-email-error" role="alert">{emailError}</p>}
        {submission.error && !emailError && !toolError &&
          <p className="feedback feedback--error" role="alert">{submission.error.message}</p>}
        <button type="submit" className="button button--primary" disabled={submission.busy} aria-busy={submission.busy}>
          {submission.busy ? '신청 중…' : '인증 메일 받기'}
          {!submission.busy && <span className="arrow-mark" aria-hidden="true" />}
        </button>
      </form>
    </>
  )
}
