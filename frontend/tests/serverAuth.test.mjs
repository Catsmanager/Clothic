import assert from 'node:assert/strict'
import test from 'node:test'
import {
  createServerAuth,
  parseStoredSession,
  REFRESH_MARGIN_MS,
  SERVER_AUTH_CONFIG_ERROR,
} from '../lib/serverAuth.ts'

const A = '51111111-1111-4111-8111-111111111111'
const B = '52222222-2222-4222-8222-222222222222'
const NOW = 1_800_000_000_000

const json = (value, status = 200) =>
  new Response(JSON.stringify(value), {
    status,
    headers: { 'content-type': 'application/json' },
  })
const empty = (status) => new Response(null, { status })
const tokens = (userId, n, expiresIn = 900) => ({
  userId,
  email: `${userId.slice(0, 2)}@test.local`,
  accessToken: `access-${n}`,
  expiresIn,
  refreshToken: `refresh-${n}`,
})
const stored = (userId, n, expiresAt) =>
  JSON.stringify({
    userId,
    email: 'me@test.local',
    accessToken: `access-${n}`,
    refreshToken: `refresh-${n}`,
    expiresAt,
  })
function deferred() {
  let resolve
  const promise = new Promise((done) => {
    resolve = done
  })
  return { promise, resolve }
}

function memoryStorage(initial = null) {
  const log = []
  let value = initial
  return {
    log,
    get value() {
      return value
    },
    load: async () => value,
    save: async (next) => {
      log.push('save')
      value = next
    },
    clear: async () => {
      log.push('clear')
      value = null
    },
  }
}

function setup({ handler, storage = memoryStorage(), baseUrl = 'http://server.test', clock } = {}) {
  const requests = []
  let time = clock ?? NOW
  const auth = createServerAuth({
    baseUrl,
    storage,
    now: () => time,
    fetchImpl: async (url, init) => {
      const request = {
        url,
        method: init.method,
        headers: init.headers,
        body: init.body === undefined ? undefined : JSON.parse(init.body),
      }
      requests.push(request)
      return handler(request)
    },
  })
  const seen = []
  auth.subscribe((session) => seen.push(session?.userId ?? null))
  return {
    auth,
    storage,
    requests,
    seen,
    advance: (ms) => {
      time += ms
    },
  }
}

test('로그인은 자격 정보를 보내고 세션을 저장·알리며 접근 토큰을 제공한다', async () => {
  const f = setup({ handler: () => json(tokens(A, 1)) })
  assert.deepEqual(await f.auth.signIn('me@test.local', 'secret1'), { error: null })
  assert.equal(f.requests[0].url, 'http://server.test/api/auth/login')
  assert.equal(f.requests[0].method, 'POST')
  assert.deepEqual(f.requests[0].body, { email: 'me@test.local', password: 'secret1' })
  assert.equal(f.requests[0].headers.Authorization, undefined)
  assert.deepEqual(f.seen, [A])
  await f.auth.flush()
  assert.deepEqual(parseStoredSession(f.storage.value), {
    userId: A,
    email: '51@test.local',
    accessToken: 'access-1',
    refreshToken: 'refresh-1',
    expiresAt: NOW + 900_000,
  })
  assert.deepEqual(await f.auth.getAccessSession(), { accessToken: 'access-1', userId: A })
  assert.equal(f.requests.length, 1)
})

