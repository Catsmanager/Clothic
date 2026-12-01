import { create } from 'zustand'
import { supabase } from '../lib/supabase'
import {
  fetchProfilePrefsFromApi,
  getProfileApiBaseUrl,
  updateProfilePrefsFromApi,
} from '../lib/profileApi'

interface NotificationPrefs {
  dailyReminder: boolean
  sleepingWardrobe: boolean
}

interface NotificationPrefsState extends NotificationPrefs {
  loading: boolean
  fetchPrefs: () => Promise<void>
  updatePref: (key: keyof NotificationPrefs, value: boolean) => Promise<void>
  reset: () => void
}

let storeGeneration = 0
let fetchSequence = 0
let mutationSequence = 0
const mutationVersions = new Map<keyof NotificationPrefs, number>()
const mutationQueues = new Map<keyof NotificationPrefs, Promise<void>>()
const pendingValues = new Map<keyof NotificationPrefs, { version: number; value: boolean }>()
const confirmedValues = new Map<keyof NotificationPrefs, boolean>()

function beginMutation(key: keyof NotificationPrefs): number {
  const version = (mutationSequence += 1)
  mutationVersions.set(key, version)
  return version
}

async function enqueueMutation<T>(
  key: keyof NotificationPrefs,
  operation: () => Promise<T>
): Promise<T> {
  const previous = mutationQueues.get(key) ?? Promise.resolve()
  const queued = previous.then(operation, operation)
  const completion = queued.then(
    () => undefined,
    () => undefined
  )
  mutationQueues.set(key, completion)

  try {
    return await queued
  } finally {
    if (mutationQueues.get(key) === completion) mutationQueues.delete(key)
  }
}

export const useNotificationPrefsStore = create<NotificationPrefsState>((set, get) => ({
  dailyReminder: true,
  sleepingWardrobe: false,
  loading: false,

  reset: () => {
    storeGeneration += 1
    fetchSequence += 1
    mutationVersions.clear()
    mutationQueues.clear()
    pendingValues.clear()
    confirmedValues.clear()
    set({ dailyReminder: true, sleepingWardrobe: false, loading: false })
  },

  fetchPrefs: async () => {
    const generation = storeGeneration
    const requestSequence = (fetchSequence += 1)
    set({ loading: true })
    const isStale = () => generation !== storeGeneration || requestSequence !== fetchSequence
    let loaded: NotificationPrefs | null = null
    try {
      // 서버 주소 설정 시 토큰 사용자의 프로필을 조회한다. 미설정 시 기존 직접 조회를 유지한다.
      const baseUrl = getProfileApiBaseUrl()
      if (baseUrl) {
        const { data } = await supabase.auth.getSession()
        if (isStale()) return
        const currentSession = data.session
        if (currentSession?.access_token) {
          const result = await fetchProfilePrefsFromApi({
            baseUrl,
            accessToken: currentSession.access_token,
            userId: currentSession.user.id,
          })
          if (result.prefs) {
            loaded = {
              dailyReminder: result.prefs.dailyReminderEnabled,
              sleepingWardrobe: result.prefs.sleepingWardrobeEnabled,
            }
          }
        }
      } else {
        const {
          data: { user },
        } = await supabase.auth.getUser()
        if (isStale()) return
        if (user) {
          const { data } = await supabase
            .from('profiles')
            .select('daily_reminder_enabled, sleeping_wardrobe_enabled')
            .eq('id', user.id)
            .single()
          if (data) {
            loaded = {
              dailyReminder: data.daily_reminder_enabled,
              sleepingWardrobe: data.sleeping_wardrobe_enabled,
            }
          }
        }
      }
    } catch {
      loaded = null
    }

    if (isStale()) return
    if (loaded) {
      if (!pendingValues.has('dailyReminder')) {
        confirmedValues.set('dailyReminder', loaded.dailyReminder)
      }
      if (!pendingValues.has('sleepingWardrobe')) {
        confirmedValues.set('sleepingWardrobe', loaded.sleepingWardrobe)
      }
      set({
        dailyReminder: pendingValues.get('dailyReminder')?.value ?? loaded.dailyReminder,
        sleepingWardrobe: pendingValues.get('sleepingWardrobe')?.value ?? loaded.sleepingWardrobe,
        loading: false,
      })
      return
    }
    set({ loading: false })
  },

  updatePref: async (key, value) => {
    const generation = storeGeneration
    const mutationVersion = beginMutation(key)
    const previousValue = get()[key]
    if (!confirmedValues.has(key)) confirmedValues.set(key, previousValue)
    pendingValues.set(key, { version: mutationVersion, value })
    fetchSequence += 1

    // optimistic update
    set({ [key]: value, loading: false })

    const updateData =
      key === 'dailyReminder'
        ? { daily_reminder_enabled: value }
        : { sleeping_wardrobe_enabled: value }

    const errorMessage = await enqueueMutation(key, async () => {
      if (generation !== storeGeneration) return null
      try {
        // 서버 주소 설정 시 토큰 사용자의 해당 설정만 바꾼다. 미설정 시 기존 직접 수정을 유지한다.
        const baseUrl = getProfileApiBaseUrl()
        if (baseUrl) {
          const { data } = await supabase.auth.getSession()
          if (generation !== storeGeneration) return null
          const currentSession = data.session
          if (!currentSession?.access_token) return '로그인이 필요합니다.'
          const result = await updateProfilePrefsFromApi({
            baseUrl,
            accessToken: currentSession.access_token,
            userId: currentSession.user.id,
            patch:
              key === 'dailyReminder'
                ? { dailyReminderEnabled: value }
                : { sleepingWardrobeEnabled: value },
          })
          if (!result.prefs) return result.error
          const saved =
            key === 'dailyReminder'
              ? result.prefs.dailyReminderEnabled
              : result.prefs.sleepingWardrobeEnabled
          if (saved !== value) return '알림 설정 변경 결과가 요청과 달라요.'
          if (generation === storeGeneration) confirmedValues.set(key, saved)
          return null
        }

        const {
          data: { user },
        } = await supabase.auth.getUser()
        if (generation !== storeGeneration) return null
        if (!user) return '로그인이 필요합니다.'

        const { error } = await supabase.from('profiles').update(updateData).eq('id', user.id)
        if (!error && generation === storeGeneration) confirmedValues.set(key, value)
        return error?.message ?? null
      } catch {
        return '알림 설정을 바꾸지 못했어요. 다시 시도해주세요.'
      }
    })

    if (generation !== storeGeneration) return
    if (mutationVersions.get(key) !== mutationVersion) return
    fetchSequence += 1
    if (pendingValues.get(key)?.version === mutationVersion) pendingValues.delete(key)
    if (errorMessage) {
      set({ [key]: confirmedValues.get(key) ?? previousValue, loading: false })
    }
  },
}))
