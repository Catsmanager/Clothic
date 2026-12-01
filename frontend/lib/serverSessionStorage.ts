import { Platform } from 'react-native'
import * as SecureStore from 'expo-secure-store'
import type { ServerSessionStorage } from './serverAuth'

// 서버 로그인 세션 저장소(S-03). 기기에서는 expo-secure-store에 두고(AsyncStorage 사용 금지 규칙),
// 웹에서는 기존 Supabase 웹 세션처럼 메모리에만 둔다(새로고침하면 다시 로그인).
// 키는 SecureStore 허용 문자(영숫자·"."·"-"·"_")만 사용한다. 세션 JSON은 항목당 ~2KB 제한 안에 든다.
const SESSION_KEY = 'clothic_server_session'

let webMemory: string | null = null

export const serverSessionStorage: ServerSessionStorage =
  Platform.OS === 'web'
    ? {
        load: async () => webMemory,
        save: async (value) => {
          webMemory = value
        },
        clear: async () => {
          webMemory = null
        },
      }
    : {
        load: () => SecureStore.getItemAsync(SESSION_KEY),
        save: (value) => SecureStore.setItemAsync(SESSION_KEY, value),
        clear: () => SecureStore.deleteItemAsync(SESSION_KEY),
      }