test('로그인·가입 실패는 세션을 만들지 않고 화면용 문구를 돌려준다', async () => {
  let next
  const f = setup({
    handler: () => {
      if (next instanceof Error) throw next
      return next
    },
  })
  const cases = [
    ['signIn', json({}, 401), '이메일 또는 비밀번호가 올바르지 않아요.'],
    ['signIn', json({}, 400), '이메일과 비밀번호를 확인해주세요.'],
    ['signIn', json({}, 404), '서버에서 이메일 로그인을 사용할 수 없어요.'],
    ['signIn', json({}, 503), '로그인하지 못했어요. (503)'],
    ['signIn', new Error('offline'), '서버에 연결하지 못했어요. 잠시 후 다시 시도해주세요.'],
    ['signIn', json({ ...tokens(A, 1), accessToken: '' }), '서버 응답 형식이 올바르지 않아요.'],
    ['signUp', json({}, 409), '이미 가입한 이메일이에요.'],
    ['signUp', json({}, 400), '이메일 형식과 비밀번호(6자 이상)를 확인해주세요.'],
    ['signUp', json({}, 503), '지금은 메일을 보낼 수 없어요. 잠시 후 다시 시도해주세요.'],
    ['signUp', json(tokens(A, 1), 200), '회원가입하지 못했어요. (200)'],
  ]
  for (const [method, response, message] of cases) {
    next = response
    assert.deepEqual(await f.auth[method]('me@test.local', 'secret1'), { error: message })
  }
  assert.equal(f.auth.getSession(), null)
  assert.deepEqual(f.seen, [])
  await f.auth.flush()
  assert.equal(f.storage.value, null)
})

test('가입(202)은 세션 없이 확인을 기다리고, 코드 확인이 성공하면 로그인한다', async () => {
  const f = setup({
    handler: (r) =>
      r.url.endsWith('/api/auth/signup')
        ? empty(202)
        : r.url.endsWith('/verify-email/confirm')
          ? json(tokens(A, 1))
          : empty(404),
  })
  assert.equal(f.auth.getPendingVerificationEmail(), null)
  assert.deepEqual(await f.auth.signUp('new@test.local', 'secret1'), { error: null })
  assert.equal(f.requests[0].url, 'http://server.test/api/auth/signup')
  assert.equal(f.auth.getSession(), null, '확인 전에는 세션이 없다')
  assert.deepEqual(f.seen, [])
  assert.equal(f.auth.getPendingVerificationEmail(), 'new@test.local')

  assert.deepEqual(await f.auth.verifyEmail('012345'), { error: null })
  assert.deepEqual(f.requests[1].body, {
    email: 'new@test.local',
    password: 'secret1',
    code: '012345',
  })
  assert.equal(f.requests[1].headers.Authorization, undefined)
  assert.equal(f.auth.getSession().userId, A)
  assert.deepEqual(f.seen, [A])
  assert.equal(f.auth.getPendingVerificationEmail(), null, '확인 후에는 대기 정보를 지운다')
  await f.auth.flush()
  assert.equal(parseStoredSession(f.storage.value).userId, A)
})

test('미확인 계정 로그인(403)은 확인 대기로 바꾸고, 틀린 코드·재발송·대기 없음 상태를 알린다', async () => {
  const statuses = { confirm: [400, 404], request: [202, 503] }
  const f = setup({
    handler: (r) =>
      r.url.endsWith('/api/auth/login')
        ? empty(403)
        : r.url.endsWith('/verify-email/confirm')
          ? empty(statuses.confirm.shift())
          : empty(statuses.request.shift()),
  })
  assert.deepEqual(await f.auth.verifyEmail('123456'), {
    error: '가입 또는 로그인을 다시 진행해주세요.',
  })
  assert.deepEqual(await f.auth.resendEmailVerification(), {
    error: '가입 또는 로그인을 다시 진행해주세요.',
  })
  assert.equal(f.requests.length, 0, '대기 정보가 없으면 요청하지 않는다')

  const result = await f.auth.signIn('me@test.local', 'secret1')
  assert.equal(result.needsEmailVerification, true)
  assert.match(result.error, /이메일 확인이 필요해요/)
  assert.equal(f.auth.getSession(), null)
  assert.equal(f.auth.getPendingVerificationEmail(), 'me@test.local')

  assert.match((await f.auth.verifyEmail('000000')).error, /코드가 올바르지 않거나 만료/)
  assert.match((await f.auth.verifyEmail('000000')).error, /사용할 수 없어요/)
  assert.deepEqual(await f.auth.resendEmailVerification(), { error: null })
  assert.match((await f.auth.resendEmailVerification()).error, /메일을 보낼 수 없어요/)
  assert.deepEqual(
    f.requests.slice(1).map((r) => [r.url.replace('http://server.test', ''), r.body]),
    [
      [
        '/api/auth/verify-email/confirm',
        { email: 'me@test.local', password: 'secret1', code: '000000' },
      ],
      [
        '/api/auth/verify-email/confirm',
        { email: 'me@test.local', password: 'secret1', code: '000000' },
      ],
      ['/api/auth/verify-email/request', { email: 'me@test.local' }],
      ['/api/auth/verify-email/request', { email: 'me@test.local' }],
    ]
  )
  assert.equal(
    f.auth.getPendingVerificationEmail(),
    'me@test.local',
    '실패해도 다시 입력할 수 있다'
  )
  assert.deepEqual(f.seen, [])
})

