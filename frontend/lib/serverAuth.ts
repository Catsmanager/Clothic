import type { AccessSession } from './authSession'

// 자체 서버 이메일 로그인(S-03). 서버 API(S-02·S-04·S-10·F-18)를 호출하고 세션을 보관·갱신한다.
// 네이티브 모듈을 직접 불러오지 않는다. 기기 저장소는 serverSessionStorage.ts를 주입받는다.

export const SERVER_AUTH_TIMEOUT_MS = 10_000
// 만료까지 이보다 적게 남은 접근 토큰은 요청 전에 갱신한다.
export const REFRESH_MARGIN_MS = 60_000

export interface ServerSession {
  userId: string
  email: string | null
  accessToken: string
  refreshToken: string
  expiresAt: number // epoch ms
}

export interface ServerSessionStorage {
  load: () => Promise<string | null>
  save: (value: string) => Promise<void>
  clear: () => Promise<void>
}

export type ServerAuthResult = { error: string | null }
// 로그인 결과: 비밀번호는 맞지만 이메일을 확인하지 않았으면 needsEmailVerification=true(S-10).
export type ServerSignInResult = ServerAuthResult & { needsEmailVerification?: boolean }

export const SERVER_AUTH_CONFIG_ERROR =
  '서버 주소(EXPO_PUBLIC_CLOTHIC_API_URL)가 설정되지 않았어요. 앱 설정을 확인해주세요.'
const NETWORK_ERROR = '서버에 연결하지 못했어요. 잠시 후 다시 시도해주세요.'
const FORMAT_ERROR = '서버 응답 형식이 올바르지 않아요.'
const MAIL_UNAVAILABLE = '지금은 메일을 보낼 수 없어요. 잠시 후 다시 시도해주세요.'
const NO_PENDING_VERIFICATION = '가입 또는 로그인을 다시 진행해주세요.'

