import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import test from 'node:test'
import { compileFunction } from 'node:vm'
import ts from 'typescript'

// 네이티브 SDK 경계만 대체하고 실제 authStore·outfitStore·serverAuth·authSession을 실행한다.
function loadStore(path, replacements) {
  const url = new URL(path, import.meta.url)
  const require = createRequire(url)
  const source = ts.transpileModule(readFileSync(url, 'utf8'), {
    compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 },
  }).outputText
  const module = { exports: {} }
  compileFunction(source, ['require', 'module', 'exports'], { filename: url.pathname })(
    (name) => (Object.hasOwn(replacements, name) ? replacements[name] : require(name)),
    module,
    module.exports
  )
  return module.exports
}

const A = '41111111-1111-4111-8111-aaaaaaaaaaaa'
const B = '42222222-2222-4222-8222-bbbbbbbbbbbb'
const UNSUPPORTED = '서버 로그인에서는 아직 지원하지 않는 기능이에요.'

const json = (value, status = 200) =>
  new Response(JSON.stringify(value), {
    status,
    headers: { 'content-type': 'application/json' },
  })
const tokens = (userId, n, expiresIn = 900) => ({
  userId,
  email: `${userId.slice(0, 2)}@test.local`,
  accessToken: `access-${userId}-${n}`,
  expiresIn,
  refreshToken: `refresh-${userId}-${n}`,
})
const storedSession = (userId, n, expiresAt) =>
  JSON.stringify({
    userId,
    email: 'me@test.local',
    accessToken: `access-${userId}-${n}`,
    refreshToken: `refresh-${userId}-${n}`,
    expiresAt,
  })

// 서버 모드 환경과 가짜 서버. route가 null을 돌려주면 기본 응답을 쓴다.
function setup(t, { stored = null, route, apiUrl = 'http://server.test' } = {}) {
  const old = {
    mode: process.env.EXPO_PUBLIC_AUTH_MODE,
    url: process.env.EXPO_PUBLIC_CLOTHIC_API_URL,
    fetch: globalThis.fetch,
  }
  process.env.EXPO_PUBLIC_AUTH_MODE = 'server'
  if (apiUrl === null) delete process.env.EXPO_PUBLIC_CLOTHIC_API_URL
  else process.env.EXPO_PUBLIC_CLOTHIC_API_URL = apiUrl
  const requests = []
  globalThis.fetch = async (url, init) => {
    const request = {
      path: url.replace('http://server.test', ''),
      method: init.method,
      token: init.headers.Authorization?.replace('Bearer ', '') ?? null,
      body: init.body === undefined ? undefined : JSON.parse(init.body),
    }
    requests.push(request)
    const routed = await route?.(request)
    if (routed) return routed
    if (request.path === '/api/auth/login') {
      return json(tokens(request.body.email.startsWith('b') ? B : A, 1))
    }
    if (request.path === '/api/auth/signup') return new Response(null, { status: 202 })
    if (request.path === '/api/auth/verify-email/confirm') return json(tokens(A, 1))
    if (request.path === '/api/auth/logout') return new Response(null, { status: 204 })
    if (request.path === '/api/account') return new Response(null, { status: 204 })
    if (request.path === '/api/outfits') return json([])
    return json({}, 404)
  }
  t.after(() => {
    globalThis.fetch = old.fetch
    for (const [key, value] of [
      ['EXPO_PUBLIC_AUTH_MODE', old.mode],
      ['EXPO_PUBLIC_CLOTHIC_API_URL', old.url],
    ]) {
      if (value === undefined) delete process.env[key]
      else process.env[key] = value
    }
  })

  let storedValue = stored
  const storage = {
    load: async () => storedValue,
    save: async (value) => {
      storedValue = value
    },
    clear: async () => {
      storedValue = null
    },
  }
  // Supabase는 서버 모드에서 쓰지 않아야 한다.
  const supabase = new Proxy(
    {},
    {
      get: (_target, key) => {
        throw new Error(`서버 모드에서 supabase.${String(key)} 사용`)
      },
    }
  )
  const resets = []
  const scoped = (name) => ({ getState: () => ({ reset: () => resets.push(name) }) })
  const { useOutfitStore: outfits } = loadStore('../stores/outfitStore.ts', {
    '../lib/supabase': { supabase },
  })
  const { useAuthStore: auth } = loadStore('../stores/authStore.ts', {
    '../lib/supabase': { supabase },
    '../lib/serverSessionStorage': { serverSessionStorage: storage },
    'react-native': { Platform: { OS: 'ios' } },
    'expo-web-browser': {},
    'expo-linking': {},
    'expo-apple-authentication': {},
    'expo-crypto': {},
    '../lib/onboarding': { isOnboardingDone: async () => true },
    './itemStore': { useItemStore: scoped('items') },
    './outfitStore': {
      useOutfitStore: {
        getState: () => ({
          reset: () => {
            resets.push('outfits')
            outfits.getState().reset()
          },
        }),
      },
    },
    './notificationStore': { useNotificationStore: scoped('notifications') },
    './notificationPrefsStore': { useNotificationPrefsStore: scoped('prefs') },
  })
  return {
    auth,
    outfits,
    requests,
    resets,
    stored: () => storedValue,
    state: () => {
      const { session, user, initialized } = auth.getState()
      return { userId: user?.id ?? null, hasSession: session !== null, initialized }
    },
  }
}

