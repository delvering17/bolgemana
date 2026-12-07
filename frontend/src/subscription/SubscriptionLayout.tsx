import { useEffect, useRef } from 'react'
import type { ReactNode } from 'react'

export function PageLoading({ error, retry }: { error?: string; retry: () => void }) {
  return error ? (
    <div className="load-feedback">
      <p role="alert">{error}</p>
      <button type="button" className="button button--secondary" onClick={retry}>다시 불러오기</button>
    </div>
  ) : (
    <p role="status" className="loading-message"><span className="spinner" aria-hidden="true" />불러오는 중이에요…</p>
  )
}

export function NewsletterArt({ className }: { className: string }) {
  return <img className={className} src="/images/newsletter-envelope.avif" alt="" width={1120} height={488} />
}

export function Success({ title, children, home }: { title: string; children: ReactNode; home?: boolean }) {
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
