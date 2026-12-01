import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import test from 'node:test'
import { compileFunction } from 'node:vm'
import ts from 'typescript'

// 네이티브 SDK 경계만 대체하고 실제 store 소스와 Zustand를 실행한다.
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

const a = '71111111-1111-4111-8111-111111111111'
const b = '72222222-2222-4222-8222-222222222222'
const session = (id) => ({ access_token: `token-${id}`, user: { id } })
const profile = (id, daily, sleeping) => ({
  id,
  username: null,
  dailyReminderEnabled: daily,
  sleepingWardrobeEnabled: sleeping,
  createdAt: '2026-11-12T00:00:00Z',
})
const response = (value, status = 200) =>
  new Response(JSON.stringify(value), {
    status,
    headers: { 'content-type': 'application/json' },
  })
function deferred() {
  let resolve
  const promise = new Promise((done) => {
    resolve = done
  })
  return { promise, resolve }
}
const tick = () => new Promise((done) => setTimeout(done, 0))

// 사용자별 프로필을 들고 있는 가짜 서버. handler로 개별 응답을 바꿀 수 있다.
function setup(t, { handler, getSession, legacy } = {}) {
  const oldUrl = process.env.EXPO_PUBLIC_CLOTHIC_API_URL
  const oldFetch = globalThis.fetch
  process.env.EXPO_PUBLIC_CLOTHIC_API_URL = 'http://server.test/'
  const server = new Map([
    [a, { daily: false, sleeping: true }],
    [b, { daily: true, sleeping: false }],
  ])
  const requests = []
  const serve = async (url, init) => {
    const user = init.headers.Authorization.replace('Bearer token-', '')
    const row = server.get(user)
    if (init.method === 'PATCH') {
      const body = JSON.parse(init.body)
      if (body.dailyReminderEnabled !== undefined) row.daily = body.dailyReminderEnabled
      if (body.sleepingWardrobeEnabled !== undefined) row.sleeping = body.sleepingWardrobeEnabled
    }
    return response(profile(user, row.daily, row.sleeping))
  }
  globalThis.fetch = async (url, init) => {
    requests.push({ url, method: init.method, body: init.body && JSON.parse(init.body), init })
    return (await handler?.(url, init, serve)) ?? serve(url, init)
  }
  t.after(() => {
    globalThis.fetch = oldFetch
    if (oldUrl === undefined) delete process.env.EXPO_PUBLIC_CLOTHIC_API_URL
    else process.env.EXPO_PUBLIC_CLOTHIC_API_URL = oldUrl
  })
  let current = session(a)
  const supabase = {
    auth: {
      getSession: getSession ?? (async () => ({ data: { session: current }, error: null })),
      getUser: async () => ({ data: { user: current?.user ?? null } }),
    },
    from: (table) => {
      if (!legacy) assert.fail(`서버 설정 시 직접 ${table} 접근 없음`)
      return legacy(table)
    },
  }
  const { useNotificationPrefsStore: store } = loadStore('../stores/notificationPrefsStore.ts', {
    '../lib/supabase': { supabase },
  })
  store.getState().reset()
  return {
    store,
    server,
    requests,
    switchUser: (next) => {
      current = next
      store.getState().reset()
    },
  }
}

const prefs = (store) => {
  const { dailyReminder, sleepingWardrobe, loading } = store.getState()
  return { dailyReminder, sleepingWardrobe, loading }
}

test('조회는 토큰으로 본인 프로필을 GET하고 두 설정을 반영한다', { timeout: 1000 }, async (t) => {
  const fixture = setup(t)
  await fixture.store.getState().fetchPrefs()
  assert.deepEqual(prefs(fixture.store), {
    dailyReminder: false,
    sleepingWardrobe: true,
    loading: false,
  })
  assert.equal(fixture.requests.length, 1)
  const [request] = fixture.requests
  assert.equal(request.url, 'http://server.test/api/profile')
  assert.equal(request.method, 'GET')
  assert.equal(request.init.headers.Authorization, `Bearer token-${a}`)
  assert.equal(request.init.body, undefined)
})

