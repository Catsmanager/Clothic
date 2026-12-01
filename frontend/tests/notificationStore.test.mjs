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

// F-16: 읽음 처리 서버 전환
const reads = (store) => store.getState().notifications.map((item) => [item.id, item.read])

test(
  '개별 읽음은 본인 알림 읽음 경로로 본문 없이 POST하고 해당 알림만 바꾼다',
  { timeout: 1000 },
  async (t) => {
    const fixture = setup(t, {
      fetchImpl: async (_url, init) =>
        init.method === 'POST'
          ? new Response(null, { status: 204 })
          : response([row('n1'), row('n2')]),
    })
    await fixture.store.getState().fetchNotifications()
    await fixture.store.getState().markRead('n1')
    const post = fixture.requests.find((request) => request.init.method === 'POST')
    assert.equal(post.url, 'http://server.test/api/notifications/n1/read')
    assert.equal(post.init.headers.Authorization, `Bearer token-${a}`)
    assert.equal(post.init.body, undefined)
    assert.deepEqual(reads(fixture.store), [
      ['n1', true],
      ['n2', false],
    ])
    assert.equal(fixture.store.getState().error, null)
  }
)

test(
  '개별 읽음 실패·없는 알림·만료·연결 오류는 읽지 않음으로 되돌리고 재시도할 수 있다',
  { timeout: 1000 },
  async (t) => {
    let next
    const fixture = setup(t, {
      fetchImpl: async (_url, init) => {
        if (init.method !== 'POST') return response([row('n1')])
        if (next instanceof Error) throw next
        return next
      },
    })
    await fixture.store.getState().fetchNotifications()
    for (next of [response({}, 500), response({}, 404), response({}, 401), new Error('offline')]) {
      await fixture.store.getState().markRead('n1')
      assert.deepEqual(reads(fixture.store), [['n1', false]])
      assert.ok(fixture.store.getState().error)
    }
    next = new Response(null, { status: 204 })
    await fixture.store.getState().markRead('n1')
    assert.deepEqual(reads(fixture.store), [['n1', true]])
  }
)

test(
  '전체 읽음은 read-all 경로를 쓰고 실패하면 각 알림의 확인된 값으로 되돌린다',
  { timeout: 1000 },
  async (t) => {
    let next = response({}, 500)
    const fixture = setup(t, {
      fetchImpl: async (url, init) => {
        if (init.method !== 'POST') return response([row('n1'), row('n2', { read: true })])
        assert.equal(url, 'http://server.test/api/notifications/read-all')
        return next
      },
    })
    await fixture.store.getState().fetchNotifications()
    await fixture.store.getState().markAllRead()
    assert.deepEqual(reads(fixture.store), [
      ['n1', false],
      ['n2', true],
    ])
    assert.ok(fixture.store.getState().error)
    next = new Response(null, { status: 204 })
    await fixture.store.getState().markAllRead()
    assert.deepEqual(reads(fixture.store), [
      ['n1', true],
      ['n2', true],
    ])
  }
)

test(
  '읽음 대기 중 재조회는 읽음 값을 유지하고 완료 뒤 재조회는 서버 값을 따른다',
  { timeout: 1000 },
  async (t) => {
    const held = deferred()
    let serverRead = false
    let posted = false
    const fixture = setup(t, {
      fetchImpl: async (_url, init) => {
        if (init.method === 'POST') {
          posted = true
          return held.promise
        }
        return response([row('n1', { read: serverRead })])
      },
    })
    await fixture.store.getState().fetchNotifications()
    const pending = fixture.store.getState().markRead('n1')
    for (let wait = 0; !posted && wait < 50; wait++) await new Promise((d) => setTimeout(d, 0))
    await fixture.store.getState().fetchNotifications()
    assert.deepEqual(reads(fixture.store), [['n1', true]])
    serverRead = true
    held.resolve(new Response(null, { status: 204 }))
    await pending
    await fixture.store.getState().fetchNotifications()
    assert.deepEqual(reads(fixture.store), [['n1', true]])
  }
)

