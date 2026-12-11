import { useState } from 'react'
import { StyleSheet, Text, View } from 'react-native'
import { router } from 'expo-router'
import AuthErrorText from '../components/auth/AuthErrorText'
import AuthFooterLink from '../components/auth/AuthFooterLink'
import AuthHeader from '../components/auth/AuthHeader'
import AuthScreen from '../components/auth/AuthScreen'
import AuthSubmitButton from '../components/auth/AuthSubmitButton'
import AuthTextField from '../components/auth/AuthTextField'
import { colors } from '../constants/colors'
import { spacing } from '../constants/spacing'
import { useAuthStore } from '../stores/authStore'

const CODE_PATTERN = /^[0-9]{6}$/

// 서버 로그인 모드의 가입 이메일 확인(S-10). 가입하거나 미확인 계정으로 로그인하면 이 화면으로 온다.
// 확인에 성공하면 세션이 생기고 인증 가드가 본화면으로 보낸다.
export default function VerifyEmailScreen() {
  const getPendingVerificationEmail = useAuthStore((s) => s.getPendingVerificationEmail)
  const verifyEmailCode = useAuthStore((s) => s.verifyEmailCode)
  const resendEmailVerification = useAuthStore((s) => s.resendEmailVerification)
  // 확인 대기 정보는 메모리에만 있어 앱을 다시 열면 사라진다. 그때는 로그인부터 다시 한다.
  const [email] = useState(() => getPendingVerificationEmail())

  const [code, setCode] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)

  const canSubmit = email !== null && code.trim().length > 0 && !loading

  async function handleVerify() {
    if (!canSubmit) return
    if (!CODE_PATTERN.test(code.trim())) {
      setError('메일로 받은 6자리 숫자 코드를 입력해주세요.')
      return
    }
    setLoading(true)
    setError(null)
    setNotice(null)
    const { error: verifyError } = await verifyEmailCode(code.trim())
    setLoading(false)
    if (verifyError) {
      setError(verifyError)
      return
    }
    router.replace('/(tabs)')
  }

  async function handleResend() {
    if (loading || email === null) return
    setLoading(true)
    setError(null)
    setNotice(null)
    const { error: resendError } = await resendEmailVerification()
    setLoading(false)
    if (resendError) {
      setError(resendError)
      return
    }
    setNotice('새 코드를 보냈어요. 방금 보낸 코드가 있으면 1분 뒤에 다시 보낼 수 있어요.')
  }

  return (
    <AuthScreen
      footer={
        email !== null ? (
          <AuthFooterLink
            disabled={loading}
            prompt="메일을 받지 못하셨나요?"
            linkLabel="다시 보내기"
            onPress={handleResend}
          />
        ) : (
          <AuthFooterLink
            disabled={loading}
            prompt="확인할 계정 정보가 없어요."
            linkLabel="로그인"
            onPress={() => router.replace('/login')}
          />
        )
      }
    >
      <AuthHeader
        title="이메일 확인"
        subtitle={
          email !== null
            ? `${email}(으)로 보낸\n6자리 코드를 입력해주세요.`
            : `로그인하면 확인 코드를\n다시 입력할 수 있어요.`
        }
      />

      <View style={styles.form}>
        <AuthTextField
          label="확인 코드"
          value={code}
          onChangeText={setCode}
          placeholder="6자리 숫자"
          keyboardType="number-pad"
          autoCapitalize="none"
          autoCorrect={false}
          autoComplete="one-time-code"
          editable={!loading && email !== null}
        />

        <AuthErrorText message={error} />
        {notice && <Text style={styles.notice}>{notice}</Text>}

        <AuthSubmitButton
          label="확인"
          loading={loading}
          disabled={!canSubmit}
          onPress={handleVerify}
        />
      </View>
    </AuthScreen>
  )
}

const styles = StyleSheet.create({
  form: {
    gap: spacing.md,
  },
  notice: {
    fontSize: 13,
    lineHeight: 19,
    color: colors.textMuted,
  },
})
