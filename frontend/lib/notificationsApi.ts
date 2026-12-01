// Spring Boot 서버의 본인 알림 API 호출. 서버 주소가 설정된 경우에만 notificationStore가 사용한다.
// 응답 형식만 검사하고, 알 수 없는 type 제외·빈 아이콘 대체는 기존처럼 store가 판단한다.

export const NOTIFICATIONS_API_TIMEOUT_MS = 10_000

export interface NotificationApiRow {
  id: string
  type: string
  icon: string | null
  title: string
  body: string
  read: boolean
  createdAt: string
}

interface NotificationsApiOptions {
  baseUrl: string
  accessToken: string
  fetchImpl?: typeof fetch
  timeoutMs?: number
}

export function getNotificationsApiBaseUrl(
  raw: string | undefined = process.env.EXPO_PUBLIC_CLOTHIC_API_URL
): string | null {
  return raw?.trim().replace(/\/+$/, '') || null
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function parseRow(value: unknown): NotificationApiRow | null {
  if (!isRecord(value)) return null
  const { id, type, icon, title, body, read, createdAt } = value
  if (
    typeof id !== 'string' ||
    typeof type !== 'string' ||
    !(icon === null || typeof icon === 'string') ||
    typeof title !== 'string' ||
    typeof body !== 'string' ||
    typeof read !== 'boolean' ||
    typeof createdAt !== 'string'
  ) {
    return null
  }
  return { id, type, icon, title, body, read, createdAt }
}

// 한 행이라도 형식이 깨지면 응답 전체를 거부한다.
export function parseNotificationsResponse(payload: unknown): NotificationApiRow[] | null {
  if (!Array.isArray(payload)) return null
  const rows: NotificationApiRow[] = []
  for (const entry of payload) {
    const row = parseRow(entry)
    if (!row) return null
    rows.push(row)
  }
  return rows
}

export async function fetchOwnedNotificationsFromApi({
  baseUrl,
  accessToken,
  fetchImpl = fetch,
  timeoutMs = NOTIFICATIONS_API_TIMEOUT_MS,
}: NotificationsApiOptions): Promise<
  { rows: NotificationApiRow[]; error: null } | { rows: null; error: string }
> {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), timeoutMs)
  try {
    const response = await fetchImpl(`${baseUrl}/api/notifications`, {
      method: 'GET',
      headers: { Authorization: `Bearer ${accessToken}`, Accept: 'application/json' },
      signal: controller.signal,
    })
    if (response.status === 401) {
      return { rows: null, error: '로그인이 만료되었어요. 다시 로그인해주세요.' }
    }
    if (!response.ok) {
      return { rows: null, error: `알림을 불러오지 못했어요. (${response.status})` }
    }
    const rows = parseNotificationsResponse(await response.json())
    if (!rows) return { rows: null, error: '서버 응답 형식이 올바르지 않아요.' }
    return { rows, error: null }
  } catch {
    return {
      rows: null,
      error: controller.signal.aborted
        ? '알림 요청이 시간을 초과했어요. 다시 시도해주세요.'
        : '알림을 불러오지 못했어요. 다시 시도해주세요.',
    }
  } finally {
    clearTimeout(timer)
  }
}

// 본문 없는 쓰기·삭제 요청(204 기대). 실패 시 화면에 보여줄 문구를 돌려준다.
async function postAction(
  {
    baseUrl,
    accessToken,
    fetchImpl = fetch,
    timeoutMs = NOTIFICATIONS_API_TIMEOUT_MS,
  }: NotificationsApiOptions,
  path: string,
  failureText: string,
  method: 'POST' | 'DELETE' = 'POST'
): Promise<{ error: string | null }> {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), timeoutMs)
  try {
    const response = await fetchImpl(`${baseUrl}${path}`, {
      method,
      headers: { Authorization: `Bearer ${accessToken}` },
      signal: controller.signal,
    })
    if (response.status === 401) return { error: '로그인이 만료되었어요. 다시 로그인해주세요.' }
    // 이미 지워진 알림은 삭제된 결과와 같다.
    if (method === 'DELETE' && response.status === 404) return { error: null }
    if (!response.ok) return { error: `${failureText} (${response.status})` }
    return { error: null }
  } catch {
    return {
      error: controller.signal.aborted
        ? '알림 요청이 시간을 초과했어요. 다시 시도해주세요.'
        : `${failureText} 다시 시도해주세요.`,
    }
  } finally {
    clearTimeout(timer)
  }
}

export function markNotificationReadFromApi(
  options: NotificationsApiOptions & { notificationId: string }
): Promise<{ error: string | null }> {
  return postAction(
    options,
    `/api/notifications/${encodeURIComponent(options.notificationId)}/read`,
    '알림을 읽음으로 바꾸지 못했어요.'
  )
}

export function markAllNotificationsReadFromApi(
  options: NotificationsApiOptions
): Promise<{ error: string | null }> {
  return postAction(options, '/api/notifications/read-all', '알림을 모두 읽음으로 바꾸지 못했어요.')
}

export function deleteNotificationFromApi(
  options: NotificationsApiOptions & { notificationId: string }
): Promise<{ error: string | null }> {
  return postAction(
    options,
    `/api/notifications/${encodeURIComponent(options.notificationId)}`,
    '알림을 삭제하지 못했어요.',
    'DELETE'
  )
}