const flush = () => new Promise((done) => setTimeout(done, 0))

test('저장된 세션이 없으면 로그아웃 상태로 초기화를 끝낸다', { timeout: 1000 }, async (t) => {
  const f = setup(t)
  await f.auth.getState().initialize()
  assert.deepEqual(f.state(), { userId: null, hasSession: false, initialized: true })
  assert.equal(f.requests.length, 0)
})

test('저장된 세션을 복원하고 데이터 요청에 서버 접근 토큰을 쓴다', { timeout: 1000 }, async (t) => {
  const f = setup(t, { stored: storedSession(A, 1, Date.now() + 600_000) })
  await f.auth.getState().initialize()
  assert.deepEqual(f.state(), { userId: A, hasSession: true, initialized: true })
  assert.equal(f.auth.getState().user.email, 'me@test.local')
  await f.outfits.getState().fetchOutfits()
  const call = f.requests.find((r) => r.path === '/api/outfits')
  assert.equal(call.token, `access-${A}-1`)
  assert.equal(f.outfits.getState().error, null)
})

test(
  '만료된 세션 복원: 갱신 거절이면 로그아웃, 연결 실패면 세션을 유지하고 로딩은 끝난다',
  { timeout: 1000 },
  async (t) => {
    const rejected = setup(t, {
      stored: storedSession(A, 1, Date.now() - 1),
      route: (r) => (r.path === '/api/auth/refresh' ? json({}, 401) : null),
    })
    await rejected.auth.getState().initialize()
    assert.deepEqual(rejected.state(), { userId: null, hasSession: false, initialized: true })
    await flush()
    assert.equal(rejected.stored(), null)

    const offline = setup(t, {
      stored: storedSession(A, 1, Date.now() - 1),
      route: (r) => {
        if (r.path === '/api/auth/refresh') throw new Error('offline')
        if (r.path === '/api/outfits') throw new Error('offline')
        return null
      },
    })
    await offline.auth.getState().initialize()
    assert.deepEqual(offline.state(), { userId: A, hasSession: true, initialized: true })
    await offline.outfits.getState().fetchOutfits()
    assert.equal(offline.outfits.getState().loading, false)
    assert.ok(offline.outfits.getState().error)
  }
)

test(
  '이메일 가입은 코드 확인 뒤에 로그인되고, 이후 로그인은 서버로 처리한다',
  { timeout: 1000 },
  async (t) => {
    const f = setup(t)
    await f.auth.getState().initialize()
    assert.deepEqual(await f.auth.getState().signUpWithEmail('a@test.local', 'secret1'), {
      error: null,
      needsEmailConfirmation: true,
    })
    assert.deepEqual(f.state(), { userId: null, hasSession: false, initialized: true })
    assert.equal(f.auth.getState().getPendingVerificationEmail(), 'a@test.local')
    assert.deepEqual(await f.auth.getState().verifyEmailCode('123456'), { error: null })
    assert.equal(f.state().userId, A)
    await f.auth.getState().signOut()
    assert.deepEqual(await f.auth.getState().signInWithEmail('a@test.local', 'secret1'), {
      error: null,
    })
    assert.equal(f.state().userId, A)
    assert.ok(JSON.parse(f.stored()).refreshToken)
  }
)

