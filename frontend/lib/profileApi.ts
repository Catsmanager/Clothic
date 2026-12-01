// Spring Boot 서버의 본인 프로필(알림 설정) API 호출. 서버 주소가 설정된 경우에만 notificationPrefsStore가 사용한다.
// 응답은 실행 시점에 검사하고, 토큰 사용자와 다른 프로필이면 거부한다.

export const PROFILE_API_TIMEOUT_MS = 10_000

export interface ProfilePrefs {
  dailyReminderEnabled: boolean
  sleepingWardrobeEnabled: boolean
}

export type ProfilePrefsPatch = Partial<ProfilePrefs>

export type ProfileApiResult = { prefs: ProfilePrefs; error: null } | { prefs: null; error: string }

interface ProfileApiOptions {
  baseUrl: string
  accessToken: string
  // 응답 프로필이 이 사용자 것인지 확인한다.
  userId: string
  fetchImpl?: typeof fetch
  timeoutMs?: number
}

export function getProfileApiBaseUrl(
  raw: string | undefined = process.env.EXPO_PUBLIC_CLOTHIC_API_URL
): string | null {
  return raw?.trim().replace(/\/+$/, '') || null
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

export function parseProfilePrefs(payload: unknown, userId: string): ProfilePrefs | null {
  if (!isRecord(payload)) return null
  const { id, dailyReminderEnabled, sleepingWardrobeEnabled } = payload
  if (
    typeof id !== 'string' ||
    id.toLowerCase() !== userId.toLowerCase() ||
    typeof dailyReminderEnabled !== 'boolean' ||
    typeof sleepingWardrobeEnabled !== 'boolean'
  ) {
    return null
  }
  return { dailyReminderEnabled, sleepingWardrobeEnabled }
}

async function requestProfile(
  {
    baseUrl,
    accessToken,
    userId,
    fetchImpl = fetch,
    timeoutMs = PROFILE_API_TIMEOUT_MS,
  }: ProfileApiOptions,
  patch?: ProfilePrefsPatch
): Promise<ProfileApiResult> {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), timeoutMs)
  const failureText = patch ? '알림 설정을 바꾸지 못했어요.' : '알림 설정을 불러오지 못했어요.'
  try {
    const response = await fetchImpl(`${baseUrl}/api/profile`, {
      method: patch ? 'PATCH' : 'GET',
      headers: {
        Authorization: `Bearer ${accessToken}`,
        Accept: 'application/json',
        ...(patch ? { 'Content-Type': 'application/json' } : {}),
      },
      ...(patch ? { body: JSON.stringify(patch) } : {}),
      signal: controller.signal,
    })
    if (response.status === 401) {
      return { prefs: null, error: '로그인이 만료되었어요. 다시 로그인해주세요.' }
    }
    if (!response.ok) return { prefs: null, error: `${failureText} (${response.status})` }
    const prefs = parseProfilePrefs(await response.json(), userId)
    if (!prefs) return { prefs: null, error: '서버 응답 형식이 올바르지 않아요.' }
    return { prefs, error: null }
  } catch {
    return {
      prefs: null,
      error: controller.signal.aborted
        ? '알림 설정 요청이 시간을 초과했어요. 다시 시도해주세요.'
        : `${failureText} 다시 시도해주세요.`,
    }
  } finally {
    clearTimeout(timer)
  }
}

export function fetchProfilePrefsFromApi(options: ProfileApiOptions): Promise<ProfileApiResult> {
  return requestProfile(options)
}

export function updateProfilePrefsFromApi(
  options: ProfileApiOptions & { patch: ProfilePrefsPatch }
): Promise<ProfileApiResult> {
  return requestProfile(options, options.patch)
}
