import { useState } from 'react'
import { Alert, StyleSheet, View } from 'react-native'
import { router, useLocalSearchParams } from 'expo-router'
import AuthErrorText from '../components/auth/AuthErrorText'
import AuthFooterLink from '../components/auth/AuthFooterLink'
import AuthHeader from '../components/auth/AuthHeader'
import AuthScreen from '../components/auth/AuthScreen'
import AuthSubmitButton from '../components/auth/AuthSubmitButton'
import AuthTextField from '../components/auth/AuthTextField'
import { spacing } from '../constants/spacing'
import { getAuthMode } from '../lib/authSession'
import { useAuthStore } from '../stores/authStore'

// Supabase 기본 비밀번호 최소 길이(서버 가입 규칙도 같다).
const MIN_PASSWORD_LENGTH = 6
// 서버 로그인 모드(S-04)는 메일 링크 대신 비밀번호 찾기 화면에서 넘겨받은 이메일과 6자리 코드를 쓴다.
const usesCode = getAuthMode() === 'server'
const CODE_PATTERN = /^[0-9]{6}$/

export default function ResetPasswordScreen() {
  const updatePassword = useAuthStore((s) => s.updatePassword)
  const resetPasswordWithCode = useAuthStore((s) => s.resetPasswordWithCode)
  const params = useLocalSearchParams<{ email?: string }>()
  const email = typeof params.email === 'string' ? params.email : ''

  const [code, setCode] = useState('')
  const [password, setPassword] = useState('')
  const [passwordConfirm, setPasswordConfirm] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)

  const canSubmit =
    password.length > 0 &&
    passwordConfirm.length > 0 &&
    (!usesCode || (email.length > 0 && code.trim().length > 0)) &&
    !loading

  async function handleUpdate() {
    if (!canSubmit) return

    if (usesCode && !CODE_PATTERN.test(code.trim())) {
      setError('메일로 받은 6자리 숫자 코드를 입력해주세요.')
      return
    }

    if (password.length < MIN_PASSWORD_LENGTH) {
      setError(`비밀번호는 ${MIN_PASSWORD_LENGTH}자 이상이어야 해요.`)
      return
    }
    if (password !== passwordConfirm) {
      setError('비밀번호가 일치하지 않아요.')
      return
    }

    if (usesCode) {
      setLoading(true)
      setError(null)
      const result = await resetPasswordWithCode(email, code.trim(), password)
      setLoading(false)
      if (result.error) {
        setError(result.error)
        return
      }
      if (result.signedIn) {
        Alert.alert('비밀번호 변경 완료', '새 비밀번호로 변경되었어요.')
        router.replace('/(tabs)')
      } else {
        Alert.alert('비밀번호 변경 완료', '새 비밀번호로 다시 로그인해주세요.')
        router.replace('/login')
      }
      return
    }

    setLoading(true)
    setError(null)
    const { error: updateError } = await updatePassword(password)
    setLoading(false)
    if (updateError) {
      setError(updateError)
      return
    }

    Alert.alert('비밀번호 변경 완료', '새 비밀번호로 변경되었어요.', [
      { text: '확인', onPress: () => router.replace('/(tabs)') },
    ])
  }

  return (
    <AuthScreen
      footer={
        usesCode ? (
          <AuthFooterLink
            disabled={loading}
            prompt="코드를 받지 못하셨나요?"
            linkLabel="다시 받기"
            onPress={() => router.replace('/forgot-password')}
          />
        ) : undefined
      }
    >
      <AuthHeader
        title="새 비밀번호 설정"
        subtitle={
          usesCode
            ? email
              ? `${email}(으)로 보낸 6자리 코드와\n새 비밀번호를 입력해주세요.`
              : `비밀번호 찾기 화면에서\n코드를 먼저 받아주세요.`
            : `사용할 새 비밀번호를\n입력해주세요.`
        }
      />

      <View style={styles.form}>
        {usesCode && (
          <AuthTextField
            label="재설정 코드"
            value={code}
            onChangeText={setCode}
            placeholder="6자리 숫자"
            keyboardType="number-pad"
            autoCapitalize="none"
            autoCorrect={false}
            autoComplete="one-time-code"
            editable={!loading}
          />
        )}

        <AuthTextField
          label="새 비밀번호"
          value={password}
          onChangeText={setPassword}
          placeholder={`${MIN_PASSWORD_LENGTH}자 이상 입력하세요`}
          secureTextEntry
          autoCapitalize="none"
          autoComplete="password-new"
          editable={!loading}
        />

        <AuthTextField
          label="새 비밀번호 확인"
          value={passwordConfirm}
          onChangeText={setPasswordConfirm}
          placeholder="비밀번호를 다시 입력하세요"
          secureTextEntry
          autoCapitalize="none"
          autoComplete="password-new"
          editable={!loading}
        />

        <AuthErrorText message={error} />

        <AuthSubmitButton
          label="비밀번호 변경"
          loading={loading}
          disabled={!canSubmit}
          onPress={handleUpdate}
        />
      </View>
    </AuthScreen>
  )
}

const styles = StyleSheet.create({
  form: {
    gap: spacing.md,
  },
})