test(
  '이메일을 확인하지 않은 계정의 로그인은 확인 화면으로 보낼 수 있게 알리고 로그인하지 않는다',
  { timeout: 1000 },
  async (t) => {
    const f = setup(t, {
      route: (r) => (r.path === '/api/auth/login' ? new Response(null, { status: 403 }) : null),
    })
    await f.auth.getState().initialize()
    const result = await f.auth.getState().signInWithEmail('a@test.local', 'secret1')
    assert.equal(result.needsEmailVerification, true)
    assert.deepEqual(f.state(), { userId: null, hasSession: false, initialized: true })
    assert.equal(f.auth.getState().getPendingVerificationEmail(), 'a@test.local')
  }
)

test('로그인 실패는 오류만 돌려주고 로그인 상태를 만들지 않는다', { timeout: 1000 }, async (t) => {
  const f = setup(t, {
    route: (r) => (r.path === '/api/auth/login' ? json({}, 401) : null),
  })
  await f.auth.getState().initialize()
  assert.deepEqual(await f.auth.getState().signInWithEmail('a@test.local', 'wrong!!'), {
    error: '이메일 또는 비밀번호가 올바르지 않아요.',
  })
  assert.deepEqual(f.state(), { userId: null, hasSession: false, initialized: true })
})

test(
  '계정 전환·로그아웃은 이전 사용자 데이터를 비우고 늦은 목록을 반영하지 않는다',
  { timeout: 1000 },
  async (t) => {
    let release
    const f = setup(t, {
      route: (r) => {
        if (r.path === '/api/outfits' && r.token === `access-${A}-1`) {
          return new Promise((done) => {
            release = () =>
              done(
                json([
                  {
                    id: '43333333-3333-4333-8333-333333333333',
                    userId: A,
                    date: '2026-11-12',
                    mood: null,
                    weather: null,
                    memo: null,
                    itemIds: [],
                    itemColors: {},
                    isFavorite: false,
                    createdAt: '2026-11-12T00:00:00Z',
                  },
                ])
              )
          })
        }
        return null
      },
    })
    await f.auth.getState().initialize()
    await f.auth.getState().signInWithEmail('a@test.local', 'secret1')
    f.outfits.setState({ outfits: [{ id: 'mine-a' }] })
    const late = f.outfits.getState().fetchOutfits()
    await flush()
    await f.auth.getState().signInWithEmail('b@test.local', 'secret1')
    assert.equal(f.state().userId, B)
    assert.deepEqual(f.outfits.getState().outfits, [])
    release()
    await late
    assert.deepEqual(f.outfits.getState().outfits, [])
    f.resets.length = 0
    await f.auth.getState().signOut()
    assert.deepEqual(f.state(), { userId: null, hasSession: false, initialized: true })
    assert.ok(f.resets.includes('items') && f.resets.includes('notifications'))
    assert.deepEqual(f.requests.at(-1), {
      path: '/api/auth/logout',
      method: 'POST',
      token: null,
      body: { refreshToken: `refresh-${B}-1` },
    })
    await flush()
    assert.equal(f.stored(), null)
  }
)

test(
  '사용 중 접근 토큰 갱신이 거절되면 로그아웃되고 데이터를 비우며 요청을 보내지 않는다',
  { timeout: 2000 },
  async (t) => {
    // 복원 때는 유효하고, 잠시 뒤 만료 임박(60초 이내)이 되는 세션.
    const f = setup(t, {
      stored: storedSession(A, 1, Date.now() + 60_000 + 150),
      route: (r) => (r.path === '/api/auth/refresh' ? json({}, 401) : null),
    })
    await f.auth.getState().initialize()
    assert.equal(f.state().userId, A)
    assert.equal(f.requests.length, 0)
    await new Promise((done) => setTimeout(done, 300))
    f.resets.length = 0
    await f.outfits.getState().fetchOutfits()
    assert.deepEqual(f.state(), { userId: null, hasSession: false, initialized: true })
    assert.ok(f.resets.includes('outfits'), '이전 사용자 데이터를 비운다')
    assert.equal(f.outfits.getState().loading, false)
    assert.equal(
      f.requests.filter((r) => r.path === '/api/outfits').length,
      0,
      '세션 없이 데이터 요청을 보내지 않는다'
    )
    await flush()
    assert.equal(f.stored(), null)
  }
)

