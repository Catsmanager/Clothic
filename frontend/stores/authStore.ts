import { create } from 'zustand'
import { Platform } from 'react-native'
import * as WebBrowser from 'expo-web-browser'
import * as Linking from 'expo-linking'
import * as AppleAuthentication from 'expo-apple-authentication'
import * as Crypto from 'expo-crypto'
import { supabase } from '../lib/supabase'
import { getAuthMode, setServerAccessSessionProvider } from '../lib/authSession'
import {
  createServerAuth,
  getServerApiBaseUrl,
  type ServerAuth,
  type ServerSession,
} from '../lib/serverAuth'
import { serverSessionStorage } from '../lib/serverSessionStorage'
import { isOnboardingDone, setOnboardingDone } from '../lib/onboarding'
import { useItemStore } from './itemStore'
import { useNotificationPrefsStore } from './notificationPrefsStore'
import { useNotificationStore } from './notificationStore'
import { useOutfitStore } from './outfitStore'

// 인증 액션 결과: 화면에서 에러 메시지 표시에 사용한다.
type AuthResult = { error: string | null }
type SignUpResult = AuthResult & { needsEmailConfirmation?: boolean }
// 서버 로그인 모드에서 비밀번호는 맞지만 이메일 확인이 남은 계정(S-10)이면 needsEmailVerification=true.
type SignInResult = AuthResult & { needsEmailVerification?: boolean }
// 코드 재설정 결과: 비밀번호는 바뀌었지만 이어진 로그인이 실패하면 signedIn=false.
type PasswordResetResult = AuthResult & { signedIn?: boolean }
// 콜백 결과: 비밀번호 재설정(recovery) 링크면 recovery=true로 알려 새 비밀번호 화면으로 보낸다.
type AuthCallbackResult = AuthResult & { recovery?: boolean }

function getUrlParam(url: string, key: string): string | null {
  const sections = [url.split('?')[1]?.split('#')[0], url.split('#')[1]].filter(
    (section): section is string => Boolean(section)
  )

  for (const section of sections) {
    const pairs = section.split('&')
    for (const pair of pairs) {
      const [rawKey, rawValue] = pair.split('=')
      if (decodeURIComponent(rawKey ?? '') === key) {
        return decodeURIComponent((rawValue ?? '').replace(/\+/g, ' '))
      }
    }
  }

  return null
}

// 화면이 쓰는 최소 로그인 정보. Supabase Session/User도 이 형태를 만족한다.
export interface AuthUser {
  id: string
  email?: string | null
  created_at?: string
}

export interface AuthSession {
  access_token: string
  user: AuthUser
}

// 서버 로그인 모드에서 아직 옮기지 않은 기능(S-05·S-06)과 Supabase 전용 경로.
const SERVER_MODE_UNSUPPORTED = '서버 로그인에서는 아직 지원하지 않는 기능이에요.'
// 메일 코드 확인은 서버 로그인 모드에서만 쓴다. Supabase 모드는 메일 링크를 쓴다.
const SERVER_ONLY_CODE = '이 로그인 방식에서는 메일의 링크로 확인해주세요.'

interface AuthState {
  session: AuthSession | null
  user: AuthUser | null
  // 온보딩 완료 여부(SecureStore에서 복원). 인증 가드의 분기에 사용한다.
  onboardingDone: boolean
  // 앱 시작 시 SecureStore에 저장된 세션·온보딩 플래그 복원이 끝났는지 여부.
  // (인증 가드가 복원 완료 전 라우팅하지 않도록 사용)
  initialized: boolean

  initialize: () => Promise<void>
  completeOnboarding: () => Promise<void>
  signUpWithEmail: (email: string, password: string) => Promise<SignUpResult>
  signInWithEmail: (email: string, password: string) => Promise<SignInResult>
  // 서버 로그인 모드 전용(S-10): 확인을 기다리는 이메일, 코드 확인(성공하면 로그인), 코드 재발송.
  getPendingVerificationEmail: () => string | null
  verifyEmailCode: (code: string) => Promise<AuthResult>
  resendEmailVerification: () => Promise<AuthResult>
  signInWithKakao: () => Promise<AuthResult>
  signInWithApple: () => Promise<AuthResult>
  sendPasswordReset: (email: string) => Promise<AuthResult>
  updatePassword: (newPassword: string) => Promise<AuthResult>
  // 서버 로그인 모드 전용(S-04): 메일로 받은 6자리 코드로 비밀번호를 바꾸고 새 비밀번호로 로그인한다.
  resetPasswordWithCode: (
    email: string,
    code: string,
    newPassword: string
  ) => Promise<PasswordResetResult>
  handleAuthCallback: (url: string) => Promise<AuthCallbackResult>
  signOut: () => Promise<AuthResult>
  deleteAccount: () => Promise<AuthResult>
}

