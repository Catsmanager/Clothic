import type { SupabaseClient } from '@supabase/supabase-js'

// 데이터 store가 API 호출에 쓰는 "현재 접근 토큰"을 한곳에서 제공한다(S-03).
// 네이티브 모듈을 불러오지 않아 Node 테스트에서도 store와 함께 실행된다.

export type AuthMode = 'supabase' | 'server'

export interface AccessSession {
  accessToken: string
  userId: string
}

type AccessSessionProvider = () => Promise<AccessSession | null>

// EXPO_PUBLIC_AUTH_MODE=server일 때만 자체 서버 로그인을 쓴다. 그 외에는 기존 Supabase 로그인이다.
export function getAuthMode(raw: string | undefined = process.env.EXPO_PUBLIC_AUTH_MODE): AuthMode {
  return raw?.trim() === 'server' ? 'server' : 'supabase'
}

let serverProvider: AccessSessionProvider | null = null

// 서버 로그인 모드에서 authStore가 초기화할 때 등록한다.
export function setServerAccessSessionProvider(provider: AccessSessionProvider | null): void {
  serverProvider = provider
}

// 로그인하지 않았거나 세션을 확인할 수 없으면 null. Supabase 조회 예외는 호출한 store가 처리한다.
export async function getAccessSession(
  client: Pick<SupabaseClient, 'auth'>
): Promise<AccessSession | null> {
  if (getAuthMode() === 'server') return serverProvider ? serverProvider() : null
  const { data, error } = await client.auth.getSession()
  if (error || !data.session?.access_token) return null
  return { accessToken: data.session.access_token, userId: data.session.user.id }
}
