import { useCallback } from 'react'
import type { FormEvent } from 'react'
import { api } from '../api'
import type { Settings, Tool } from '../api'
import { useResource, useSubmission } from './requestState'
import { PageLoading } from './SubscriptionLayout'
import { ToolPicker, useToolSelection } from './ToolPicker'

export function Manage({ token }: { token: string }) {
  const load = useCallback(
    async (signal: AbortSignal) => {
      const settings = await api.settings(token, signal)
      const tools = await api.tools(signal)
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
          {state.status === 'error' && state.error.isLinkError() ? (
            <>
              <p className="feedback feedback--error" role="alert">{state.error.message}</p>
              <p>가장 최근에 받은 메일에서 구독 설정 링크를 열어 주세요.</p>
              <a className="button button--secondary" href="/">홈으로</a>
            </>
          ) : <PageLoading error={state.status === 'error' ? state.error.message : undefined} retry={retry} />}
        </section>
      )}
    </main>
  )
}

const statusLabels = { ACTIVE: '구독 중', PENDING: '인증 대기', UNSUBSCRIBED: '수신거부' }

function ManageForm({ settings, tools, token }: { settings: Settings; tools: Tool[]; token: string }) {
  const selection = useToolSelection(() => settings.toolIds.filter(id => tools.some(tool => tool.id === id)))
  const submission = useSubmission()
  const toolError = submission.error?.fieldErrors.toolIds

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!selection.validate(event.currentTarget)) return
    void submission.submit(() => api.update(token, selection.selected))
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
                <ToolPicker tools={tools} selected={selection.selected} disabled={submission.busy}
                  error={toolError ?? selection.error}
                  onChange={ids => {
                    selection.change(ids)
                    submission.reset()
                  }} />
              ) : <p className="field-hint">지금 선택할 수 있는 도구가 없어요.</p>}
              {submission.error && !toolError && <p role="alert" className="feedback feedback--error">{submission.error.message}</p>}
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