test('서버 주소가 없으면 요청하지 않고 설정 오류를 알린다', async () => {
  const f = setup({ baseUrl: null, handler: () => assert.fail('요청 없음') })
  assert.deepEqual(await f.auth.signIn('a@b.c', 'secret1'), { error: SERVER_AUTH_CONFIG_ERROR })
  assert.deepEqual(await f.auth.signUp('a@b.c', 'secret1'), { error: SERVER_AUTH_CONFIG_ERROR })
  assert.deepEqual(await f.auth.deleteAccount(), { error: SERVER_AUTH_CONFIG_ERROR })
  assert.equal(await f.auth.restore(), null)
})

test('복원: 유효한 세션은 요청 없이, 만료가 가까운 세션은 갱신해서 돌려준다', async () => {
  const fresh = setup({
    storage: memoryStorage(stored(A, 1, NOW + REFRESH_MARGIN_MS + 1000)),
    handler: () => assert.fail('요청 없음'),
  })
  assert.equal((await fresh.auth.restore()).accessToken, 'access-1')

  const expiring = setup({
    storage: memoryStorage(stored(A, 1, NOW - 1)),
    handler: (request) => {
      assert.equal(request.url, 'http://server.test/api/auth/refresh')
      assert.deepEqual(request.body, { refreshToken: 'refresh-1' })
      return json(tokens(A, 2))
    },
  })
  const restored = await expiring.auth.restore()
  assert.equal(restored.accessToken, 'access-2')
  await expiring.auth.flush()
  assert.equal(parseStoredSession(expiring.storage.value).refreshToken, 'refresh-2')
})

test('복원: 갱신 거절(401)은 세션을 지우고, 연결 실패·서버 오류는 세션을 유지한다', async () => {
  const rejected = setup({
    storage: memoryStorage(stored(A, 1, NOW - 1)),
    handler: () => json({}, 401),
  })
  assert.equal(await rejected.auth.restore(), null)
  await rejected.auth.flush()
  assert.equal(rejected.storage.value, null)

  for (const failure of [new Error('offline'), json({}, 503)]) {
    const offline = setup({
      storage: memoryStorage(stored(A, 1, NOW - 1)),
      handler: () => {
        if (failure instanceof Error) throw failure
        return failure
      },
    })
    const kept = await offline.auth.restore()
    assert.equal(kept.userId, A)
    // 다음 요청에서 다시 갱신을 시도하고, 실패하면 기존 토큰을 넘겨 요청 자체가 오류를 보고하게 한다.
    assert.deepEqual(await offline.auth.getAccessSession(), { accessToken: 'access-1', userId: A })
    assert.equal(offline.requests.length, 2)
  }
})

test('복원: 깨진 저장값·저장소 예외는 로그아웃 상태로 시작한다', async () => {
  for (const raw of ['not-json', '{}', JSON.stringify({ userId: A })]) {
    const f = setup({ storage: memoryStorage(raw), handler: () => assert.fail('요청 없음') })
    assert.equal(await f.auth.restore(), null)
    await f.auth.flush()
    assert.equal(f.storage.value, null)
  }
  const broken = memoryStorage()
  broken.load = async () => {
    throw new Error('keychain locked')
  }
  const f = setup({ storage: broken, handler: () => assert.fail('요청 없음') })
  assert.equal(await f.auth.restore(), null)
})