test(
  '조회 실패·연결 오류·다른 사용자·형식 오류·세션 없음은 값을 바꾸지 않고 로딩을 끝낸다',
  { timeout: 1000 },
  async (t) => {
    let next
    let hasSession = true
    const fixture = setup(t, {
      getSession: async () => ({ data: { session: hasSession ? session(a) : null } }),
      handler: async () => {
        if (next instanceof Error) throw next
        return next
      },
    })
    const initial = prefs(fixture.store)
    for (next of [
      response({}, 500),
      response({}, 404),
      response({}, 401),
      new Error('offline'),
      response(profile(b, false, true)),
      response({ ...profile(a, false, true), dailyReminderEnabled: 'false' }),
      response([profile(a, false, true)]),
    ]) {
      await fixture.store.getState().fetchPrefs()
      assert.deepEqual(prefs(fixture.store), initial)
    }
    hasSession = false
    const before = fixture.requests.length
    await fixture.store.getState().fetchPrefs()
    assert.equal(fixture.requests.length, before)
    assert.deepEqual(prefs(fixture.store), initial)
  }
)

test(
  '변경은 해당 설정 한 필드만 PATCH하고 재로그인 뒤 재조회에서도 유지된다',
  { timeout: 1000 },
  async (t) => {
    const fixture = setup(t)
    await fixture.store.getState().fetchPrefs()
    await fixture.store.getState().updatePref('dailyReminder', true)
    await fixture.store.getState().updatePref('sleepingWardrobe', false)
    const patches = fixture.requests.filter((request) => request.method === 'PATCH')
    assert.deepEqual(
      patches.map((request) => request.body),
      [{ dailyReminderEnabled: true }, { sleepingWardrobeEnabled: false }]
    )
    assert.equal(patches[0].init.headers['Content-Type'], 'application/json')
    // 로그아웃(초기화) 뒤 다시 로그인해 조회하면 서버 값이 복원된다.
    fixture.switchUser(null)
    assert.deepEqual(prefs(fixture.store), {
      dailyReminder: true,
      sleepingWardrobe: false,
      loading: false,
    })
    fixture.switchUser(session(a))
    fixture.server.get(a).daily = true
    await fixture.store.getState().fetchPrefs()
    assert.deepEqual(prefs(fixture.store), {
      dailyReminder: true,
      sleepingWardrobe: false,
      loading: false,
    })
    assert.deepEqual(fixture.server.get(b), { daily: true, sleeping: false })
  }
)

test(
  '변경 실패·연결 오류·값 불일치는 확인된 값으로 되돌리고 재시도할 수 있다',
  { timeout: 1000 },
  async (t) => {
    let next = null
    const fixture = setup(t, {
      handler: async (_url, init) => {
        if (init.method !== 'PATCH' || next === null) return null
        if (next instanceof Error) throw next
        return next
      },
    })
    await fixture.store.getState().fetchPrefs()
    for (next of [
      response({}, 500),
      new Error('offline'),
      response({}, 401),
      response(profile(a, false, true)),
      response(profile(b, true, true)),
    ]) {
      await fixture.store.getState().updatePref('dailyReminder', true)
      assert.equal(fixture.store.getState().dailyReminder, false)
    }
    next = null
    await fixture.store.getState().updatePref('dailyReminder', true)
    assert.equal(fixture.store.getState().dailyReminder, true)
    assert.equal(fixture.server.get(a).daily, true)
  }
)

test(
  '빠른 연속 변경은 순서대로 보내고 마지막 실패 시 앞선 성공 값으로 되돌린다',
  { timeout: 1000 },
  async (t) => {
    const holds = []
    const fixture = setup(t, {
      handler: async (url, init, serve) => {
        if (init.method !== 'PATCH') return null
        const hold = deferred()
        holds.push({ hold, run: () => serve(url, init) })
        return hold.promise
      },
    })
    await fixture.store.getState().fetchPrefs()
    const first = fixture.store.getState().updatePref('dailyReminder', true)
    const second = fixture.store.getState().updatePref('dailyReminder', false)
    const third = fixture.store.getState().updatePref('dailyReminder', true)
    assert.equal(fixture.store.getState().dailyReminder, true)
    for (let index = 0; index < 3; index++) {
      for (let wait = 0; holds.length <= index && wait < 50; wait++) await tick()
      assert.equal(holds.length, index + 1, `${index + 1}번째 요청이 순서대로 전송되지 않았다`)
      const { hold, run } = holds[index]
      hold.resolve(index < 2 ? await run() : response({}, 500))
    }
    await Promise.all([first, second, third])
    assert.deepEqual(
      fixture.requests.filter((r) => r.method === 'PATCH').map((r) => r.body),
      [
        { dailyReminderEnabled: true },
        { dailyReminderEnabled: false },
        { dailyReminderEnabled: true },
      ]
    )
    assert.equal(fixture.store.getState().dailyReminder, false)
    assert.equal(fixture.server.get(a).daily, false)
  }
)