test(
  '계정 전환 뒤 이전 사용자의 늦은 읽음 실패는 새 목록을 바꾸지 않는다',
  { timeout: 1000 },
  async (t) => {
    const held = deferred()
    let posted = false
    const fixture = setup(t, {
      fetchImpl: async (_url, init) => {
        if (init.method === 'POST') {
          posted = true
          return held.promise
        }
        return response([row(init.headers.Authorization.endsWith(a) ? 'mine-a' : 'mine-b')])
      },
    })
    await fixture.store.getState().fetchNotifications()
    const pending = fixture.store.getState().markRead('mine-a')
    for (let wait = 0; !posted && wait < 50; wait++) await new Promise((d) => setTimeout(d, 0))
    fixture.switchUser(session(b))
    await fixture.store.getState().fetchNotifications()
    held.resolve(response({}, 500))
    await pending
    assert.deepEqual(reads(fixture.store), [['mine-b', false]])
    assert.equal(fixture.store.getState().error, null)
  }
)

test(
  '서버 주소가 없으면 기존 직접 읽음 쓰기를 유지하고 예외도 되돌린다',
  { timeout: 1000 },
  async (t) => {
    let fail = true
    const writes = []
    const fixture = setup(t, {
      legacy: () => ({
        update: (patch) => ({
          eq: async (key, value) => {
            writes.push([patch, key, value])
            if (fail) throw new Error('legacy unavailable')
            return { error: null }
          },
        }),
      }),
    })
    delete process.env.EXPO_PUBLIC_CLOTHIC_API_URL
    const item = { ...row('n1'), time: '방금 전' }
    fixture.store.setState({ notifications: [item] })
    await fixture.store.getState().markRead('n1')
    assert.deepEqual(reads(fixture.store), [['n1', false]])
    fail = false
    await fixture.store.getState().markRead('n1')
    await fixture.store.getState().markAllRead()
    assert.deepEqual(reads(fixture.store), [['n1', true]])
    assert.deepEqual(writes, [
      [{ read: true }, 'id', 'n1'],
      [{ read: true }, 'id', 'n1'],
      [{ read: true }, 'read', false],
    ])
    assert.equal(fixture.requests.length, 0)
  }
)

// F-17: 삭제 서버 전환
const unread = (store) => store.getState().notifications.filter((item) => !item.read).length

test(
  '삭제는 본인 알림 경로로 본문 없이 DELETE하고 목록·미읽음 수를 갱신한다',
  { timeout: 1000 },
  async (t) => {
    const fixture = setup(t, {
      fetchImpl: async (_url, init) =>
        init.method === 'DELETE'
          ? new Response(null, { status: 204 })
          : response([row('n1'), row('n2'), row('n3', { read: true })]),
    })
    await fixture.store.getState().fetchNotifications()
    assert.equal(unread(fixture.store), 2)
    await fixture.store.getState().removeNotification('n1')
    const request = fixture.requests.find((value) => value.init.method === 'DELETE')
    assert.equal(request.url, 'http://server.test/api/notifications/n1')
    assert.equal(request.init.headers.Authorization, `Bearer token-${a}`)
    assert.equal(request.init.body, undefined)
    assert.deepEqual(ids(fixture.store), ['n2', 'n3'])
    assert.equal(unread(fixture.store), 1)
    assert.equal(fixture.store.getState().error, null)
  }
)

test('이미 없는 알림(404)은 삭제된 것으로 보고 목록에서 제거한다', { timeout: 1000 }, async (t) => {
  const fixture = setup(t, {
    fetchImpl: async (_url, init) =>
      init.method === 'DELETE' ? response({}, 404) : response([row('n1')]),
  })
  await fixture.store.getState().fetchNotifications()
  await fixture.store.getState().removeNotification('n1')
  assert.deepEqual(ids(fixture.store), [])
  assert.equal(fixture.store.getState().error, null)
})

