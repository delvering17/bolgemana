const apiBase = (import.meta.env.VITE_API_BASE_URL ?? '').replace(/\/+$/, '')
const requestFailed = '처리하지 못했어요. 잠시 후 다시 시도해 주세요.'

export interface Tool {
  id: number
  slug: string
  displayName: string
}

export interface Settings {
  email: string
  status: 'PENDING' | 'ACTIVE' | 'UNSUBSCRIBED'
  toolIds: number[]
}

async function request(path: string, init?: RequestInit): Promise<Response> {
  let response: Response
  try {
    response = await fetch(apiBase + path, init)
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') throw error
    throw new Error('서버에 연결할 수 없어요. 잠시 후 다시 시도해 주세요.', { cause: error })
  }

  if (!response.ok) {
    const problem: unknown = await response.json().catch(() => null)
    if (problem && typeof problem === 'object' && 'detail' in problem && typeof problem.detail === 'string') {
      throw new Error(problem.detail)
    }
    throw new Error(requestFailed)
  }

  return response
}

async function read<T>(path: string, signal?: AbortSignal): Promise<T> {
  const response = await request(path, { signal })
  return response.json()
}

async function write(path: string, init: RequestInit): Promise<void> {
  await request(path, init)
}

function tokenPath(action: 'verify' | 'manage' | 'unsubscribe', token: string): string {
  return `/api/subscriptions/${action}?${new URLSearchParams({ token })}`
}

function json(method: 'POST' | 'PUT', body: object): RequestInit {
  return { method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }
}

export function messageFrom(error: unknown): string {
  return error instanceof Error ? error.message : requestFailed
}

export const api = {
  tools: (signal?: AbortSignal) => read<Tool[]>('/api/tools', signal),
  subscribe: (email: string, toolIds: number[]) =>
    write('/api/subscriptions', json('POST', { email, toolIds })),
  verify: (token: string) => write(tokenPath('verify', token), { method: 'POST' }),
  settings: (token: string, signal: AbortSignal) => read<Settings>(tokenPath('manage', token), signal),
  update: (token: string, toolIds: number[]) => write(tokenPath('manage', token), json('PUT', { toolIds })),
  unsubscribe: (token: string) => write(tokenPath('unsubscribe', token), { method: 'POST' }),
}
