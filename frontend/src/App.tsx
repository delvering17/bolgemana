import { useEffect } from 'react'
import { Manage } from './subscription/Manage'
import { Subscribe } from './subscription/Subscribe'
import { TokenAction } from './subscription/TokenAction'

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