test(
  '삭제 실패·만료·연결 오류·세션 없음은 원래 자리와 읽음 상태로 복원하고 재시도할 수 있다',
  { timeout: 1000 },
  async (t) => {
    let next
    let hasSession = true
    const fixture = setup(t, {
      getSession: async () => ({ data: { session: hasSession ? session(a) : null } }),
      fetchImpl: async (_url, init) => {
        if (init.method !== 'DELETE')
          return response([row('n1'), row('n2', { read: true }), row('n3')])
        if (next instanceof Error) throw next
        return next
      },
    })
    await fixture.store.getState().fetchNotifications()
    const before = reads(fixture.store)
    for (next of [response({}, 500), response({}, 401), new Error('offline')]) {
      await fixture.store.getState().removeNotification('n2')
      assert.deepEqual(reads(fixture.store), before)
      assert.ok(fixture.store.getState().error)
    }
    hasSession = false
    await fixture.store.getState().removeNotification('n2')
    assert.deepEqual(reads(fixture.store), before)
    assert.equal(fixture.store.getState().error, '로그인이 필요해요.')
    hasSession = true
    next = new Response(null, { status: 204 })
    await fixture.store.getState().removeNotification('n2')
    assert.deepEqual(ids(fixture.store), ['n1', 'n3'])
  }
)

test(
  '삭제 뒤 늦은 목록·이전 상태 재조회는 삭제한 알림을 되살리지 않는다',
  { timeout: 1000 },
  async (t) => {
    const held = deferred()
    const started = deferred()
    let gets = 0
    const fixture = setup(t, {
      fetchImpl: async (_url, init) => {
        if (init.method === 'DELETE') return new Response(null, { status: 204 })
        if (gets++ === 1) {
          started.resolve()
          return held.promise
        }
        return response([row('n1'), row('n2')])
      },
    })
    await fixture.store.getState().fetchNotifications()
    const late = fixture.store.getState().fetchNotifications()
    await started.promise
    await fixture.store.getState().removeNotification('n1')
    held.resolve(response([row('n1'), row('n2')]))
    await late
    assert.deepEqual(ids(fixture.store), ['n2'])
    await fixture.store.getState().fetchNotifications()
    assert.deepEqual(ids(fixture.store), ['n2'])
  }
)

test(
  '계정 전환 뒤 이전 사용자의 늦은 삭제 실패는 새 목록에 복원되지 않는다',
  { timeout: 1000 },
  async (t) => {
    const held = deferred()
    let deleting = false
    const fixture = setup(t, {
      fetchImpl: async (_url, init) => {
        if (init.method === 'DELETE') {
          deleting = true
          return held.promise
        }
        return response([row(init.headers.Authorization.endsWith(a) ? 'mine-a' : 'mine-b')])
      },
    })
    await fixture.store.getState().fetchNotifications()
    const pending = fixture.store.getState().removeNotification('mine-a')
    for (let wait = 0; !deleting && wait < 50; wait++) await new Promise((d) => setTimeout(d, 0))
    fixture.switchUser(session(b))
    await fixture.store.getState().fetchNotifications()
    held.resolve(response({}, 500))
    await pending
    assert.deepEqual(ids(fixture.store), ['mine-b'])
    assert.equal(fixture.store.getState().error, null)
  }
)

test(
  '서버 주소가 없으면 기존 직접 삭제를 유지하고 예외도 복원한다',
  { timeout: 1000 },
  async (t) => {
    let fail = true
    const deletes = []
    const fixture = setup(t, {
      legacy: () => ({
        delete: () => ({
          eq: async (key, value) => {
            deletes.push([key, value])
            if (fail) throw new Error('legacy unavailable')
            return { error: null }
          },
        }),
      }),
    })
    delete process.env.EXPO_PUBLIC_CLOTHIC_API_URL
    const item = { ...row('n1'), time: '방금 전' }
    fixture.store.setState({ notifications: [item] })
    await fixture.store.getState().removeNotification('n1')
    assert.deepEqual(ids(fixture.store), ['n1'])
    assert.ok(fixture.store.getState().error)
    fail = false
    await fixture.store.getState().removeNotification('n1')
    assert.deepEqual(ids(fixture.store), [])
    assert.deepEqual(deletes, [
      ['id', 'n1'],
      ['id', 'n1'],
    ])
    assert.equal(fixture.requests.length, 0)
  }
)