test('계정 삭제는 서버 API로 처리하고 성공하면 로그아웃한다', { timeout: 1000 }, async (t) => {
  let fail = true
  const f = setup(t, {
    route: (r) => (r.path === '/api/account' && fail ? json({}, 500) : null),
  })
  await f.auth.getState().initialize()
  await f.auth.getState().signInWithEmail('a@test.local', 'secret1')
  assert.deepEqual(await f.auth.getState().deleteAccount(), {
    error: '계정을 삭제하지 못했어요. (500)',
  })
  assert.equal(f.state().userId, A)
  fail = false
  f.resets.length = 0
  assert.deepEqual(await f.auth.getState().deleteAccount(), { error: null })
  assert.deepEqual(f.state(), { userId: null, hasSession: false, initialized: true })
  assert.ok(f.resets.includes('outfits'))
  const call = f.requests.filter((r) => r.path === '/api/account').at(-1)
  assert.equal(call.method, 'DELETE')
  assert.equal(call.token, `access-${A}-1`)
})

test(
  '아직 옮기지 않은 소셜 로그인과 Supabase 전용 링크 경로는 Supabase를 부르지 않고 안내한다',
  { timeout: 1000 },
  async (t) => {
    const f = setup(t)
    await f.auth.getState().initialize()
    const state = f.auth.getState()
    for (const result of [
      await state.signInWithKakao(),
      await state.signInWithApple(),
      await state.updatePassword('secret2'),
      await state.handleAuthCallback('clothic://auth/callback?code=x'),
    ]) {
      assert.equal(result.error, UNSUPPORTED)
    }
    assert.equal(f.requests.length, 0)
  }
)

test(
  '비밀번호 재설정은 서버에 코드를 요청하고, 코드 확인 뒤 새 비밀번호로 로그인한다',
  { timeout: 1000 },
  async (t) => {
    const f = setup(t, {
      route: (r) =>
        r.path === '/api/auth/password-reset/request'
          ? new Response(null, { status: 202 })
          : r.path === '/api/auth/password-reset/confirm'
            ? new Response(null, { status: 204 })
            : null,
    })
    await f.auth.getState().initialize()
    const state = f.auth.getState()
    assert.deepEqual(await state.sendPasswordReset('a@test.local'), { error: null })
    assert.deepEqual(await state.resetPasswordWithCode('a@test.local', '012345', 'new secret'), {
      error: null,
      signedIn: true,
    })
    assert.deepEqual(
      f.requests.map((r) => [r.path, r.token, r.body]),
      [
        ['/api/auth/password-reset/request', null, { email: 'a@test.local' }],
        [
          '/api/auth/password-reset/confirm',
          null,
          { email: 'a@test.local', code: '012345', newPassword: 'new secret' },
        ],
        ['/api/auth/login', null, { email: 'a@test.local', password: 'new secret' }],
      ]
    )
    assert.deepEqual(f.state(), { userId: A, hasSession: true, initialized: true })
  }
)

test(
  '틀린 코드는 로그인을 시도하지 않고, 변경 뒤 로그인 실패는 비밀번호 변경 성공으로 알린다',
  { timeout: 1000 },
  async (t) => {
    let confirmStatus = 400
    const f = setup(t, {
      route: (r) =>
        r.path === '/api/auth/password-reset/confirm'
          ? new Response(null, { status: confirmStatus })
          : r.path === '/api/auth/login'
            ? new Response(null, { status: 503 })
            : null,
    })
    await f.auth.getState().initialize()
    const state = f.auth.getState()
    const wrong = await state.resetPasswordWithCode('a@test.local', '000000', 'new secret')
    assert.match(wrong.error, /코드가 올바르지 않거나 만료/)
    assert.equal(wrong.signedIn, undefined)
    assert.equal(f.requests.filter((r) => r.path === '/api/auth/login').length, 0)

    confirmStatus = 204
    assert.deepEqual(await state.resetPasswordWithCode('a@test.local', '111111', 'new secret'), {
      error: null,
      signedIn: false,
    })
    assert.deepEqual(f.state(), { userId: null, hasSession: false, initialized: true })
  }
)

test(
  '서버 주소가 없으면 초기화는 끝나고 로그인 시 설정 오류를 알린다',
  { timeout: 1000 },
  async (t) => {
    const f = setup(t, { apiUrl: null })
    await f.auth.getState().initialize()
    assert.deepEqual(f.state(), { userId: null, hasSession: false, initialized: true })
    const { error } = await f.auth.getState().signInWithEmail('a@test.local', 'secret1')
    assert.match(error, /EXPO_PUBLIC_CLOTHIC_API_URL/)
    assert.equal(f.requests.length, 0)
  }
)
