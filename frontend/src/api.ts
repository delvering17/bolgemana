import { withToken } from './subscription/tokenLink'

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

type FieldErrors = Partial<Record<'email' | 'toolIds', string>>

const linkErrorCodes = new Set([
  'INVALID_TOKEN', 'INVALID_VERIFICATION_TOKEN', 'EXPIRED_VERIFICATION_TOKEN', 'INVALID_MANAGE_TOKEN',
])

export class ApiError extends Error {
  readonly code?: string
  readonly status?: number
  readonly fieldErrors: FieldErrors

  constructor(message: string, options: ErrorOptions & { code?: string; status?: number; fieldErrors?: FieldErrors } = {}) {
    super(message, options)
    this.code = options.code
    this.status = options.status
    this.fieldErrors = options.fieldErrors ?? {}
  }

  isLinkError() {
    return this.code !== undefined && linkErrorCodes.has(this.code)
  }
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return value !== null && typeof value === 'object'
}

async function request(path: string, init?: RequestInit): Promise<Response> {
  let response: Response
  try {
    response = await fetch(apiBase + path, init)
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') throw error
    throw new ApiError('서버에 연결할 수 없어요. 잠시 후 다시 시도해 주세요.', { code: 'NETWORK_ERROR', cause: error })
  }

  if (!response.ok) {
    throw await readApiError(response)
  }

  return response
}

async function readApiError(response: Response): Promise<ApiError> {
  const problem: unknown = await response.json().catch(() => null)
  if (!isRecord(problem)) {
    return new ApiError(requestFailed, { status: response.status })
  }

  const fields: FieldErrors = {}
  if (isRecord(problem.fieldErrors)) {
    const { email, toolIds } = problem.fieldErrors
    if (typeof email === 'string') fields.email = email
    if (typeof toolIds === 'string') fields.toolIds = toolIds
  }
  return new ApiError(
    typeof problem.detail === 'string' ? problem.detail : requestFailed,
    { code: typeof problem.code === 'string' ? problem.code : undefined, status: response.status, fieldErrors: fields },
  )
}

async function read<T>(path: string, signal?: AbortSignal): Promise<T> {
  const response = await request(path, { signal })
  return response.json()
}

async function write(path: string, init: RequestInit): Promise<void> {
  await request(path, init)
}

function tokenPath(action: 'verify' | 'manage' | 'unsubscribe', token: string): string {
  return withToken(`/api/subscriptions/${action}`, token)
}

function json(method: 'POST' | 'PUT', body: object): RequestInit {
  return { method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }
}

export function errorFrom(error: unknown): ApiError {
  return error instanceof ApiError ? error : new ApiError(requestFailed, { cause: error })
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
