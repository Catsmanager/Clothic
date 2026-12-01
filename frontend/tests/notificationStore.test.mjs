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

const a = '61111111-1111-4111-8111-111111111111'
const b = '62222222-2222-4222-8222-222222222222'
const session = (id) => ({ access_token: `token-${id}`, user: { id } })
const row = (id, overrides = {}) => ({
  id,
  type: 'reminder',
  icon: 'bell',
  title: `제목 ${id}`,
  body: '본문',
  read: false,
  createdAt: '2026-11-12T00:00:00Z',
  ...overrides,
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

function setup(t, { fetchImpl, getSession, legacy } = {}) {
  const oldUrl = process.env.EXPO_PUBLIC_CLOTHIC_API_URL
  const oldFetch = globalThis.fetch
  process.env.EXPO_PUBLIC_CLOTHIC_API_URL = 'http://server.test'
  const requests = []
  globalThis.fetch = async (url, init) => {
    requests.push({ url, init })
    return (fetchImpl ?? (async () => response([row('n1')])))(url, init)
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
    },
    from: (table) => {
      if (!legacy) assert.fail(`서버 설정 시 직접 ${table} 접근 없음`)
      return legacy(table)
    },
  }
  const { useNotificationStore: store } = loadStore('../stores/notificationStore.ts', {
    '../lib/supabase': { supabase },
  })
  store.getState().reset()
  return {
    store,
    requests,
    switchUser: (next) => {
      current = next
      store.getState().reset()
    },
  }
}

const ids = (store) => store.getState().notifications.map((item) => item.id)

test(
  '조회는 토큰으로 본인 알림 경로를 GET하고 서버 순서·필드를 유지한다',
  { timeout: 1000 },
  async (t) => {
    const fixture = setup(t, {
      fetchImpl: async () =>
        response([
          row('new', { read: false }),
          row('legacy', { type: 'challenge' }),
          row('blank', { type: 'wardrobe', icon: '' }),
          row('nullicon', { type: 'system', icon: null, read: true }),
        ]),
    })
    await fixture.store.getState().fetchNotifications()
    const [request] = fixture.requests
    assert.equal(request.url, 'http://server.test/api/notifications')
    assert.equal(request.init.method, 'GET')
    assert.equal(request.init.headers.Authorization, `Bearer token-${a}`)
    const state = fixture.store.getState()
    assert.equal(state.loading, false)
    assert.equal(state.error, null)
    // 알 수 없는 type은 기존처럼 제외하고, 빈/누락 아이콘은 타입 기본 아이콘으로 바꾼다.
    assert.deepEqual(ids(fixture.store), ['new', 'blank', 'nullicon'])
    const [first, blank, nullIcon] = state.notifications
    assert.equal(first.icon, 'bell')
    assert.equal(first.title, '제목 new')
    assert.equal(first.createdAt, '2026-11-12T00:00:00Z')
    assert.equal(first.read, false)
    assert.notEqual(blank.icon, '')
    assert.ok(nullIcon.icon)
    assert.equal(nullIcon.read, true)
  }
)

test('빈 목록은 오류 없이 빈 상태로 끝난다', { timeout: 1000 }, async (t) => {
  const fixture = setup(t, { fetchImpl: async () => response([]) })
  await fixture.store.getState().fetchNotifications()
  assert.deepEqual(fixture.store.getState().notifications, [])
  assert.equal(fixture.store.getState().error, null)
  assert.equal(fixture.store.getState().loading, false)
})

test(
  '서버 오류·만료·연결 오류·형식 오류는 오류로 구분하고 기존 목록을 유지하며 재시도할 수 있다',
  { timeout: 1000 },
  async (t) => {
    let next = response([row('n1')])
    const fixture = setup(t, {
      fetchImpl: async () => {
        if (next instanceof Error) throw next
        return next
      },
    })
    await fixture.store.getState().fetchNotifications()
    for (next of [
      response({}, 500),
      response({}, 401),
      new Error('offline'),
      response({ items: [] }),
      response([row('n1'), { ...row('broken'), read: 'no' }]),
    ]) {
      await fixture.store.getState().fetchNotifications()
      const state = fixture.store.getState()
      assert.ok(state.error)
      assert.equal(state.loading, false)
      assert.deepEqual(ids(fixture.store), ['n1'])
    }
    next = response([row('n2'), row('n1')])
    await fixture.store.getState().fetchNotifications()
    assert.equal(fixture.store.getState().error, null)
    assert.deepEqual(ids(fixture.store), ['n2', 'n1'])
  }
)

test('세션이 없으면 요청하지 않고 오류로 끝낸다', { timeout: 1000 }, async (t) => {
  const fixture = setup(t, { getSession: async () => ({ data: { session: null } }) })
  await fixture.store.getState().fetchNotifications()
  assert.equal(fixture.requests.length, 0)
  assert.equal(fixture.store.getState().error, '로그인이 필요해요.')
  assert.equal(fixture.store.getState().loading, false)
})

test('계정 전환 뒤 이전 사용자의 늦은 목록은 반영되지 않는다', { timeout: 1000 }, async (t) => {
  const held = deferred()
  const started = deferred()
  let calls = 0
  const fixture = setup(t, {
    fetchImpl: async () => {
      if (calls++ === 0) {
        started.resolve()
        return held.promise
      }
      return response([row('mine-b')])
    },
  })
  const pending = fixture.store.getState().fetchNotifications()
  await started.promise
  fixture.switchUser(session(b))
  await fixture.store.getState().fetchNotifications()
  held.resolve(response([row('mine-a')]))
  await pending
  assert.deepEqual(ids(fixture.store), ['mine-b'])
  assert.equal(fixture.store.getState().loading, false)
})

test('중첩 조회는 마지막 요청 결과만 반영한다', { timeout: 1000 }, async (t) => {
  const held = deferred()
  const started = deferred()
  let calls = 0
  const fixture = setup(t, {
    fetchImpl: async () => {
      if (calls++ === 0) {
        started.resolve()
        return held.promise
      }
      return response([row('latest')])
    },
  })
  const first = fixture.store.getState().fetchNotifications()
  await started.promise
  await fixture.store.getState().fetchNotifications()
  held.resolve(response([row('stale')]))
  await first
  assert.deepEqual(ids(fixture.store), ['latest'])
})

test(
  '서버 주소가 없으면 기존 직접 조회를 유지하고 예외도 오류로 끝낸다',
  { timeout: 1000 },
  async (t) => {
    let fail = true
    const fixture = setup(t, {
      legacy: (table) => {
        assert.equal(table, 'notifications')
        const query = {
          select: () => query,
          order: () => query,
          then: (yes, no) => {
            if (fail) return Promise.reject(new Error('legacy unavailable')).then(yes, no)
            return Promise.resolve({
              data: [
                {
                  id: 'legacy-row',
                  user_id: a,
                  type: 'system',
                  icon: 'info',
                  title: '기존',
                  body: '본문',
                  read: false,
                  created_at: '2026-11-12T00:00:00Z',
                },
              ],
              error: null,
            }).then(yes, no)
          },
        }
        return query
      },
    })
    delete process.env.EXPO_PUBLIC_CLOTHIC_API_URL
    await fixture.store.getState().fetchNotifications()
    assert.ok(fixture.store.getState().error)
    assert.equal(fixture.store.getState().loading, false)
    fail = false
    await fixture.store.getState().fetchNotifications()
    assert.deepEqual(ids(fixture.store), ['legacy-row'])
    assert.equal(fixture.requests.length, 0)
  }
)