test(
  '변경 대기 중 재조회는 진행 중 값을 유지하고 완료 뒤 재조회는 서버 값을 따른다',
  { timeout: 1000 },
  async (t) => {
    const held = deferred()
    let release
    const fixture = setup(t, {
      handler: async (url, init, serve) => {
        if (init.method !== 'PATCH') return null
        release = () => serve(url, init)
        return held.promise
      },
    })
    await fixture.store.getState().fetchPrefs()
    const pending = fixture.store.getState().updatePref('sleepingWardrobe', false)
    for (let wait = 0; !release && wait < 50; wait++) await tick()
    await fixture.store.getState().fetchPrefs()
    assert.equal(fixture.store.getState().sleepingWardrobe, false)
    held.resolve(await release())
    await pending
    await fixture.store.getState().fetchPrefs()
    assert.equal(fixture.store.getState().sleepingWardrobe, false)
    assert.equal(fixture.server.get(a).sleeping, false)
  }
)

test(
  '계정 전환 뒤 이전 사용자의 늦은 조회·변경 응답은 새 사용자 값에 반영되지 않는다',
  { timeout: 1000 },
  async (t) => {
    const heldGet = deferred()
    const heldPatch = deferred()
    let gets = 0
    let patchStarted = false
    const fixture = setup(t, {
      handler: async (_url, init) => {
        if (init.method === 'PATCH') {
          patchStarted = true
          return heldPatch.promise
        }
        if (gets++ === 0) return heldGet.promise
        return null
      },
    })
    const loading = fixture.store.getState().fetchPrefs()
    for (let wait = 0; gets === 0 && wait < 50; wait++) await tick()
    assert.equal(gets, 1, '첫 조회가 전송되지 않았다')
    const updating = fixture.store.getState().updatePref('sleepingWardrobe', false)
    for (let wait = 0; !patchStarted && wait < 50; wait++) await tick()
    fixture.switchUser(session(b))
    await fixture.store.getState().fetchPrefs()
    heldGet.resolve(response(profile(a, false, true)))
    heldPatch.resolve(response({}, 500))
    await Promise.all([loading, updating])
    assert.deepEqual(prefs(fixture.store), {
      dailyReminder: true,
      sleepingWardrobe: false,
      loading: false,
    })
  }
)

test(
  '서버 주소가 없으면 기존 직접 조회·수정을 유지하고 예외도 되돌린다',
  { timeout: 1000 },
  async (t) => {
    let fail = true
    const updates = []
    const fixture = setup(t, {
      legacy: (table) => {
        assert.equal(table, 'profiles')
        const query = {
          select: () => query,
          eq: () => query,
          single: async () => ({
            data: { daily_reminder_enabled: false, sleeping_wardrobe_enabled: true },
          }),
          update: (patch) => ({
            eq: async () => {
              updates.push(patch)
              if (fail) throw new Error('legacy unavailable')
              return { error: null }
            },
          }),
        }
        return query
      },
    })
    delete process.env.EXPO_PUBLIC_CLOTHIC_API_URL
    await fixture.store.getState().fetchPrefs()
    assert.equal(fixture.store.getState().dailyReminder, false)
    await fixture.store.getState().updatePref('dailyReminder', true)
    assert.equal(fixture.store.getState().dailyReminder, false)
    fail = false
    await fixture.store.getState().updatePref('dailyReminder', true)
    assert.equal(fixture.store.getState().dailyReminder, true)
    assert.deepEqual(updates, [{ daily_reminder_enabled: true }, { daily_reminder_enabled: true }])
    assert.equal(fixture.requests.length, 0)
  }
)
