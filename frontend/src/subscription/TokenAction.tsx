import type { FormEvent } from 'react'
import { api } from '../api'
import { withToken } from './tokenLink'
import { useSubmission } from './requestState'
import { NewsletterArt, Success } from './SubscriptionLayout'

const tokenActions = {
  verify: {
    title: '이메일 인증',
    description: '인증을 완료하면 구독이 시작돼요.',
    button: '구독 인증하기',
    buttonStyle: 'button--primary',
    successTitle: '구독이 완료됐어요',
    successDescription: '새 업데이트가 있으면 메일로 보내드려요.',
    request: api.verify,
  },
  unsubscribe: {
    title: '수신거부',
    description: '이 주소로 보내는 업데이트 메일을 중단해요.',
    button: '수신거부하기',
    buttonStyle: 'button--danger',
    successTitle: '수신거부가 완료됐어요',
    successDescription: '이 주소로 업데이트 메일을 보내지 않아요.',
    request: api.unsubscribe,
  },
}

type TokenActionName = keyof typeof tokenActions
type TokenActionProps = { token: string; action: TokenActionName }

export function TokenAction({ token, action }: TokenActionProps) {
  return (
    <main className="page-width action-page" id="content">
      <div className="action-layout panel">
        <NewsletterArt className="action-art" />
        <section className="action-panel" aria-label={tokenActions[action].title}>
          <TokenActionPanel token={token} action={action} />
        </section>
      </div>
    </main>
  )
}

function TokenActionPanel({ token, action }: TokenActionProps) {
  const submission = useSubmission()
  const page = tokenActions[action]
  const linkError = submission.error?.isLinkError()

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    void submission.submit(() => page.request(token))
  }

  if (submission.succeeded) {
    return <Success home title={page.successTitle}>{page.successDescription}</Success>
  }

  let buttonLabel = page.button
  if (submission.busy) {
    buttonLabel = '처리 중…'
  } else if (submission.error) {
    buttonLabel = '다시 시도하기'
  }

  return (
    <>
      <h1 className="display-title">{page.title}</h1>
      <p className="action-description">{page.description}</p>
      {submission.error && <p className="feedback feedback--error" role="alert">{submission.error.message}</p>}
      {linkError ? <LinkRecovery action={action} /> : (
        <form className="form" onSubmit={submit}>
          <button type="submit" className={`button ${page.buttonStyle}`} disabled={submission.busy} aria-busy={submission.busy}>
            {buttonLabel}
          </button>
        </form>
      )}
      {action === 'unsubscribe' && !linkError && (
        <a className="text-link" href={withToken('/manage', token)}>구독 설정으로 돌아가기</a>
      )}
    </>
  )
}

function LinkRecovery({ action }: { action: TokenActionName }) {
  if (action === 'verify') {
    return <a className="text-link" href="/">다시 구독 신청하기</a>
  }

  return (
    <>
      <p>가장 최근에 받은 메일에서 수신거부 링크를 열어 주세요.</p>
      <a className="text-link" href="/">홈으로</a>
    </>
  )
}