test('만료가 가까운 동시 요청은 갱신을 한 번만 보내고 같은 새 토큰을 받는다', async () => {
  const held = deferred()
  const f = setup({
    handler: (request) => (request.url.endsWith('/login') ? json(tokens(A, 1)) : held.promise),
  })
  await f.auth.signIn('me@test.local', 'secret1')
  f.advance(900_000 - REFRESH_MARGIN_MS + 1)
  const pending = [f.auth.getAccessSession(), f.auth.getAccessSession(), f.auth.getAccessSession()]
  held.resolve(json(tokens(A, 2)))
  const results = await Promise.all(pending)
  assert.equal(f.requests.filter((r) => r.url.endsWith('/refresh')).length, 1)
  assert.deepEqual(results, Array(3).fill({ accessToken: 'access-2', userId: A }))
})

test('사용 중 갱신 거절(401)은 세션을 끝내고 구독자에게 알린다', async () => {
  const f = setup({
    handler: (request) => (request.url.endsWith('/login') ? json(tokens(A, 1)) : json({}, 401)),
  })
  await f.auth.signIn('me@test.local', 'secret1')
  f.advance(900_000)
  assert.equal(await f.auth.getAccessSession(), null)
  assert.deepEqual(f.seen, [A, null])
  await f.auth.flush()
  assert.equal(f.storage.value, null)
})

test('로그아웃 뒤 도착한 갱신 응답은 세션을 되살리지 않는다', async () => {
  const held = deferred()
  const f = setup({
    handler: (request) => {
      if (request.url.endsWith('/login')) return json(tokens(A, 1))
      if (request.url.endsWith('/refresh')) return held.promise
      return empty(204)
    },
  })
  await f.auth.signIn('me@test.local', 'secret1')
  f.advance(900_000)
  const pending = f.auth.getAccessSession()
  await f.auth.signOut()
  held.resolve(json(tokens(A, 2)))
  assert.equal(await pending, null)
  assert.equal(f.auth.getSession(), null)
  await f.auth.flush()
  assert.equal(f.storage.value, null)
  assert.deepEqual(f.storage.log, ['save', 'clear'])
})

test('갱신 중 다른 계정으로 로그인하면 이전 사용자의 갱신 결과를 쓰지 않는다', async () => {
  const held = deferred()
  let logins = 0
  const f = setup({
    handler: (request) => {
      if (request.url.endsWith('/login')) return json(logins++ === 0 ? tokens(A, 1) : tokens(B, 9))
      return held.promise
    },
  })
  await f.auth.signIn('a@test.local', 'secret1')
  f.advance(900_000)
  const pending = f.auth.getAccessSession()
  await f.auth.signIn('b@test.local', 'secret1')
  held.resolve(json(tokens(A, 2)))
  assert.equal(await pending, null)
  assert.equal(f.auth.getSession().userId, B)
  assert.deepEqual(f.seen, [A, B])
})

test('로그아웃은 서버 응답과 관계없이 기기 세션을 지우고 갱신 토큰 폐기를 요청한다', async () => {
  let fail = false
  const f = setup({
    handler: (request) => {
      if (request.url.endsWith('/login')) return json(tokens(A, 1))
      if (fail) throw new Error('offline')
      return empty(204)
    },
  })
  await f.auth.signIn('me@test.local', 'secret1')
  fail = true
  await f.auth.signOut()
  const logout = f.requests.at(-1)
  assert.equal(logout.url, 'http://server.test/api/auth/logout')
  assert.deepEqual(logout.body, { refreshToken: 'refresh-1' })
  assert.equal(f.auth.getSession(), null)
  assert.deepEqual(f.seen, [A, null])
  assert.equal(await f.auth.getAccessSession(), null)
})

test('계정 삭제는 접근 토큰으로 DELETE하고 성공·이미 없음이면 세션을 끝낸다', async () => {
  for (const status of [204, 404]) {
    const f = setup({
      handler: (request) => (request.url.endsWith('/login') ? json(tokens(A, 1)) : empty(status)),
    })
    await f.auth.signIn('me@test.local', 'secret1')
    assert.deepEqual(await f.auth.deleteAccount(), { error: null })
    const call = f.requests.at(-1)
    assert.equal(call.url, 'http://server.test/api/account')
    assert.equal(call.method, 'DELETE')
    assert.equal(call.headers.Authorization, 'Bearer access-1')
    assert.equal(call.body, undefined)
    assert.equal(f.auth.getSession(), null)
  }
})

