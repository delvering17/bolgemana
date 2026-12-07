import type { FormEvent } from 'react'
import { api } from '../api'
import { useSubmission } from './requestState'
import { NewsletterArt, Success } from './SubscriptionLayout'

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

export function TokenAction({ token, action }: { token: string; action: keyof typeof tokenActions }) {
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