let authSubscription: { unsubscribe: () => void } | null = null
let serverAuth: ServerAuth | null = null

function getServerAuth(): ServerAuth {
  if (!serverAuth) {
    serverAuth = createServerAuth({ baseUrl: getServerApiBaseUrl(), storage: serverSessionStorage })
  }
  return serverAuth
}

function toAuthSession(session: ServerSession | null): AuthSession | null {
  if (!session) return null
  return { access_token: session.accessToken, user: { id: session.userId, email: session.email } }
}

const isServerMode = () => getAuthMode() === 'server'

function resetUserScopedStores(): void {
  useOutfitStore.getState().reset()
  useItemStore.getState().reset()
  useNotificationStore.getState().reset()
  useNotificationPrefsStore.getState().reset()
}

export const useAuthStore = create<AuthState>((set, get) => ({
  session: null,
  user: null,
  onboardingDone: false,
  initialized: false,

  // 저장된 세션·온보딩 플래그를 복원하고 이후 인증 상태 변화를 구독한다.
  // root layout에서 1회만 호출한다.
  initialize: async () => {
    if (isServerMode()) {
      const auth = getServerAuth()
      setServerAccessSessionProvider(() => auth.getAccessSession())
      if (!authSubscription) {
        // 로그인·갱신·만료·로그아웃 모두 이 경로로 반영한다. 다른 사용자로 바뀌거나 세션이 끝나면
        // 이전 사용자의 데이터를 비운다(복원 직후 null → user는 유지).
        authSubscription = {
          unsubscribe: auth.subscribe((next) => {
            const previousUserId = get().user?.id ?? null
            const nextSession = toAuthSession(next)
            if (previousUserId !== null && previousUserId !== (nextSession?.user.id ?? null)) {
              resetUserScopedStores()
            }
            set({ session: nextSession, user: nextSession?.user ?? null })
          }),
        }
      }
      try {
        const [restored, onboardingDone] = await Promise.all([auth.restore(), isOnboardingDone()])
        const session = toAuthSession(restored)
        set({ session, user: session?.user ?? null, onboardingDone, initialized: true })
      } catch {
        set({ initialized: true })
      }
      return
    }

    try {
      const [{ data }, onboardingDone] = await Promise.all([
        supabase.auth.getSession(),
        isOnboardingDone(),
      ])
      set({
        session: data.session,
        user: data.session?.user ?? null,
        onboardingDone,
        initialized: true,
      })
    } catch {
      set({ initialized: true })
    }

    if (authSubscription) return

    const { data } = supabase.auth.onAuthStateChange((_event, session) => {
      const previousUserId = get().user?.id ?? null
      const nextUserId = session?.user.id ?? null

      // null → user는 앱 시작 시 저장된 세션을 복원하는 정상 흐름이므로 유지한다.
      // 이미 로그인한 사용자가 로그아웃하거나 다른 계정으로 바뀔 때만 사용자별 데이터를 비운다.
      if (previousUserId !== null && previousUserId !== nextUserId) {
        resetUserScopedStores()
      }
      set({ session, user: session?.user ?? null })
    })
    authSubscription = data.subscription
  },

  // 온보딩 완료 처리: SecureStore에 저장하고 메모리 상태도 갱신한다.
  completeOnboarding: async () => {
    await setOnboardingDone()
    set({ onboardingDone: true })
  },

  signUpWithEmail: async (email, password) => {
    if (isServerMode()) {
      // 서버 가입은 메일로 받은 코드를 확인해야 로그인된다(S-10, verifyEmailCode).
      const { error } = await getServerAuth().signUp(email, password)
      return error ? { error } : { error: null, needsEmailConfirmation: true }
    }
    const redirectTo = Linking.createURL('auth/callback')
    const { data, error } = await supabase.auth.signUp({
      email,
      password,
      options: { emailRedirectTo: redirectTo },
    })
    if (error) return { error: error.message }

    if (data.session) {
      set({ session: data.session, user: data.session.user })
      return { error: null, needsEmailConfirmation: false }
    }

    return { error: null, needsEmailConfirmation: true }
  },

  signInWithEmail: async (email, password) => {
    if (isServerMode()) return getServerAuth().signIn(email, password)
    const { data, error } = await supabase.auth.signInWithPassword({ email, password })
    if (error) return { error: error.message }
    if (data.session) set({ session: data.session, user: data.session.user })
    return { error: null }
  },

  getPendingVerificationEmail: () =>
    isServerMode() ? getServerAuth().getPendingVerificationEmail() : null,

  verifyEmailCode: async (code) => {
    if (!isServerMode()) return { error: SERVER_ONLY_CODE }
    return getServerAuth().verifyEmail(code)
  },

  resendEmailVerification: async () => {
    if (!isServerMode()) return { error: SERVER_ONLY_CODE }
    return getServerAuth().resendEmailVerification()
  },

  // 카카오 OAuth: 외부 브라우저에서 인증 후 리다이렉트된 code를 세션으로 교환한다.
  // 사전 설정 필요(docs/auth/KAKAO_OAUTH.md): Supabase Kakao provider + 카카오 디벨로퍼스 앱.
  signInWithKakao: async () => {
    if (isServerMode()) return { error: SERVER_MODE_UNSUPPORTED }
    const redirectTo = Linking.createURL('auth/callback')

    const { data, error } = await supabase.auth.signInWithOAuth({
      provider: 'kakao',
      options: { redirectTo, skipBrowserRedirect: true },
    })
    if (error) return { error: error.message }
    if (!data.url) return { error: 'OAuth 인증 URL을 받지 못했습니다.' }

    const result = await WebBrowser.openAuthSessionAsync(data.url, redirectTo)
    // 사용자가 인증창을 닫으면 success가 아니다 → 에러 없이 종료(취소).
    if (result.type !== 'success') return { error: null }

    // Kakao OAuth도 이메일 인증 링크와 같은 callback 처리 경로를 사용한다.
    return get().handleAuthCallback(result.url)
  },

  // Apple 네이티브 로그인(iOS): identityToken을 Supabase에 넘겨 세션을 만든다.
  // 재생 공격 방지를 위해 raw nonce를 SHA256 해시해 Apple에 보내고,
  // Supabase에는 raw nonce를 전달한다(Supabase가 토큰의 해시와 대조).
  // 사전 설정 필요: Apple Developer "Sign in with Apple" + Supabase Apple provider.
  signInWithApple: async () => {
    if (isServerMode()) return { error: SERVER_MODE_UNSUPPORTED }
    try {
      if (Platform.OS !== 'ios') {
        return { error: 'Apple 로그인은 iOS 기기에서만 사용할 수 있습니다.' }
      }

      const available = await AppleAuthentication.isAvailableAsync()
      if (!available) {
        return { error: '이 기기에서는 Apple 로그인을 사용할 수 없습니다.' }
      }

      const rawNonce = Crypto.randomUUID()
      const hashedNonce = await Crypto.digestStringAsync(
        Crypto.CryptoDigestAlgorithm.SHA256,
        rawNonce
      )

      const credential = await AppleAuthentication.signInAsync({
        requestedScopes: [
          AppleAuthentication.AppleAuthenticationScope.FULL_NAME,
          AppleAuthentication.AppleAuthenticationScope.EMAIL,
        ],
        nonce: hashedNonce,
      })
      if (!credential.identityToken) {
        return { error: 'Apple 인증 토큰을 받지 못했습니다.' }
      }

      // 세션 교환 성공 시 onAuthStateChange가 store의 session/user를 갱신한다.
      const { error } = await supabase.auth.signInWithIdToken({
        provider: 'apple',
        token: credential.identityToken,
        nonce: rawNonce,
      })
      return { error: error?.message ?? null }
    } catch (e) {
      // 사용자가 시트를 닫으면 취소 → 에러 없이 종료.
      if (e && typeof e === 'object' && 'code' in e && e.code === 'ERR_REQUEST_CANCELED') {
        return { error: null }
      }
      return { error: e instanceof Error ? e.message : 'Apple 로그인에 실패했습니다.' }
    }
  },

  // 비밀번호 재설정 메일 발송. 메일의 링크는 auth/callback으로 돌아온다.
  // PKCE 흐름에선 Supabase verify 리다이렉트가 type=recovery를 떨구므로,
  // redirect_to에 intent=recovery 표식을 직접 심어 콜백에서 재설정 흐름을 구분한다.
  // 서버 로그인 모드는 링크 대신 6자리 코드를 보낸다(S-04, resetPasswordWithCode로 이어짐).
  sendPasswordReset: async (email) => {
    if (isServerMode()) return getServerAuth().requestPasswordReset(email)
    const redirectTo = Linking.createURL('auth/callback', { queryParams: { intent: 'recovery' } })
    const { error } = await supabase.auth.resetPasswordForEmail(email, { redirectTo })
    return { error: error?.message ?? null }
  },

  // 새 비밀번호 설정. recovery 세션이 열린 상태에서 호출한다.
  updatePassword: async (newPassword) => {
    if (isServerMode()) return { error: SERVER_MODE_UNSUPPORTED }
    const { error } = await supabase.auth.updateUser({ password: newPassword })
    return { error: error?.message ?? null }
  },

  resetPasswordWithCode: async (email, code, newPassword) => {
    if (!isServerMode())
      return { error: '이 로그인 방식에서는 메일 링크로 비밀번호를 재설정해주세요.' }
    const auth = getServerAuth()
    const { error } = await auth.confirmPasswordReset(email, code, newPassword)
    if (error) return { error }
    // 서버가 기존 로그인을 모두 끝냈으므로 새 비밀번호로 다시 로그인한다. 실패해도 비밀번호 변경은 완료다.
    const signIn = await auth.signIn(email, newPassword)
    return { error: null, signedIn: signIn.error === null }
  },

  handleAuthCallback: async (url) => {
    if (isServerMode()) return { error: SERVER_MODE_UNSUPPORTED }
    const callbackError = getUrlParam(url, 'error_description') ?? getUrlParam(url, 'error')
    if (callbackError) return { error: callbackError }

    // 비밀번호 재설정 링크면 새 비밀번호 입력 화면으로 보내기 위해 표시한다.
    // type=recovery는 implicit 흐름, intent=recovery는 PKCE 흐름(우리가 심은 표식)에서 잡힌다.
    const recovery =
      getUrlParam(url, 'type') === 'recovery' || getUrlParam(url, 'intent') === 'recovery'

    const code = getUrlParam(url, 'code')
    if (code) {
      const { data, error } = await supabase.auth.exchangeCodeForSession(code)
      if (error) return { error: error.message }
      set({ session: data.session, user: data.session?.user ?? null })
      return { error: null, recovery }
    }

    const accessToken = getUrlParam(url, 'access_token')
    const refreshToken = getUrlParam(url, 'refresh_token')
    if (accessToken && refreshToken) {
      const { data, error } = await supabase.auth.setSession({
        access_token: accessToken,
        refresh_token: refreshToken,
      })
      if (error) return { error: error.message }
      set({ session: data.session, user: data.session?.user ?? null })
      return { error: null, recovery }
    }

    return { error: '이메일 인증 정보를 앱에서 확인하지 못했습니다.' }
  },

  signOut: async () => {
    if (isServerMode()) {
      // 기기 세션은 항상 지운다. 서버의 갱신 토큰 폐기 실패는 로그아웃을 막지 않는다.
      await getServerAuth().signOut()
      resetUserScopedStores()
      set({ session: null, user: null })
      return { error: null }
    }
    const { error } = await supabase.auth.signOut({ scope: 'local' })
    if (error) return { error: error.message }

    // signOut 실패 시 Supabase의 로컬 세션은 여전히 유효할 수 있다. 성공이 확정된 뒤에만
    // 앱 인증 상태를 비워야 이전 세션이 백그라운드 fetch를 다시 허용하지 않는다.
    resetUserScopedStores()
    set({ session: null, user: null })
    return { error: null }
  },

  // 계정 영구 삭제: Edge Function(delete-account)이 데이터+auth 계정을 삭제한다.
  // 성공 시 무효해진 로컬 세션을 정리한다(scope: 'local' — 서버 재호출 없이 토큰 제거).
  deleteAccount: async () => {
    if (isServerMode()) {
      const { error } = await getServerAuth().deleteAccount()
      if (error) return { error }
      resetUserScopedStores()
      set({ session: null, user: null })
      return { error: null }
    }
    const { error } = await supabase.functions.invoke('delete-account')
    if (error) return { error: error.message }
    resetUserScopedStores()
    set({ session: null, user: null })
    await supabase.auth.signOut({ scope: 'local' })
    return { error: null }
  },
}))
