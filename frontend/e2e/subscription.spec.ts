import { expect, test, type APIRequestContext } from '@playwright/test'
import { execFileSync } from 'node:child_process'
import { readFileSync } from 'node:fs'

const mailpit = 'http://localhost:18025'
const digestDate = '2026-12-02'

test.use({ baseURL: 'http://localhost:15173' })

test('구독 신청부터 인증, 뉴스레터 수신, 설정 변경, 수신거부까지 브라우저에서 처리한다', async ({ page, request }) => {
  test.setTimeout(60_000)
  const email = 'subscription-e2e@example.test'
  await page.goto('/')
  const codex = page.getByRole('checkbox', { name: 'Codex', exact: true })
  const subscribe = page.getByRole('button', { name: '인증 메일 받기' })
  await page.getByLabel('이메일 주소').fill(email)
  await subscribe.click()
  await expect(page.getByRole('alert')).toHaveText('받아볼 도구를 한 개 이상 선택해 주세요.')
  await expect(page.getByRole('checkbox').first()).toBeFocused()

  await codex.check()
  const subscription = page.waitForResponse(response =>
    new URL(response.url()).pathname === '/api/subscriptions' && response.request().method() === 'POST',
  )
  await subscribe.click()
  expect((await subscription).status()).toBe(202)
  await expect(page.getByRole('heading', { name: '인증 메일을 보냈어요' })).toBeVisible()

  const inbox = await page.context().newPage()
  await inbox.setContent(await mailHtml(request, email, '볼게많아 이메일 주소를 인증해 주세요'))
  await inbox.getByRole('link', { name: '이메일 인증하기' }).click()
  await inbox.getByRole('button', { name: '구독 인증하기' }).click()
  await expect(inbox.getByRole('heading', { name: '구독이 완료됐어요' })).toBeVisible()

  sendDigest()
  await page.setContent(await mailHtml(request, email, `볼게많아 · ${digestDate} 업데이트`))
  await expect(page.getByText('Codex 테스트 업데이트')).toBeVisible()
  await expect(page.getByText('새 설정이 추가됐다.')).toBeVisible()
  await expect(page.getByRole('link', { name: '원문 보기' })).toHaveAttribute('href', 'https://example.test/release')
  await page.getByRole('link', { name: '구독 설정 변경' }).click()
  const settingsUrl = page.url()

  const claude = page.getByRole('checkbox', { name: 'Claude Code', exact: true })
  await expect(codex).toBeChecked()
  await codex.uncheck()
  await claude.check()
  await page.getByRole('button', { name: '구독 설정 저장' }).click()
  await expect(page.getByRole('status')).toHaveText('구독 설정을 저장했어요.')
  await page.reload()
  await expect(claude).toBeChecked()
  await expect(codex).not.toBeChecked()

  await page.getByRole('link', { name: '수신거부' }).click()
  await page.getByRole('button', { name: '수신거부하기' }).click()
  await expect(page.getByRole('heading', { name: '수신거부가 완료됐어요' })).toBeVisible()
  await page.goto(settingsUrl)
  await expect(page.getByRole('link', { name: '다시 구독 신청하기' })).toBeVisible()
})

test('유효하지 않은 인증 링크는 구독을 다시 신청할 수 있게 안내한다', async ({ page }) => {
  await page.goto(`/verify?token=${'a'.repeat(64)}`)
  await page.getByRole('button', { name: '구독 인증하기' }).click()
  await expect(page.getByRole('alert')).toBeVisible()
  await expect(page.getByRole('link', { name: '다시 구독 신청하기' })).toHaveAttribute('href', '/')
})

async function mailHtml(request: APIRequestContext, email: string, subject: string): Promise<string> {
  let messageId = ''
  await expect.poll(async () => {
    const response = await request.get(`${mailpit}/api/v1/search`, { params: { query: `to:${email}` } })
    await expect(response).toBeOK()
    const result: { messages: { ID: string; Subject: string }[] } = await response.json()
    messageId = result.messages.find(message => message.Subject === subject)?.ID ?? ''
    return messageId
  }).not.toBe('')

  const response = await request.get(`${mailpit}/api/v1/message/${messageId}`)
  await expect(response).toBeOK()
  const message: { HTML: string } = await response.json()
  return message.HTML
}

function sendDigest() {
  const project = process.env.BOLGEMANA_E2E_PROJECT
  if (!project) throw new Error('npm run test:e2e로 테스트 환경을 실행해 주세요.')

  const compose = ['compose', '--project-name', project, '-f', '../infra/docker-compose.e2e.yml']
  const update = readFileSync(new URL('./digest-update.sql', import.meta.url), 'utf8')
  execFileSync('docker', [...compose, 'exec', '-T', 'mysql', 'mysql', '--default-character-set=utf8mb4',
    '-ubolgemana', '-pbolgemana', 'bolgemana_test'], { input: update, timeout: 10_000 })
  execFileSync('docker', [...compose, 'run', '--rm', 'mail', '--bolgemana.digest.run-once=true',
    `--bolgemana.digest.date=${digestDate}`], { timeout: 30_000 })
}