test('계정 삭제 실패는 세션을 유지하고 이유를 알린다', async () => {
  let next
  const f = setup({
    handler: (request) => {
      if (request.url.endsWith('/login')) return json(tokens(A, 1))
      if (next instanceof Error) throw next
      return next
    },
  })
  await f.auth.signIn('me@test.local', 'secret1')
  for (const [response, message] of [
    [json({}, 500), '계정을 삭제하지 못했어요. (500)'],
    [json({}, 401), '로그인이 만료되었어요. 다시 로그인한 뒤 시도해주세요.'],
    [new Error('offline'), '서버에 연결하지 못했어요. 잠시 후 다시 시도해주세요.'],
  ]) {
    next = response
    assert.deepEqual(await f.auth.deleteAccount(), { error: message })
    assert.equal(f.auth.getSession().userId, A)
  }
  await f.auth.signOut()
  assert.deepEqual(await f.auth.deleteAccount(), { error: '로그인이 필요해요.' })
})

test('비밀번호 재설정 요청·확인은 토큰 없이 보내고 상태별 안내를 돌려준다', async () => {
  const statuses = { request: [202, 400, 503, 500], confirm: [204, 400, 404, 500] }
  const f = setup({
    handler: (r) =>
      empty(r.url.endsWith('/request') ? statuses.request.shift() : statuses.confirm.shift()),
  })
  assert.deepEqual(await f.auth.requestPasswordReset('me@test.local'), { error: null })
  assert.match((await f.auth.requestPasswordReset('bad')).error, /이메일 형식/)
  assert.match((await f.auth.requestPasswordReset('me@test.local')).error, /보낼 수 없어요/)
  assert.match((await f.auth.requestPasswordReset('me@test.local')).error, /\(500\)/)

  assert.deepEqual(await f.auth.confirmPasswordReset('me@test.local', '123456', 'new secret'), {
    error: null,
  })
  assert.match(
    (await f.auth.confirmPasswordReset('me@test.local', '000000', 'new secret')).error,
    /코드가 올바르지 않거나 만료/
  )
  assert.match(
    (await f.auth.confirmPasswordReset('me@test.local', '000000', 'new secret')).error,
    /사용할 수 없어요/
  )
  assert.match(
    (await f.auth.confirmPasswordReset('me@test.local', '000000', 'new secret')).error,
    /\(500\)/
  )

  assert.deepEqual(
    f.requests
      .slice(0, 1)
      .concat(f.requests.slice(4, 5))
      .map((r) => [r.url, r.headers.Authorization, r.body]),
    [
      ['http://server.test/api/auth/password-reset/request', undefined, { email: 'me@test.local' }],
      [
        'http://server.test/api/auth/password-reset/confirm',
        undefined,
        { email: 'me@test.local', code: '123456', newPassword: 'new secret' },
      ],
    ]
  )
  assert.deepEqual(f.seen, [], '재설정 확인만으로는 세션을 만들지 않는다')
})

test('비밀번호 재설정은 연결 실패와 서버 주소 미설정을 구분해 알린다', async () => {
  const offline = setup({
    handler: () => {
      throw new TypeError('network')
    },
  })
  assert.match(
    (await offline.auth.requestPasswordReset('me@test.local')).error,
    /연결하지 못했어요/
  )
  assert.match(
    (await offline.auth.confirmPasswordReset('me@test.local', '123456', 'new secret')).error,
    /연결하지 못했어요/
  )
  const unconfigured = setup({ baseUrl: null, handler: () => empty(202) })
  assert.deepEqual(await unconfigured.auth.requestPasswordReset('me@test.local'), {
    error: SERVER_AUTH_CONFIG_ERROR,
  })
  assert.deepEqual(
    await unconfigured.auth.confirmPasswordReset('me@test.local', '123456', 'new secret'),
    { error: SERVER_AUTH_CONFIG_ERROR }
  )
  assert.equal(unconfigured.requests.length, 0)
})