export function getServerApiBaseUrl(
  raw: string | undefined = process.env.EXPO_PUBLIC_CLOTHIC_API_URL
): string | null {
  return raw?.trim().replace(/\/+$/, '') || null
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function isNonEmptyString(value: unknown): value is string {
  return typeof value === 'string' && value.length > 0
}

// 서버 토큰 응답(userId·email·accessToken·expiresIn(초)·refreshToken)을 세션으로 바꾼다.
export function parseTokenResponse(payload: unknown, now: number): ServerSession | null {
  if (!isRecord(payload)) return null
  const { userId, email, accessToken, expiresIn, refreshToken } = payload
  if (
    !isNonEmptyString(userId) ||
    !(email === null || email === undefined || typeof email === 'string') ||
    !isNonEmptyString(accessToken) ||
    !isNonEmptyString(refreshToken) ||
    typeof expiresIn !== 'number' ||
    !Number.isFinite(expiresIn) ||
    expiresIn <= 0
  ) {
    return null
  }
  return {
    userId,
    email: email ?? null,
    accessToken,
    refreshToken,
    expiresAt: now + expiresIn * 1000,
  }
}

// 기기에 저장한 세션 문자열을 검사한다. 깨졌으면 null.
export function parseStoredSession(raw: string | null): ServerSession | null {
  if (!raw) return null
  let value: unknown
  try {
    value = JSON.parse(raw)
  } catch {
    return null
  }
  if (!isRecord(value)) return null
  const { userId, email, accessToken, refreshToken, expiresAt } = value
  if (
    !isNonEmptyString(userId) ||
    !(email === null || typeof email === 'string') ||
    !isNonEmptyString(accessToken) ||
    !isNonEmptyString(refreshToken) ||
    typeof expiresAt !== 'number' ||
    !Number.isFinite(expiresAt)
  ) {
    return null
  }
  return { userId, email, accessToken, refreshToken, expiresAt }
}

type CallResult = { status: number; payload: unknown } | { status: 0; payload: null }

export interface ServerAuth {
  // 저장된 세션을 복원한다. 만료가 가까우면 갱신하고, 서버가 거절하면 지운다.
  // 연결 실패 시에는 저장된 세션을 유지한다(다음 요청에서 다시 갱신).
  restore: () => Promise<ServerSession | null>
  // 가입(S-10): 서버가 확인 코드를 메일로 보낸다. 세션은 verifyEmail에서 만든다.
  signUp: (email: string, password: string) => Promise<ServerAuthResult>
  signIn: (email: string, password: string) => Promise<ServerSignInResult>
  // 이메일 확인을 기다리는 계정. 가입했거나 미확인 계정으로 로그인했을 때 생기며 메모리에만 둔다(비밀번호 포함).
  getPendingVerificationEmail: () => string | null
  // 메일로 받은 코드로 확인하고 로그인한다.
  verifyEmail: (code: string) => Promise<ServerAuthResult>
  resendEmailVerification: () => Promise<ServerAuthResult>
  // 기기 세션을 먼저 지우고 서버의 갱신 토큰 폐기를 시도한다(실패해도 로그아웃은 완료).
  signOut: () => Promise<void>
  deleteAccount: () => Promise<ServerAuthResult>
  // 비밀번호 재설정(S-04): 메일로 6자리 코드를 요청한다. 가입하지 않은 이메일도 같은 성공 응답을 받는다.
  requestPasswordReset: (email: string) => Promise<ServerAuthResult>
  // 코드와 새 비밀번호를 보낸다. 성공하면 서버가 이 계정의 기존 로그인을 모두 끝낸다(세션은 만들지 않음).
  confirmPasswordReset: (
    email: string,
    code: string,
    newPassword: string
  ) => Promise<ServerAuthResult>
  // API 호출용 접근 토큰. 만료가 가까우면 한 번만 갱신한다(동시 호출은 같은 갱신을 기다림).
  getAccessSession: () => Promise<AccessSession | null>
  getSession: () => ServerSession | null
  subscribe: (listener: (session: ServerSession | null) => void) => () => void
  // 테스트용: 대기 중인 저장소 쓰기가 끝날 때까지 기다린다.
  flush: () => Promise<void>
}

export function createServerAuth({
  baseUrl,
  storage,
  fetchImpl = (input, init) => fetch(input, init),
  now = () => Date.now(),
  timeoutMs = SERVER_AUTH_TIMEOUT_MS,
}: {
  baseUrl: string | null
  storage: ServerSessionStorage
  fetchImpl?: typeof fetch
  now?: () => number
  timeoutMs?: number
}): ServerAuth {
  let current: ServerSession | null = null
  // 확인 코드 입력을 기다리는 가입 정보. 기기 저장소에 쓰지 않는다.
  let pending: { email: string; password: string } | null = null
  let writes: Promise<void> = Promise.resolve()
  const refreshes = new Map<string, Promise<void>>()
  const listeners = new Set<(session: ServerSession | null) => void>()

  // 저장은 순서대로 한다(로그아웃 뒤 늦은 저장이 세션을 되살리지 않게).
  function persist(session: ServerSession | null): void {
    writes = writes
      .then(() => (session ? storage.save(JSON.stringify(session)) : storage.clear()))
      .catch(() => undefined)
  }

  function setSession(next: ServerSession | null): void {
    current = next
    persist(next)
    for (const listener of listeners) listener(next)
  }

  async function call(
    path: string,
    { method = 'POST', body, token }: { method?: string; body?: unknown; token?: string }
  ): Promise<CallResult> {
    if (!baseUrl) return { status: 0, payload: null }
    const controller = new AbortController()
    const timer = setTimeout(() => controller.abort(), timeoutMs)
    try {
      const response = await fetchImpl(`${baseUrl}${path}`, {
        method,
        headers: {
          Accept: 'application/json',
          ...(body !== undefined ? { 'Content-Type': 'application/json' } : {}),
          ...(token ? { Authorization: `Bearer ${token}` } : {}),
        },
        ...(body !== undefined ? { body: JSON.stringify(body) } : {}),
        signal: controller.signal,
      })
      let payload: unknown = null
      if (response.status === 200 || response.status === 201) {
        try {
          payload = await response.json()
        } catch {
          payload = null
        }
      }
      return { status: response.status, payload }
    } catch {
      return { status: 0, payload: null }
    } finally {
      clearTimeout(timer)
    }
  }

  async function refreshFrom(session: ServerSession): Promise<void> {
    const result = await call('/api/auth/refresh', { body: { refreshToken: session.refreshToken } })
    // 그 사이 로그아웃·다른 로그인이 있었으면 이 결과를 반영하지 않는다.
    if (current?.refreshToken !== session.refreshToken) return
    if (result.status === 200) {
      const next = parseTokenResponse(result.payload, now())
      if (next && next.userId === session.userId) setSession(next)
      return
    }
    // 만료·폐기된 갱신 토큰: 세션을 끝낸다. 연결 실패·서버 오류는 세션을 유지한다.
    if (result.status === 401) setSession(null)
  }

  function refresh(session: ServerSession): Promise<void> {
    const pending = refreshes.get(session.refreshToken)
    if (pending) return pending
    const started = refreshFrom(session).finally(() => refreshes.delete(session.refreshToken))
    refreshes.set(session.refreshToken, started)
    return started
  }

  function isExpiring(session: ServerSession): boolean {
    return session.expiresAt - now() <= REFRESH_MARGIN_MS
  }

  // 토큰 응답이면 세션을 시작한다. 그 외 상태는 안내 문구로 바꾼다.
  async function startSession(
    path: string,
    body: Record<string, string>,
    messages: Record<number, string>,
    fallback: string
  ): Promise<ServerAuthResult & { status: number }> {
    if (!baseUrl) return { error: SERVER_AUTH_CONFIG_ERROR, status: 0 }
    const result = await call(path, { body })
    if (result.status === 200) {
      const session = parseTokenResponse(result.payload, now())
      if (!session) return { error: FORMAT_ERROR, status: 200 }
      pending = null
      setSession(session)
      return { error: null, status: 200 }
    }
    if (result.status === 0) return { error: NETWORK_ERROR, status: 0 }
    return {
      error: messages[result.status] ?? `${fallback} (${result.status})`,
      status: result.status,
    }
  }

  async function requestCode(
    path: string,
    email: string,
    messages: Record<number, string>,
    fallback: string
  ): Promise<ServerAuthResult> {
    if (!baseUrl) return { error: SERVER_AUTH_CONFIG_ERROR }
    const result = await call(path, { body: { email } })
    if (result.status === 202) return { error: null }
    if (result.status === 0) return { error: NETWORK_ERROR }
    return { error: messages[result.status] ?? `${fallback} (${result.status})` }
  }

  async function getAccessSession(): Promise<AccessSession | null> {
    const session = current
    if (!session) return null
    if (isExpiring(session) && baseUrl) await refresh(session)
    const after = current
    if (!after || after.userId !== session.userId) return null
    // 갱신이 연결 문제로 실패했으면 기존 토큰을 돌려준다. 이어지는 요청이 자체 오류를 보고한다.
    return { accessToken: after.accessToken, userId: after.userId }
  }

  return {
    restore: async () => {
      let stored: ServerSession | null = null
      try {
        stored = parseStoredSession(await storage.load())
      } catch {
        stored = null
      }
      // 복원 중에 로그인했다면 그 세션을 유지한다.
      if (current) return current
      if (!stored) {
        persist(null)
        return null
      }
      current = stored
      if (isExpiring(stored) && baseUrl) await refresh(stored)
      return current
    },
    signUp: async (email, password) => {
      if (!baseUrl) return { error: SERVER_AUTH_CONFIG_ERROR }
      const result = await call('/api/auth/signup', { body: { email, password } })
      if (result.status === 202) {
        pending = { email, password }
        return { error: null }
      }
      if (result.status === 0) return { error: NETWORK_ERROR }
      const messages: Record<number, string> = {
        400: '이메일 형식과 비밀번호(6자 이상)를 확인해주세요.',
        404: '서버에서 이메일 가입을 사용할 수 없어요.',
        409: '이미 가입한 이메일이에요.',
        503: MAIL_UNAVAILABLE,
      }
      return { error: messages[result.status] ?? `회원가입하지 못했어요. (${result.status})` }
    },
    signIn: async (email, password) => {
      const result = await startSession(
        '/api/auth/login',
        { email, password },
        {
          400: '이메일과 비밀번호를 확인해주세요.',
          401: '이메일 또는 비밀번호가 올바르지 않아요.',
          403: '이메일 확인이 필요해요. 메일로 받은 코드를 입력해주세요.',
          404: '서버에서 이메일 로그인을 사용할 수 없어요.',
        },
        '로그인하지 못했어요.'
      )
      if (result.status === 403) {
        pending = { email, password }
        return { error: result.error, needsEmailVerification: true }
      }
      return { error: result.error }
    },
    getPendingVerificationEmail: () => pending?.email ?? null,
    verifyEmail: async (code) => {
      if (!pending) return { error: NO_PENDING_VERIFICATION }
      const { error } = await startSession(
        '/api/auth/verify-email/confirm',
        { ...pending, code },
        {
          400: '코드가 올바르지 않거나 만료되었어요. 코드를 다시 확인하거나 새 코드를 받아주세요.',
          404: '서버에서 이메일 확인을 사용할 수 없어요.',
        },
        '이메일을 확인하지 못했어요.'
      )
      return { error }
    },
    resendEmailVerification: async () => {
      if (!pending) return { error: NO_PENDING_VERIFICATION }
      return requestCode(
        '/api/auth/verify-email/request',
        pending.email,
        {
          400: '이메일 형식을 확인해주세요.',
          404: '서버에서 이메일 확인을 사용할 수 없어요.',
          503: MAIL_UNAVAILABLE,
        },
        '확인 메일을 보내지 못했어요.'
      )
    },
    signOut: async () => {
      const session = current
      setSession(null)
      if (session && baseUrl) {
        await call('/api/auth/logout', { body: { refreshToken: session.refreshToken } })
      }
    },
    deleteAccount: async () => {
      if (!baseUrl) return { error: SERVER_AUTH_CONFIG_ERROR }
      const access = await getAccessSession()
      if (!access) return { error: '로그인이 필요해요.' }
      const result = await call('/api/account', { method: 'DELETE', token: access.accessToken })
      // 404는 이미 지워진 계정이다. 어느 쪽이든 이 기기의 세션을 끝낸다.
      if (result.status === 204 || result.status === 404) {
        if (current?.userId === access.userId) setSession(null)
        return { error: null }
      }
      if (result.status === 0) return { error: NETWORK_ERROR }
      if (result.status === 401) {
        return { error: '로그인이 만료되었어요. 다시 로그인한 뒤 시도해주세요.' }
      }
      return { error: `계정을 삭제하지 못했어요. (${result.status})` }
    },
    requestPasswordReset: async (email) => {
      if (!baseUrl) return { error: SERVER_AUTH_CONFIG_ERROR }
      const result = await call('/api/auth/password-reset/request', { body: { email } })
      if (result.status === 202) return { error: null }
      if (result.status === 0) return { error: NETWORK_ERROR }
      const messages: Record<number, string> = {
        400: '이메일 형식을 확인해주세요.',
        404: '서버에서 비밀번호 재설정을 사용할 수 없어요.',
        503: '지금은 재설정 메일을 보낼 수 없어요. 잠시 후 다시 시도해주세요.',
      }
      return {
        error: messages[result.status] ?? `재설정 메일을 보내지 못했어요. (${result.status})`,
      }
    },
    confirmPasswordReset: async (email, code, newPassword) => {
      if (!baseUrl) return { error: SERVER_AUTH_CONFIG_ERROR }
      const result = await call('/api/auth/password-reset/confirm', {
        body: { email, code, newPassword },
      })
      if (result.status === 204) return { error: null }
      if (result.status === 0) return { error: NETWORK_ERROR }
      const messages: Record<number, string> = {
        400: '코드가 올바르지 않거나 만료되었어요. 코드를 다시 확인하거나 새 코드를 받아주세요.',
        404: '서버에서 비밀번호 재설정을 사용할 수 없어요.',
      }
      return { error: messages[result.status] ?? `비밀번호를 바꾸지 못했어요. (${result.status})` }
    },
    getAccessSession,
    getSession: () => current,
    subscribe: (listener) => {
      listeners.add(listener)
      return () => listeners.delete(listener)
    },
    flush: () => writes,
  }
}
