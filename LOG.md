# LOG

## 2026-12-28 — P-13 GitHub Actions Node.js 24 LTS 업그레이드 및 배포 역할 초안 보정 (#264)

- 기준 main `68db4e9`와 `chore/264-ci-node-24-lts` 원격 ref의 동일 SHA를 편집 전에 확인했다.
- 변경: `.github/workflows/ci.yml`의 `node-version: 20`→`24`(필수 검사 이름 `Static · Core flow · Habit proxy`, `Spring Boot · Java 25` 유지), `.github/workflows/eas-build.yml`의 `node-version: 20` 3곳→`24`. `docs/operations/CICD.md`의 배포용 DB 역할 SQL 초안에 F-13/F-14 프로필 UPDATE 권한(`daily_reminder_enabled, sleeping_wardrobe_enabled`)을 추가하고 안내 문구를 최신화했다(실제 DB 실행 없음).
- 검증: `EXPO_NO_TELEMETRY=1 npm --prefix frontend run check` 전체 통과(typecheck·lint·format·avatar 36종·핵심 168/168·흐름 8/8·하네스 6/6), `node frontend/scripts/check-release.mjs versions` → `version=1.1.1`, `git diff --check` 통과. Node.js 24 기반 CI 실행은 PR에서 확인.
- 변경 파일: `.github/workflows/ci.yml`, `.github/workflows/eas-build.yml`, `docs/operations/CICD.md`, `plan.md`, `LOG.md`.

## 2026-12-28 — P-12 백엔드 Spring Boot 4.2.1 및 테스트 의존성 업데이트 (#262)

- 기준 main `53c0b0f`와 `chore/262-backend-spring-boot-update` 원격 ref의 동일 SHA를 편집 전에 확인했다.
- 변경: `backend/pom.xml`의 `spring-boot-starter-parent` `4.1.2`→`4.2.1`, `embedded-postgres.version` `2.2.2`→`2.2.3`, `embedded-postgres-binaries.version` `17.11.0`→`17.12.0`, `greenmail` `2.1.3`→`2.1.19` 업데이트 및 `backend/README.md` 버전 표기 동기화. 무DB 기동(`/api/health`)에 필요한 `application.properties`의 `PostgreSQLDialect` 설정은 유지했다.
- 검증: Java 25(`openjdk 25.0.5.1`) `./mvnw --batch-mode clean verify` 통과 — 전환 전 스키마 144건(113 통과·31 건너뜀·실패 0), 자체 스키마 144건(143 통과·1 건너뜀·실패 0), `BUILD SUCCESS`. 패키징된 `backend/target/backend-0.1.0-SNAPSHOT.jar`를 `127.0.0.1:18099`로 실행해 `GET /api/health` → `HTTP/1.1 200` `{"status":"ok"}` 응답 확인 후 정상 종료.
- 변경 파일: `backend/pom.xml`, `backend/README.md`, `plan.md`, `LOG.md`.

## 2026-12-28 — P-11 프론트엔드 Expo SDK 57 정렬·Hermes V1 회귀 해소·비파괴 보안 패치 (#260)

- 기준 main `e6222c5`와 `chore/260-frontend-deps-security-update` 원격 ref의 동일 SHA를 편집 전에 확인했다.
- 배경: 초기 SDK 56 패치 업데이트 중 `expo-doctor@1.20.6` 신규 검사에서 `expo@56.0.24` / `react-native@0.85.3`의 Hermes V1 메모리 회귀가 확인되었고(21/22), `expo-router` optional peer(`react-native-reanimated@4.9.0`)와 `react-native@0.85.3` 충돌로 `npm audit fix`가 실패했다.
- 변경: Expo SDK 57 공식 `bundledNativeModules.json` 기준으로 정렬(`expo ~57.0.34`, `react-native 0.86.3`, `expo-apple-authentication ~57.0.2`, `expo-constants ~57.0.25`, `expo-crypto ~57.0.4`, `expo-font ~57.0.4`, `expo-linking ~57.0.14`, `expo-location ~57.0.24`, `expo-router ~57.0.32`, `expo-secure-store ~57.0.4`, `expo-status-bar ~57.0.1`, `expo-web-browser ~57.0.3`, `eslint-config-expo ~57.0.2`), 비파괴 최신화(`@supabase/supabase-js ^2.121.0`, `zustand ^5.1.1`, `react-native-web ~0.21.4`, `@types/react ~19.2.18`, `eslint ^9.39.5`, `eslint-config-prettier ^10.2.0`, `expo-doctor ^1.20.6`, `tsx ^4.23.16`), `overrides`(`react-native-reanimated: 4.5.1`, `react-native-worklets: 0.10.1`) 추가, `frontend/eslint.config.js` 주석 갱신. `prettier@3.10.3`은 미수정 파일 2건 포매팅 불일치를 유발해 `3.8.3`으로 유지했다.
- 보안 감사(`npm audit`): 36건(Critical 2·High 18·Moderate 16) → 10건(Critical 0·High 5·Moderate 5). `cross-spawn`·`shell-quote` Critical 2건, `zod`·`brace-expansion` High 등 해소. 잔여 10건(`css-what`·`domutils` / `react-native-svg`, `decode-uri-component` / `expo-router@57`, `minimatch` / `@expo/fingerprint`)은 다운그레이드 또는 추가 메이저 변경이 필요해 미적용.
- 검증: PR #261 첫 CI에서 `npm ci`가 기존 lockfile의 `0.85.3` 하위 패키지 불일치를 잡아 `frontend/node_modules`와 `package-lock.json`을 모두 제거한 뒤 재생성(`0.85.3` 잔여 0건, 846개 패키지)하고 로컬 `npm --prefix frontend ci` 성공을 직접 확인했다. `CI=1 EXPO_NO_TELEMETRY=1 npm --prefix frontend run verify:environment` 통과(`expo install --check` 최신, `expo-doctor` 21/21, Hermes V1 회귀 경고 해소), `EXPO_NO_TELEMETRY=1 npm --prefix frontend run check` 전체 통과(typecheck·lint·format·avatar 36종·핵심 168/168·흐름 8/8·하네스 6/6), `EXPO_NO_TELEMETRY=1 npm --prefix frontend run vercel-build` 성공(`dist/`, 2.3MB), `node frontend/scripts/check-release.mjs versions` → `version=1.1.1`.
- 남은 점: 실기기·EAS 네이티브 빌드는 R-03/R-04에서 별도 확인. Expo SDK 58, TS 7, ESLint 10 업그레이드는 범위 제외.
- 변경 파일: `frontend/package.json`, `frontend/package-lock.json`, `frontend/eslint.config.js`, `plan.md`, `LOG.md`.

## 2026-12-28 — P-10 로컬 포맷 검사 복구·문서 현황 동기화 (#258)

- 사용자 결정(2026-12-28): 구버전 기준(chore/191-root-docs, Java 21 CI, P-09 번호 충돌)으로 열려 있던 PR #196과 이슈 #195를 닫고, 로컬 포맷 검사 복구 및 오래된 프로젝트 문서 현황 동기화를 먼저 진행한다.
- 기준 main `1b9d3d6`과 `docs/258-sync-docs-and-prettier-ignore` 원격 ref의 동일 SHA를 편집 전에 확인했다.
- 정리: PR #196과 이슈 #195 종료(원격 브랜치는 유지). `.prettierignore`에 `.github/modernize/`를 추가해 로컬 미추적 업그레이드 도구 파일 때문에 Prettier 검사가 실패하던 문제를 해소했다(디스크 파일 자체는 유지).
- 문서 동기화: `README.md`, `docs/architecture/ARCHITECTURE.md`, `backend/README.md`, `CLAUDE.md`, `frontend/.env.example`, `plan.md`의 현황 서술을 최신 `main`(F-01~F-18, S-01~S-04, S-10, R-01, J-01, B-03 로컬·테스트 완료, 미배포 상태) 기준으로 맞췄다. `CLAUDE.md`의 `# 절대규칙`과 워크플로우 지침은 변경하지 않았다(Supabase 제거는 S-08 범위).
- 검증: `EXPO_NO_TELEMETRY=1 npm --prefix frontend run check` 통과(typecheck·lint·format·avatar 36종·핵심 168/168·흐름 8/8·하네스 6/6), `node frontend/scripts/check-release.mjs versions` → `version=1.1.1`, 수정한 Markdown 5개 상대 링크 28개 검사 깨진 링크 0건, `git diff --check` 통과. 앱·서버 실행 코드 변경 없음(로컬 Maven verify 생략, PR의 `Spring Boot · Java 25` CI에서 확인).
- 변경 파일: `.prettierignore`, `README.md`, `docs/architecture/ARCHITECTURE.md`, `backend/README.md`, `CLAUDE.md`, `frontend/.env.example`, `plan.md`, `LOG.md`.

## 2026-12-13 — R-01 main 병합 보호 설정 (#256)

- 사용자 선택(2026-12-13): main 직접 push 금지, PR 필수, 앱·서버 CI 두 검사 통과 필수. 1인 개발이라 리뷰 승인은 요구하지 않고, 관리자에게도 적용한다.
- 기준 main `f016509`과 `chore/256-protect-main` 원격 ref의 동일 SHA를 편집 전에 확인했다.
- 적용: `gh api -X PUT repos/Catsmanager/Clothic/branches/main/protection` — 필수 검사 `Static · Core flow · Habit proxy`·`Spring Boot · Java 25`(GitHub Actions 앱 ID 15368의 결과만 인정, 같은 이름의 다른 앱 보고로 통과시킬 수 없게), `enforce_admins: true`, 필요 승인 0, 강제 push·삭제 금지, strict(최신 main 반영 요구) 끔. 두 작업은 `ci.yml`에서 경로 필터 없이 모든 PR에 실행됨을 먼저 확인했다(필터가 있으면 해당 PR이 영원히 대기한다).
- 확인: 재조회로 설정값 일치. main 직접 push는 `GH006 Protected branch update failed`(Changes must be made through a pull request, 2 of 2 required status checks are expected)로 거부, PR #257의 검사 대기 중 `gh pr merge`는 base branch policy로 거부, 두 시도 뒤 main은 `f016509` 그대로였다. 관리자 우회 병합(`--admin`)은 실제로 시도하지 않았고 `enforce_admins: true` 설정값으로만 확인했다.
- 운영 메모: CI 작업 이름을 바꾸면 필수 검사가 계속 대기하므로 보호 설정의 이름도 같은 작업에서 바꾼다(운영 가이드 6절에 기록). 기존 작업 흐름(PR → CI 통과 → `gh pr merge --merge`)은 그대로 쓸 수 있다.
- 변경 파일: `docs/operations/CICD.md`, `plan.md`, `LOG.md`. 코드 변경 없음(검증 명령 생략).

## 2026-12-11 — S-10 가입 시 이메일 소유 확인 (#254)

- S-04 작업 중 서버 가입은 메일 확인 없이 바로 로그인되어 남의 주소로 가입할 수 있음을 발견해 S-10으로 등록했다. 사용자 결정(2026-12-11): 가입하면 6자리 코드를 메일로 보내고 확인해야 로그인된다(확인 전 로그인 불가).
- 기준 main `a03c930`과 `feat/254-signup-email-verification` 원격 ref의 동일 SHA를 편집 전에 확인했다.
- 서버: 가입은 미확인 계정 생성과 코드 메일, `202`(토큰 없음, 메일 미설정 `503`). `POST /api/auth/verify-email/confirm`(이메일·비밀번호·코드 → 토큰, 실패는 구분 없는 400)과 `/request`(재발송, 항상 202). 미확인 계정 로그인은 비밀번호가 맞을 때만 `403`. 비밀번호가 틀린 확인 요청은 코드 시도 횟수를 쓰지 않는다. 미확인 계정에 다시 가입하면 비밀번호를 바꾸고 새 코드를 보내 메일 주인이 선점된 주소를 되찾을 수 있다. 재설정 성공도 확인으로 본다. Flyway V4: `users.email_verified_at`, S-04 코드 테이블을 `email_codes`로 바꾸고 용도 열 추가. 메일 코드 발급·확인을 `EmailCodeService`로 묶고 S-04 재설정도 이를 쓰게 했다(설정 키 `clothic.auth.email-code.*`, 환경변수 `CLOTHIC_EMAIL_CODE_TTL`).
- 앱(서버 모드): 가입 또는 미확인 로그인 → 새 `app/verify-email.tsx`(코드 입력·다시 보내기) → 로그인 후 본화면. 확인에 필요한 이메일·비밀번호는 메모리에만 둔다. 인증 가드가 이 화면을 인증 화면으로 다룬다. Supabase 모드 흐름은 그대로.
- 검사 고정 장치 변경: 가입이 토큰을 주지 않게 되어 자체 인증 테스트(`AuthApiTest`·`AccountDeletionApiTest`·`PasswordResetApiTest`)의 가입 도우미를 실제 확인 흐름(`TestMail.signupVerified`)으로 바꿨고, 가입 상태 코드 기대값 2곳(201→202)과 동시 가입 기대값(201·409×3 → 202×4, 계정 1개는 그대로)을 바꿨다. S-04의 테스트용 SMTP 서버를 공용 `TestMail`로 옮겼다. 앱 테스트 2개는 "가입 즉시 로그인" 가정을 "코드 확인 후 로그인"으로 바꿨다.
- 검증: Java 25 `./mvnw --batch-mode clean verify` 통과 — 전환 전 스키마 144개 중 113 통과·31 건너뜀, 자체 스키마 144개 중 143 통과·1 건너뜀(신규 8개). 평가 유효성: 미확인 로그인 허용(3개 실패), 비밀번호 확인 전 코드 시도 소모(1개 실패), 미확인 재가입 시 비밀번호 유지(1개 실패)를 확인 후 복구. 앱: typecheck·lint·prettier(추적 파일)·avatar·핵심 168개·흐름 8/8·하네스 통과, 확인 후 대기 정보 유지 변형 실패 확인. 실제 확인: 로컬 임시 PostgreSQL 17 + 패키징한 서버(V1~V4) + 로컬 SMTP 수신기 + 서버 모드 웹 번들 Playwright 15/15(화면 가입 → 확인 화면·확인 전 403 → 틀린 코드 안내 → 맞는 코드로 본화면, 미확인 계정의 틀린 비밀번호는 일반 실패·맞는 비밀번호는 확인 화면, 다시 보내기 안내와 1분 제한, 확인된 이메일 재가입 거부·비밀번호 유지, 대기 정보 없는 확인 화면 진행 불가). 확인 후 임시 서버·DB·파일 정리.
- 남은 점: 실제 Gmail 발송(R-02 ⑦), IP별 요청 제한(R-02 ⑥), 실기기(R-04). 앱을 다시 열면 확인 대기 정보가 사라져 로그인부터 다시 해야 한다(비밀번호를 기기에 저장하지 않기 위한 선택).
- 변경 파일: `backend/src/main/resources/db/migration/V4__email_verification.sql`(신규), `backend/src/main/resources/application.properties`, `backend/src/main/java/com/clothic/backend/auth/` `EmailCodeService`(신규)·`EmailCodeStore`·`EmailCodeMailer`·`SmtpEmailCodeMailer`·`EmailCodeProperties`(S-04 파일 이름 변경)·`AuthService`·`AuthController`·`AuthRequests`·`AccountStore`·`PasswordResetService`·`SecurityConfig`, 테스트 `TestMail`·`EmailVerificationApiTest`(신규)·`EmailCodeUnavailableTest`(이름 변경)·`AuthApiTest`·`AccountDeletionApiTest`·`PasswordResetApiTest`·`OwnedSchemaMigrationTest`·`db/owned/99-grants.sql`, `backend/README.md`, `frontend/lib/serverAuth.ts`, `frontend/stores/authStore.ts`, `frontend/app/verify-email.tsx`(신규)·`signup.tsx`·`login.tsx`·`_layout.tsx`, `frontend/tests/serverAuth.test.mjs`·`authStoreServer.test.mjs`, `plan.md`, `LOG.md`.

## 2026-12-11 — S-04 비밀번호 재설정 서버 전환 (#252)

- 사용자 결정(2026-12-11): 운영 메일 발송은 Gmail SMTP(서버 코드는 표준 SMTP라 업체 교체는 환경변수만), 재설정은 메일로 받은 6자리 코드를 앱에 입력하는 방식(앱 링크 처리 불필요).
- 기준 main `d72f9f7`과 `feat/252-password-reset` 원격 ref의 동일 SHA를 편집 전에 확인했다.
- 서버: `POST /api/auth/password-reset/request`(가입 여부와 관계없이 202, 메일 미설정 503)·`/confirm`(성공 204, 실패 원인 구분 없는 400). Flyway V3 `password_reset_codes`에 서명 키 HMAC 해시만 저장, 15분 유효·5회 시도·1회용·60초 내 재요청은 메일 생략·새 코드 발급 시 이전 코드 무효. 성공하면 비밀번호 해시 변경과 해당 사용자 갱신 토큰 전체 폐기. 메일은 별도 스레드에서 보내 응답 시간으로 가입 여부가 드러나지 않게 했다. `spring-boot-starter-mail` 추가, 테스트 전용 GreenMail 추가.
- 앱: 서버 모드 로그인 화면의 "비밀번호를 잊으셨나요?"를 다시 표시, 비밀번호 찾기 → 코드 요청 → 코드·새 비밀번호 입력 → 새 비밀번호로 자동 로그인(로그인만 실패하면 변경 완료 안내 후 로그인 화면). Supabase 모드 흐름은 그대로.
- 검증: Java 25 `./mvnw --batch-mode clean verify` 통과 — 전환 전 스키마 136개 중 113 통과·23 건너뜀, 자체 스키마 136개 중 135 통과·1 건너뜀(신규 11개). 평가 유효성: 갱신 토큰 폐기 제거, 시도 한도 제거 변형이 각각 테스트 실패함을 확인 후 복구. 앱: typecheck·lint·prettier(추적 파일)·avatar·핵심 166개(신규 4개)·흐름 8/8·하네스 통과, 재설정 뒤 로그인 제거 변형 실패 확인. 실제 확인: 로컬 임시 PostgreSQL 17 + 패키징한 서버(자체 스키마·자체 인증, V1~V3 적용) + 로컬 SMTP 수신기 + 서버 모드 웹 번들에서 Playwright 13/13(찾기 링크 표시, 없는 이메일 비노출·메일 없음, 코드 메일 수신, 형식 오류·틀린 코드 안내와 비밀번호 유지, 맞는 코드로 본화면 이동, 이전 비밀번호 거부·새 비밀번호 로그인, 다른 계정 유지). 확인 후 임시 서버·DB·파일 정리.
- `npm --prefix frontend run check`의 format 단계는 git이 무시하는 로컬 전용 파일 `.github/modernize/java-upgrade/hooks/*.json`(이번 작업과 무관, CI에는 없음) 때문에 로컬에서 실패한다. 같은 단계를 추적 파일 대상으로 실행해 통과를 확인했다.
- 리뷰에서 수정한 문제: S-03에서 숨긴 서버 모드의 비밀번호 찾기 링크를 다시 표시하지 않으면 기능에 진입할 수 없어 함께 고쳤다. 자체 인증이 꺼진 설정의 재설정 경로는 404가 아니라 다른 공개 경로처럼 401임을 테스트 기대값으로 바로잡았다.
- 남은 점: 실제 Gmail 발송(앱 비밀번호 설정)은 운영 환경에서 확인(plan.md R-02 ⑦). IP별 요청 제한은 프록시(R-02 ⑥). 가입 시 이메일 소유 확인은 새 항목 S-10으로 등록. 실기기 미확인(R-04).
- 변경 파일: `backend/pom.xml`, `backend/src/main/resources/application.properties`, `backend/src/main/resources/db/migration/V3__password_reset_codes.sql`(신규), `backend/src/main/java/com/clothic/backend/auth/` `PasswordResetService`·`PasswordResetCodeStore`·`PasswordResetProperties`·`PasswordResetMailer`·`SmtpPasswordResetMailer`(신규), `AuthController`·`AuthRequests`·`AccountStore`·`RefreshTokenStore`·`SecurityConfig`, 테스트 `PasswordResetApiTest`·`PasswordResetUnavailableTest`(신규)·`OwnedSchemaMigrationTest`·`db/owned/99-grants.sql`, `backend/README.md`, `frontend/lib/serverAuth.ts`, `frontend/stores/authStore.ts`, `frontend/app/login.tsx`·`forgot-password.tsx`·`reset-password.tsx`, `frontend/tests/serverAuth.test.mjs`·`authStoreServer.test.mjs`, `plan.md`, `LOG.md`.

## 2026-12-01 — S-03 앱 이메일 로그인 서버 인증 전환 (#248)

- 사용자 승인 설계: `EXPO_PUBLIC_AUTH_MODE=server`일 때만 서버 로그인(기본은 Supabase 그대로), 세션은 expo-secure-store(웹은 메모리), store들은 공통 토큰 조회 사용, 서버 모드에서 카카오·Apple·비밀번호 재설정 숨김, 서버 주소가 없으면 설정 오류 안내.
- 기준 main `396b4b0`과 `feat/248-app-server-auth` 원격 ref의 동일 SHA를 편집 전에 확인했다. 작업 중 발견한 CORS DELETE 결함은 별도 B-03(#249, PR #250)으로 먼저 병합한 뒤 이 브랜치를 main `be4255d`로 앞당겼다.
- 구현: `lib/serverAuth.ts`(가입·로그인·갱신·로그아웃·계정 삭제, 세션 저장 순서 보장, 만료 60초 전 단일 갱신, 갱신 401이면 로그아웃·연결 실패면 유지, 로그아웃/다른 로그인 뒤 늦은 갱신 무시), `lib/authSession.ts`(모드별 현재 접근 토큰, 네이티브 모듈 없음), `lib/serverSessionStorage.ts`(secure-store/웹 메모리). `authStore`는 서버 모드에서 위 모듈을 쓰고, 세션이 다른 사용자로 바뀌거나 끝나면 사용자별 store를 비운다. 옷·코디·알림·설정 store의 `supabase.auth.getSession()` 13곳을 `getAccessSession`으로 바꿨다. 로그인 화면은 서버 모드에서 비밀번호 찾기·카카오·Apple을 숨긴다. 화면이 쓰는 로그인 정보 형식을 앱 자체 타입(`AuthSession`·`AuthUser`)으로 바꿨다(Supabase 세션도 그대로 맞음).
- 검사 고정 장치 변경: authStore를 불러오는 테스트 2개와 실연동 스크립트 2개에 기기 저장소 대체 한 줄을 넣었고(Supabase 모드에서는 쓰지 않음), `outfitDiaryFreshness` 테스트의 가짜 세션에 실제 세션처럼 사용자 ID를 넣었다. 검사 내용은 바꾸지 않았고 변경 후 기존 138개가 그대로 통과했다.
- 검증: 신규 `tests/serverAuth.test.mjs` 14개·`tests/authStoreServer.test.mjs` 10개 통과. 평가 유효성: 갱신 경합 방지 제거(2개 실패), 단일 갱신 제거(1개 실패), 계정 전환 시 데이터 비우기 제거(2개 실패)를 확인한 뒤 복구. typecheck·lint·avatar·핵심 162개·흐름·하네스 6개, prettier 통과. 웹 export가 두 모드 모두 성공했고, 서버 모드 값이 번들에 들어가려면 캐시를 비워야 함(`--clear`)을 확인해 `.env.example`에 적었다.
- 실제 확인: 로컬에 임시 PostgreSQL 17(테스트용 내장 바이너리)을 띄우고 서버를 자체 스키마·자체 인증으로 실행(Flyway V1·V2 적용), 서버 모드 웹 번들을 로컬 정적 서버로 열어 Playwright로 16개 항목 통과: 온보딩 뒤 로그인 화면, 미지원 버튼 숨김, 가입 즉시 홈, 메뉴·프로필의 서버 계정 이메일, 로그아웃, 틀린 비밀번호 안내, 재로그인, B 가입·A 복귀(계정 전환), 웹 새로고침 뒤 로그인 화면(메모리 세션), 계정 삭제 뒤 로그인 화면·삭제 계정 로그인 불가·다른 계정 유지. 데이터 API(items·outfits·notifications)는 서버 토큰으로 200. 접근 토큰 65초로 다시 띄운 서버에서 화면 이동 시 갱신 1회 후 알림 조회 200을 확인했다. 확인 후 서버·DB·임시 파일을 정리했다. 서버는 로컬 확인용으로 DB 관리자 계정으로 실행했다(운영 역할 분리는 S-07).
- 리뷰에서 수정한 문제: 계정 전환 테스트의 늦은 목록 응답이 형식 오류여서 차단 여부와 무관하게 통과하던 것을 올바른 코디로 바꿨고, "사용 중 갱신 거절" 테스트가 실제로는 복원 시점을 검사하던 것을 사용 중 시점으로 고쳤다.
- 남은 점: 기기 secure-store 복원·실기기 흐름 미확인(R-04). 로그아웃 시 서버 폐기 요청이 실패하면 그 갱신 토큰은 만료까지 서버에 남는다(기기에는 없음). Supabase 환경변수는 S-08 전까지 서버 모드에서도 필요하다.
- 변경 파일: `frontend/lib/authSession.ts`·`serverAuth.ts`·`serverSessionStorage.ts`(신규), `frontend/stores/authStore.ts`·`itemStore.ts`·`outfitStore.ts`·`notificationStore.ts`·`notificationPrefsStore.ts`, `frontend/app/login.tsx`, `frontend/types/env.d.ts`, `frontend/.env.example`, 테스트 `serverAuth.test.mjs`·`authStoreServer.test.mjs`(신규)·`itemStore.test.mjs`·`outfitStore.test.mjs`·`outfitDiaryFreshness.test.mjs`, `frontend/scripts/verify-live-items.mjs`·`verify-live-outfits.mjs`, `backend/README.md`, `plan.md`, `LOG.md`.

## 2026-12-01 — B-03 웹 DELETE 요청 CORS 허용 (#249)

- S-03(#248) 실제 웹 확인을 준비하며 서버 CORS 설정을 대조하다, 허용 메서드가 GET·POST·PATCH뿐이라 웹에서 F-12·F-17·F-18의 DELETE 사전 요청이 막히는 것을 발견했다. 기존 테스트는 GET·POST 사전 요청만 확인했다. 기기 앱은 CORS를 쓰지 않아 영향이 없다.
- 기준 main `396b4b0`과 `fix/249-cors-delete` 원격 ref의 동일 SHA를 편집 전에 확인했다(진행 중인 S-03 변경을 보존하려고 별도 작업 트리 사용).
- 수정: `SecurityConfig`의 허용 메서드에 DELETE 추가. `CorsIntegrationTest`의 사전 요청 확인을 GET·POST·PATCH·DELETE로 넓혔다. 허용 출처·헤더·자격 증명 정책은 그대로다.
- 검증(Java 25.0.2): 수정 전 코드에서 넓힌 테스트가 DELETE 사전 요청 `403`으로 실패함을 확인했다. 수정 후 `./mvnw --batch-mode clean verify` 통과(전환 전 스키마 125개 중 112 통과·13 건너뜀, 자체 스키마 124 통과·1 건너뜀). 앱 코드 변경 없음.
- 변경 파일: `backend/src/main/java/com/clothic/backend/auth/SecurityConfig.java`, `backend/src/test/java/com/clothic/backend/auth/CorsIntegrationTest.java`, `plan.md`, `LOG.md`.

## 2026-12-01 — F-18 자체 로그인 계정 삭제 서버 API (#246)

- 사용자 결정: Spring 서버는 Supabase 로그인 계정을 지울 권한이 없으므로 F-18은 자체 로그인(S-02)용으로 만들고, 재인증은 기존 `delete-account` 함수처럼 유효한 접근 토큰으로 대신한다. 앱 연결은 S-03 범위로 옮겼다.
- 기준 main `86438a7`과 `feat/246-account-deletion` 원격 ref의 동일 SHA를 편집 전에 확인했다.
- 구현: `AccountController`(신규) `DELETE /api/account`, `AuthService.deleteAccount`, `AccountStore.delete`. `users` 행 삭제의 외래 키 연쇄로 프로필·아이템·코디·알림·갱신 토큰이 한 트랜잭션에서 지워진다. 자체 인증이 꺼져 있으면 `404`. 자체 스키마 테스트 권한에 `users` DELETE를 추가했다.
- 검증(Java 25.0.2): `./mvnw --batch-mode clean verify` 통과. 전환 전 스키마 125개 중 112 통과·13 건너뜀, 자체 스키마 124 통과·1 건너뜀. 신규 5개: 본인 계정·전체 데이터 삭제와 다른 사용자 보존, 삭제 후 로그인·갱신 `401`·재삭제/프로필 `404`·같은 이메일 재가입은 새 계정, 토큰 누락·변조 `401`과 사용자 지정 쿼리 `400`에서 불변, Supabase 토큰 설정에서 `404`·사용자 유지, DB 실패 `500` 비노출. 평가 유효성: 삭제 조건을 다른 계정까지 넓히면 2개가 실패함을 확인 후 복구.
- 남은 점: 삭제 후 남은 접근 토큰(최대 15분)으로 쓰기 요청을 보내면 외래 키 오류로 일반 `500`이 된다(데이터는 생기지 않음). 앱 연결·실기기·운영 적용은 S-03 이후다.
- 변경 파일: `backend/src/main/java/com/clothic/backend/auth/`(AccountStore, AuthService, 신규 AccountController), 테스트 `AccountDeletionApiTest`·`AccountDeletionUnavailableTest`·`AccountDeletionFailureTest`, `backend/src/test/resources/db/owned/99-grants.sql`, `backend/README.md`, `plan.md`, `LOG.md`. 앱 코드 변경 없음.

## 2026-12-01 — F-17 본인 알림 삭제 서버 전환 (#244)

- 기준 main `d017d2e`와 `feat/244-notifications-delete` 원격 ref의 동일 SHA를 편집 전에 확인했다.
- 서버: `DELETE /api/notifications/{id}`(본인만, 204, 타인/없는/이미 지운 알림 404). `NotificationWriter.deleteOwned`, `NotificationService.delete`, 컨트롤러 추가. 테스트 DB 권한과 배포용 역할 SQL 초안에 notifications DELETE를 추가했다.
- 앱: `deleteNotificationFromApi`(404는 성공)와 `notificationStore`의 `deleteNotification` 도우미로 서버 주소 설정 시 새 경로, 미설정 시 기존 직접 삭제를 쓴다. 기존 낙관적 제거·원래 자리/읽음 상태 복원·늦은 목록 차단 유지, 예외도 복원한다. 미읽음 표시는 목록에서 계산돼 함께 갱신된다.
- 검증(Java 25.0.2): `./mvnw --batch-mode clean verify` 통과. 전환 전 스키마 120개 중 110 통과·10 건너뜀, 자체 스키마 119 통과·1 건너뜀. 신규 5개: 본인 삭제와 목록 제외, 반복 삭제 404, 타인/없는 알림 404와 불변, 토큰·ID·사용자 지정 쿼리·목록 경로 DELETE 405, DB 실패 500 비노출. 테스트 ID를 다른 테스트의 mock 요청 ID와 겹치지 않게 바꾼 뒤 알림 테스트 15개를 다시 통과했다. 평가 유효성: 삭제의 사용자 조건을 빼면 타인 알림 보존 테스트가 실패함을 확인 후 복구.
- 앱: store 검사 기존 코드 13/19 → 19/19(신규 6개). typecheck·lint·avatar·핵심 138개·흐름·하네스 6개, prettier 통과.
- 변경 파일: `backend/src/main/java/com/clothic/backend/notification/`(NotificationController, NotificationService, NotificationWriter), 테스트 `NotificationDeleteApiTest`·`NotificationDeleteFailureTest`, `backend/src/test/resources/db/99-grants.sql`·`owned/99-grants.sql`, `backend/README.md`, `docs/operations/CICD.md`, `frontend/lib/notificationsApi.ts`, `frontend/stores/notificationStore.ts`, `frontend/tests/notificationStore.test.mjs`, `plan.md`, `LOG.md`.
- 미확인: 실제 알림 화면·실기기, 실계정 연동, 운영 배포.

## 2026-12-01 — F-16 본인 알림 읽음 처리 서버 전환 (#242)

- 기준 main `b235d16`과 `feat/242-notifications-read` 원격 ref의 동일 SHA를 편집 전에 확인했다.
- 서버: `POST /api/notifications/{id}/read`(본인 알림만, 이미 읽음도 204, 타인/없는 알림 404)와 `POST /api/notifications/read-all`(본인의 읽지 않은 알림만). `NotificationWriter` 신규, `NotificationService`·`NotificationController` 확장. 테스트 DB 권한과 배포용 역할 SQL 초안에 `update (read)`를 추가했다.
- 앱: `notificationsApi`에 두 호출을 추가하고 `notificationStore`의 읽음 쓰기를 `writeRead`로 모아 서버 주소 설정 시 새 경로, 미설정 시 기존 직접 쓰기를 쓰게 했다. 기존 낙관적 변경·확인 값 복원·대기 중 재조회 보호는 그대로이며, 예외로 화면 상태가 멈추던 경로도 오류로 되돌린다.
- 검증(Java 25.0.2): `./mvnw --batch-mode clean verify` 통과. 전환 전 스키마 115개 중 105 통과·10 건너뜀, 자체 스키마 114 통과·1 건너뜀. 신규 5개: 개별 읽음·반복·목록 반영, 타인/없는 알림 404와 불변, 전체 읽음의 사용자 격리, 토큰·ID·사용자 지정 쿼리, DB 실패 500 비노출. 평가 유효성: 두 쓰기의 사용자 조건을 빼면 2개가 실패함을 확인 후 복구.
- 앱: store 검사 기존 코드 7/13 → 13/13(신규 6개). typecheck·lint·avatar·핵심 132개·흐름·하네스 6개, prettier 통과.
- 변경 파일: `backend/src/main/java/com/clothic/backend/notification/`(NotificationController, NotificationService, 신규 NotificationWriter), 테스트 `NotificationReadApiTest`·`NotificationReadFailureTest`, `backend/src/test/resources/db/99-grants.sql`·`owned/99-grants.sql`, `backend/README.md`, `docs/operations/CICD.md`, `frontend/lib/notificationsApi.ts`, `frontend/stores/notificationStore.ts`, `frontend/tests/notificationStore.test.mjs`, `plan.md`, `LOG.md`.
- 미확인: 실제 알림 화면·실기기, 실계정 연동, 운영 배포. 읽음 실패 시 store의 `error`가 알림 화면 전체를 오류 화면으로 바꾸는 기존 표시 방식은 그대로다.

## 2026-12-01 — F-15 본인 알림 목록 서버 조회 전환 (#240)

- 기준 main `1752c76`과 `feat/240-notifications-list` 원격 ref의 동일 SHA를 편집 전에 확인했다.
- 서버: 신규 `notification` 패키지(`NotificationController`·`NotificationService`·`NotificationRepository`·`NotificationResponse`)로 `GET /api/notifications`. 토큰 사용자 행만 `created_at DESC, id ASC`, 응답에 사용자 ID 없음, 값은 바꾸지 않는다. 테스트 DB 권한과 배포용 역할 SQL 초안에 notifications SELECT를 추가했다.
- 앱: `frontend/lib/notificationsApi.ts`(신규)가 응답 형식을 검사하고 `notificationStore.fetchNotifications`가 서버 주소 설정 시 이를 사용한다. 기존 type 필터·아이콘 대체·읽음 대기/삭제 보호·늦은 응답 차단 유지. 예외를 잡아 로딩이 끝나지 않던 경로(기존 직접 조회 예외 포함)도 오류로 끝낸다.
- 검증(Java 25.0.2): `./mvnw --batch-mode clean verify` 통과. 전환 전 스키마 110개 중 100 통과·10 건너뜀, 자체 스키마 109 통과·1 건너뜀. 신규 5개: 본인만·최신순·같은 시각 id 순, 필드 계약·원값 유지·마이크로초, 빈 결과 `[]`, 토큰/사용자 지정 쿼리, DB 실패 500 비노출. 평가 유효성: 조회의 사용자 조건을 빼면 3개가 실패함을 확인 후 복구.
- 앱: 신규 `tests/notificationStore.test.mjs` 7개가 기존 store에서 0/7, 변경 후 7/7. typecheck·lint·avatar·핵심 126개·흐름·하네스 6개, prettier 통과.
- 리뷰에서 수정한 문제: 새 테스트가 남긴 알림 행 때문에 `auth.users`를 통째로 지우는 기존 테스트가 외래 키(Supabase 원본 notifications FK는 연쇄 삭제 없음)에 걸려 실패했다. 테스트 종료 시 알림 행을 정리하도록 고쳤다.
- 변경 파일: `backend/src/main/java/com/clothic/backend/notification/` 신규 4개, 테스트 `NotificationsApiTest`·`NotificationsApiFailureTest`, `backend/src/test/resources/db/99-grants.sql`·`owned/99-grants.sql`, `backend/README.md`, `docs/operations/CICD.md`, `frontend/lib/notificationsApi.ts`, `frontend/stores/notificationStore.ts`, `frontend/tests/notificationStore.test.mjs`, `plan.md`, `LOG.md`.
- 미확인: 실제 알림 화면·실기기, 실계정 연동, 운영 배포.

## 2026-12-01 — F-14 알림 설정 서버 조회·변경 전환 (#238)

- 기준 main `3c98bab`과 `feat/238-notification-prefs` 원격 ref의 동일 SHA를 편집 전에 확인했다.
- 구현: `frontend/lib/profileApi.ts`(신규)가 `GET/PATCH /api/profile`(F-13)을 호출하고 응답의 `id`가 세션 사용자와 같고 두 설정이 불리언인지 검사한다. `notificationPrefsStore`의 `fetchPrefs`·`updatePref`가 서버 주소 설정 시 이 경로를 쓰고, 미설정 시 기존 직접 조회·수정을 유지한다. 기존 낙관적 변경·키별 순차 큐·확인 값 복원·계정 전환 차단은 그대로이며 예외도 잡아 값을 되돌린다. 서버 코드는 바꾸지 않았다.
- 검증: 신규 `tests/notificationPrefsStore.test.mjs` 8개가 기존 store에서 0/8, 변경 후 8/8. 응답 사용자 ID 확인만 끄면 2개가 실패함을 확인 후 복구. typecheck·lint·avatar·핵심 119개·흐름·하네스 6개, 추적·신규 파일 prettier 통과. 서버 변경이 없어 Maven은 로컬에서 다시 실행하지 않았고 CI 결과로 확인한다.
- 리뷰에서 수정한 문제: 계정 전환 테스트가 첫 조회 전송 전에 변경을 시작해(기존 설계상 첫 조회는 요청 전에 중단) 두 번째 조회를 잘못 붙잡고 시간 초과했다. 첫 조회 전송을 기다린 뒤 변경하도록 고쳤다.
- 남은 점: 조회 실패 시 화면에는 기존처럼 기본값이 남고 오류 표시가 없다(기존 동작 유지, 새 UI는 범위 밖). 변경 실패도 값만 되돌리고 메시지는 없다.
- 변경 파일: `frontend/lib/profileApi.ts`, `frontend/stores/notificationPrefsStore.ts`, `frontend/tests/notificationPrefsStore.test.mjs`, `backend/README.md`, `plan.md`, `LOG.md`.
- 미확인: 실제 설정 화면·실기기, 실계정 연동, 운영 배포.

## 2026-12-01 — F-12 본인 코디 삭제 서버 전환 (#236)

- 기준 main `2963670`과 `feat/236-delete-outfit` 원격 ref의 동일 SHA를 편집 전에 확인했다.
- 서버: `DELETE /api/outfits/{id}`(`OutfitDeleteService`, `OutfitWriter.deleteOwned`). 본인 행만 지우고 `204`, 타인/없는/이미 지운 기록은 `404`. 테스트 DB 권한과 배포용 역할 SQL 초안에 outfits DELETE를 추가했다.
- 앱: `removeOutfit`이 서버 주소 설정 시 새 경로를 사용한다. 기존 낙관적 제거·실패 시 원래 자리 복원·늦은 목록/상세 차단을 유지하고 `404`는 이미 지워진 것으로 보고 성공 처리한다. 예외도 결과로 반환한다.
- 저장 재시도와 삭제의 경합: 서버의 중복 저장 보호는 행이 있을 때만 동작해, 삭제 뒤 같은 요청 ID를 다시 보내면 기록이 되살아난다. 새 테이블(구조 변경) 대신 앱이 삭제 중·삭제한 ID의 저장 재시도를 보내지 않게 했다. 앱 재시작 뒤 재전송은 보호 범위 밖이며 현재 화면 흐름에서는 생기지 않는다.
- 검증(Java 25.0.2): `./mvnw --batch-mode clean verify` 통과. 전환 전 스키마 105개 중 95 통과·10 건너뜀, 자체 스키마 104 통과·1 건너뜀. 신규 5개: 본인 삭제와 재조회 제외·다른 기록 보존, 반복 삭제 404, 타인/없는 기록 404와 불변, 토큰·ID·사용자 지정 쿼리·목록 경로 DELETE 405, DB 실패 500 비노출. 평가 유효성: DELETE의 사용자 조건을 빼면 타인 기록 보존 테스트가 실패함을 확인 후 복구.
- 앱: store 검사 기존 코드 38/47 → 47/47(신규 7개, 예전 직접 삭제 mock을 전제한 기존 테스트 4개와 `outfitDiaryFreshness` 1개를 서버 전송 경로에 맞춤). 재전송 차단 조건만 끄면 해당 테스트 1개만 실패함을 확인. typecheck·lint·avatar·핵심 111개·흐름·하네스 6개 통과, 추적 파일 prettier 통과(로컬 `.github/modernize/` 로그 파일 문제는 F-11 기록과 같음).
- 리뷰에서 수정한 문제: 삭제 중 계정이 바뀌면 세션 확인 결과보다 계정 변경을 먼저 확인해 이전 화면에 "로그인이 필요해요" 오류가 뜨지 않게 했다. 늦은 목록 테스트의 기대값이 기존 설계(삭제 시작 시 진행 중 목록 응답 폐기)와 달라 테스트를 고쳤다.
- 변경 파일: `backend/src/main/java/com/clothic/backend/outfit/`(OutfitController, OutfitWriter, 신규 OutfitDeleteService), 테스트 `OutfitDeleteApiTest`·`OutfitDeleteFailureTest`, `backend/src/test/resources/db/99-grants.sql`·`owned/99-grants.sql`, `backend/README.md`, `docs/operations/CICD.md`, `frontend/lib/outfitsApi.ts`, `frontend/stores/outfitStore.ts`, `frontend/tests/outfitStore.test.mjs`, `frontend/tests/outfitDiaryFreshness.test.mjs`, `plan.md`, `LOG.md`.
- 미확인: 실제 Supabase 개발 역할 DELETE 권한·실계정 연동, 실기기 화면, 운영 배포.

## 2026-12-01 — F-11 본인 코디 즐겨찾기 서버 전환 (#222)

- 사용자가 S-03보다 F-11을 먼저 하기로 선택했다(앱에 Supabase 직접 호출이 남아 있어 로그인만 먼저 바꾸면 해당 기능이 멈추기 때문). 기존 이슈 #222의 원격 브랜치 `feat/222-outfit-favorites`(커밋 없음, ca20f7c)를 main `898d7ea`로 앞당겨 push하고 원격 ref가 같은 SHA임을 확인한 뒤 편집했다. 사라진 임시 작업 트리 기록 4개를 `git worktree prune`으로 정리했다(디렉터리가 없는 기록만 제거).
- 서버: `PATCH /api/outfits/{id}/favorite`(`OutfitFavoritePatch`·`OutfitFavoriteService`, `OutfitWriter.updateFavorite`). `isFavorite` 불리언 한 필드만 받고 본인 행만 바꾼 뒤 같은 트랜잭션에서 재조회한다. 테스트 DB 권한에 `is_favorite` 열 UPDATE를 추가했고 배포용 역할 SQL 초안(CICD)도 맞췄다.
- 앱: `toggleFavorite`이 서버 주소 설정 시 세션 토큰으로 새 경로를 호출한다. 낙관적 변경·ID별 순차 큐·삭제/계정 전환 보호는 그대로이며, 응답 ID·값이 요청과 다르면 실패로 본다. 예외를 결과로 반환하게 해 기존 직접 쓰기 경로의 예외도 화면을 멈추지 않는다.
- 검증(Java 25.0.2): `./mvnw --batch-mode clean verify` 통과. 전환 전 스키마 100개 중 90 통과·10 건너뜀, 자체 스키마 99 통과·1 건너뜀. 신규 6개: 값 변경과 다른 필드 보존·재조회, 연속 변경의 마지막 값, 타인/없는 기록 404와 불변, 입력 형식 19종 400, 토큰·ID·사용자 지정 쿼리, DB 실패 500 비노출. 평가 유효성: UPDATE의 사용자 조건만 빼면 재조회 404로 트랜잭션이 되돌려져 테스트가 통과했고(이중 보호), 트랜잭션까지 빼면 타인 기록 보존 테스트가 실패함을 확인한 뒤 복구했다.
- 앱: store 검사 기존 코드 31/40 → 변경 후 40/40(신규 8개 + 기존 1개를 새 전송 경로에 맞춤). `npm --prefix frontend run check`의 각 단계(typecheck·lint·avatar·핵심 104개·흐름·하네스 6개)를 개별 실행해 통과했다. format 단계는 저장소 밖 도구가 만든 추적되지 않는 `.github/modernize/` 로그 파일 때문에 로컬에서 실패해, 추적 파일만 대상으로 prettier 검사를 실행해 통과를 확인했다(해당 파일은 건드리지 않음).
- 리뷰에서 수정한 문제: 연속 입력 테스트의 대기 루프가 요청이 오지 않으면 끝나지 않아 기존 코드 비교 실행이 멈췄다. 대기 횟수 제한과 실패 메시지를 넣었다.
- 변경 파일: `backend/src/main/java/com/clothic/backend/outfit/`(OutfitController, OutfitWriter, 신규 OutfitFavoritePatch·OutfitFavoriteService), 테스트 `OutfitFavoriteApiTest`·`OutfitFavoriteFailureTest`, `backend/src/test/resources/db/99-grants.sql`·`owned/99-grants.sql`, `backend/README.md`, `docs/operations/CICD.md`, `frontend/lib/outfitsApi.ts`, `frontend/stores/outfitStore.ts`, `frontend/tests/outfitStore.test.mjs`, `plan.md`, `LOG.md`.
- 미확인: 실제 Supabase 개발 역할에 `is_favorite` UPDATE 권한을 추가하지 않았고 실계정 연동 검사도 하지 않았다. 실제 화면·실기기·운영 배포는 포함하지 않는다.

## 2026-11-13 — S-02 이메일 회원가입·로그인·토큰 발급 (#233)

- 기준 main `d615108`과 `feat/233-email-auth` 원격 ref의 동일 SHA를 편집 전에 확인했다. 설계(이메일 인증 없이 즉시 로그인, 접근 15분·갱신 30일, HS256)는 사용자가 승인했다.
- 구현: `POST /api/auth/signup·login·refresh·logout`. 비밀번호는 BCrypt 해시, 갱신 토큰은 SHA-256 해시만 저장한다. 갱신은 한 문장의 UPDATE로 폐기하고 새 토큰을 같은 트랜잭션에서 저장한다. 폐기된 지 10초가 지난 토큰의 재사용은 같은 로그인의 토큰 전체를 폐기한다. Flyway `V2`로 users에 email·password_hash, refresh_tokens 테이블을 추가했다.
- 설정: `CLOTHIC_AUTH_SIGNING_SECRET`(32바이트 이상)이 있을 때만 자체 인증이 켜지고 서버가 발급한 토큰만 받는다. Supabase 검증 설정과 함께 두면 기동하지 않는다. 서명 키가 없는 기존 설정의 동작은 그대로다. 새 라이브러리는 추가하지 않았다(이미 포함된 Spring Security·Nimbus 사용).
- 리뷰에서 수정한 문제: 토큰 없이 호출하는 공개 경로에서 400·409 응답이 401로 바뀌었다. 오류 응답을 만드는 내부 전달이 인증 필터에 막혔기 때문이며, 내부 오류 전달만 허용하도록 고쳤다. 외부에서 `/error`를 직접 호출하는 요청은 여전히 인증이 필요하다. 테스트 실행 로그에 테스트 비밀번호·서명 키가 남지 않는 것도 확인했다.
- 검증(Java 25.0.2): `./mvnw --batch-mode clean verify` 통과. 전환 전 스키마 94개 중 84 통과·10 건너뜀(자체 인증 API 테스트는 계정 열이 있는 자체 스키마에서만 실행), 자체 스키마 94개 중 93 통과·1 건너뜀(RLS 확인). 추가한 테스트 13개: 전체 흐름, 틀린 비밀번호와 없는 이메일의 동일 응답, 대소문자·공백 중복, 동시 가입 4건 중 1건 성공, 입력 검사 10종, 다른 키·만료·다른 발급자·Supabase 형식 토큰 거부, 재사용 시 폐기와 즉시 재시도 유지, 갱신 토큰 만료, 두 사용자 격리, 원문 미저장, 미활성 시 경로 닫힘, 설정 충돌·짧은 키 거부.
- 변경 파일: `backend/src/main/java/com/clothic/backend/auth/`의 신규 8개(AccessTokenIssuer, AccountStore, AuthController, AuthRequests, AuthService, LocalAuthProperties, RefreshTokenStore, TokenResponse)와 SecurityConfig·SupabaseJwtDecoderFactory, `application.properties`, `db/migration/V2__email_accounts_and_refresh_tokens.sql`, 테스트 `AuthApiTest`·`LocalAuthConfigurationTest`·`OwnedSchemaMigrationTest`, `src/test/resources/db/owned/99-grants.sql`, `backend/README.md`, `plan.md`, `LOG.md`.
- 미확인·남은 것: 앱은 아직 연결하지 않았다(S-03). 실제 서버 DB에 적용하지 않았다(S-07). 이메일 소유 확인이 없어 남의 주소로 가입할 수 있다(S-04). 로그인 시도 횟수 제한이 없다(R-02 조건 ⑥으로 추가). 로그아웃 후에도 접근 토큰은 최대 15분 유효하다.

## 2026-11-13 — S-01 서버 소유 DB 스키마 (#231)

- 기준 main `7432fde`와 `feat/231-owned-db-schema` 원격 ref의 동일 SHA를 편집 전에 확인했다. 이력 관리 도구는 사용자가 Flyway를 승인했다.
- 구현: `spring-boot-starter-flyway`·`flyway-database-postgresql` 추가, `backend/src/main/resources/db/migration/V1__initial_schema.sql`(users·profiles·items·outfits·notifications, 인덱스, 계정 생성 시 프로필 트리거). `auth.users`·`auth.uid()`·RLS를 쓰지 않고 열 이름·형식은 전환 전과 같게 유지했다. `spring.flyway.enabled`는 `CLOTHIC_DB_MIGRATE`(기본 false)로만 켜지므로 Supabase 연결에는 아무것도 실행되지 않는다. 서버 실행 코드는 바꾸지 않았다.
- 테스트: `TestDatabase`가 `clothic.test.schema` 속성으로 전환 전 스키마와 자체 스키마를 고르고, Maven이 같은 테스트를 두 번 실행한다. 테스트의 계정 준비를 `auth.users` 직접 삽입에서 공통 도우미로 바꿨다. `OwnedSchemaMigrationTest` 4개를 추가했다.
- 검증(Java 25.0.2): `./mvnw --batch-mode clean verify` 통과. 전환 전 스키마 81/81, 자체 스키마 80 통과·1 건너뜀(RLS 확인은 대상 없음). 평가 유효성 확인으로 V1의 `image_path` 열 이름을 틀리게 바꾸면 자체 스키마 실행이 "missing column"으로 실패하고 전환 전 실행은 영향이 없음을 확인한 뒤 원본으로 복구했다.
- 리뷰에서 확인한 점: `users`에 로그인용 열을 미리 넣지 않았다(S-02 범위). 프로필 생성은 기존 계약 유지를 위해 트리거로 두었고 S-02에서 가입 처리와 함께 다시 판단한다.
- 변경 파일: `backend/pom.xml`, `backend/src/main/resources/application.properties`, `backend/src/main/resources/db/migration/V1__initial_schema.sql`, `backend/src/test/java/com/clothic/backend/item/TestDatabase.java`, 테스트 7개(계정 준비 방식), `backend/src/test/java/com/clothic/backend/schema/OwnedSchemaMigrationTest.java`, `backend/src/test/resources/db/owned/*.sql`, `backend/README.md`, `plan.md`, `LOG.md`.
- 미확인: 실제 서버의 PostgreSQL에는 적용하지 않았다(S-07). 앱 코드는 변경하지 않아 앱 검사는 CI 결과로 확인한다.

## 2026-11-13 — Supabase 독립 결정 반영 (#229)

- 사용자 결정: 로그인까지 포함해 Supabase를 쓰지 않고 직접 만든 서버에서 처리한다. 실제 가입자는 있으나 활성 사용자가 없다고 판단해 기존 계정·데이터를 옮기지 않고 새로 시작한다. API 주소에는 보유한 `jinhyunji.kr`을 사용한다. Supabase 정지 원인은 장기간 미사용 자동 정지라고 확인했다.
- 기준 main `12ab258`과 `docs/229-supabase-independence` 원격 ref의 동일 SHA를 편집 전에 확인했다.
- 반영: ADR-004 추가(ADR-002·003과의 관계, 단계별 순서, 받아들이는 부담), plan.md 전제 수정과 S-01~S-09 추가, R-02 조건 갱신, CICD §9의 용량 권장(2GB)·하위 주소·Supabase 상태 확인, 사용자 작업 항목, 마이그레이션 참고 문서 상단 안내.
- 확인: `jinhyunji.kr`에 이미 주소 기록이 있어 도메인 자체는 건드리지 않고 하위 주소(제안 `clothic-api.jinhyunji.kr`)를 쓰도록 적었다. 현재 앱의 Supabase 인증 호출(가입·비밀번호 로그인·재설정·비밀번호 변경·Apple·Kakao·계정 삭제 함수)을 main 코드에서 확인해 S 항목 범위에 반영했다.
- 변경 파일: `docs/architecture/ADR.md`, `plan.md`, `docs/operations/CICD.md`, `docs/operations/USER_ACTION_ITEMS.md`, `docs/migration/SPRING_BOOT_MIGRATION_PLAN.md`, `LOG.md`. 코드 변경 없음. 로컬 앱·서버 검사는 생략하고 추가한 링크·앵커와 `git diff --check`를 확인했다. 구현·DNS 등록·인스턴스 생성·Supabase 변경은 하지 않았다. 2GB 플랜과 하위 주소 이름은 제안이며 미확정이다.

## 2026-11-13 — J-01 Java 25 런타임 업그레이드 재검증·반영 (#227)

- 사용자 결정에 따라 Java 25 업그레이드를 최신 main `685de24`에서 다시 적용했다. `chore/227-java-25-upgrade` 원격 ref의 동일 SHA를 편집 전에 확인했다. 기존 로컬 전용 브랜치 `appmod/java-upgrade-20261111071938`는 변경하지 않았다.
- 변경: `backend/pom.xml`의 `java.version` 21 → 25, 서버 CI 작업 이름과 JDK 25, 루트·서버 README, ARCHITECTURE, ADR-003, CICD(서버 CI 설명·R-02 배포 런타임)의 현재 Java 버전 서술. F-01 등 과거 Java 21 검증 기록은 그대로 둔다.
- 검증: 수정 전 Java 21.0.13에서 `./mvnw --batch-mode clean verify` 77/77 통과(baseline). 수정 후 Java 25.0.2(로컬 `~/.jdk`의 Microsoft 빌드)에서 같은 명령 77/77 통과. 실패 응답 테스트가 의도적으로 남기는 오류 로그 외 빌드 오류 없음. GitHub CI는 Temurin 25를 사용하며 결과는 해당 PR에서 확인한다.
- 미확인: 이번에는 커버리지·의존성 취약점 검사를 다시 실행하지 않았다. 배포 서버의 Java 25 런타임 설치와 1GB 메모리에서의 동작은 R-02에서 확인한다. 앱 코드는 변경하지 않아 `npm --prefix frontend run check`는 CI 결과로 확인한다.

## 2026-11-13 — R-02 배포 선행 조건 정리 (#225)

- 백엔드 배포·데이터베이스 계획을 main `8e1dafa` 기준으로 점검하고 배포 실행 전 확인할 조건을 문서에 반영했다. `docs/225-r02-deploy-prerequisites` 원격 ref의 동일 SHA를 편집 전에 확인했다.
- 반영 내용: 첫 배포 Java 21 고정, Supabase 프로젝트 정지 원인·요금제 확인, 개발 역할과 분리한 배포용 DB 역할 SQL 초안과 확인 조회, 도메인 기반 HTTPS 권장, JVM 힙 상한 명시, 서버 장애 시 앱 복귀 기준. Java 25 업그레이드는 로컬 전용 브랜치에만 있고 main에 없으므로 plan.md에 J-01 미완료 항목으로 등록했다. 해당 브랜치는 변경하지 않았다.
- 읽기 전용 확인: `npx supabase projects list`에서 Clothic 프로젝트 `ACTIVE_HEALTHY`, 리전 `ap-northeast-2`. 요금제와 11-12 정지 원인은 확인하지 못했다. 역할 SQL은 main 서버 코드의 SQL·개발 역할 권한 기록과 대조해 작성했으며 실행하지 않았다.
- 변경 파일: `plan.md`, `docs/operations/CICD.md`, `docs/operations/USER_ACTION_ITEMS.md`, `LOG.md`. 코드 변경 없음. 로컬 앱·서버 검사는 생략하고 추가한 문서 링크·앵커와 `git diff --check`를 확인했다. 역할 생성·인스턴스 생성·배포는 수행하지 않았고 R-02는 `[ ]`로 유지한다.

## 2026-11-12 — R-02 AWS Lightsail 배포 대상 선택·절차 준비 (#223)

- 사용자가 기능 전환보다 배포 대상 결정을 우선한 뒤 AWS를 선택했다. 제안했던 Lightsail 서울 `ap-northeast-2`, Linux/Unix 공개 IPv4·1GB 가상 서버를 첫 검증 대상으로 기록했다. Supabase Auth·PostgreSQL은 유지한다. 실제 메모리 여유는 미확인이며 7 USD는 월 최대 기본 요금으로 총 청구액 보장이 아니다.
- 기준 main `ca20f7c`를 원격과 대조하고 `docs/223-aws-lightsail-deployment` 원격 ref의 동일 SHA를 편집 전에 확인했다. 별도 작업 트리에서 문서만 수정해 원본 Java 업그레이드 브랜치와 진행 중인 F-11 변경을 보존했다.
- 변경 파일: `docs/architecture/ADR.md`, `docs/operations/CICD.md`, `plan.md`, `LOG.md`. 계정 접근·HTTPS 주소·Java 21 실행 JAR·환경변수·고정 IP/방화벽·오류 관측·이전 서버 버전 복귀·실환경 인증/DB 조회 검증을 준비 절차로 적었다. 실행 구성과 리소스는 아직 생성하지 않았다.
- AWS 공식 요금·서울 지원·고정 IP·방화벽, NGINX 역방향 프록시, Let's Encrypt IP 인증서 지원 범위를 확인했다. 공식 자료는 제품 기능·요금의 근거이며 Clothic의 배포 성공 근거가 아니다. 현재 서버 설정·Java 버전은 main 코드와 대조했다. 관련 문서의 로컬 링크 13개(앵커 포함)와 `git diff --check`가 통과했다.
- 코드 변경 없음. 로컬 앱·서버 실행 검사는 생략하며 GitHub 앱·서버 CI와 통합 상태는 해당 작업 PR에서 확인한다. AWS 계정 접근과 HTTPS 주소는 확인 대기이며 실제 서버 배포·복귀·실기기 검증을 수행하지 않았다. R-02는 `[ ]`로 유지한다.

## 2026-11-12 — F-10 본인 코디 기분·메모 수정 전환 완료 (#220)

- 기준 main `2cf50a0`과 `feat/220-update-outfit-diary` 원격 ref 일치 확인 후 편집했다. 현재 수정 경로는 홈 index.tsx의 saveMood/saveMemo → updateDiary → 세션 토큰 PATCH /api/outfits/{id} → 본인 행의 제공된 열만 수정 → 전체 응답의 기분/메모 확인 → 편집 종료/실패 재시도다. 날짜·착장 전체 편집 UI를 새로 만들지 않고 기존 동작을 전환했다. 사용자 원본 Java 업그레이드 브랜치는 보존했다.
- 서버는 기분·메모만 받고 null(지우기)/미제공(유지)을 구분한다. 현재 화면과 같은 기분 6종·메모 100 UTF-16 단위 제한을 적용하며 제공하지 않은 과거 기분/긴 메모는 보존한다. SQL은 사용자와 코디 ID를 함께 조건으로 제공한 열만 바꾸고 같은 트랜잭션에서 재조회한다. 다른 필드 불변, 타인/없는 기록 404, 잘못된 필드/ID/사용자 지정 400, 무효 토큰 401, DB 실패 500·접속 정보 미노출을 확인했다.
- 리뷰에서 기존 순차 큐가 앞선 성공 응답을 버린 뒤 최신 부분 수정이 실패하면 화면과 DB 값이 달라지는 흐름을 확인했다. 응답별 확인 값을 유지하고 최신 요청 종료 시 성공한 기분/메모를 적용한다. 신규 전체 응답으로 즐겨찾기 등 다른 필드를 덮지 않는다. 재조회 후에는 확인 값도 새로 맞추며, 늦은 상세·삭제 실패 복원·계정 전환과 대기 요청 차단을 함께 검사했다. SDK/직접 쓰기 예외도 결과로 반환해 홈의 저장 중 상태가 끝나게 했다.
- 고정 store 검사 25/32 → 32/32, 같은 evaluator/fixture/runtime/environment hash와 모든 gate 통과·adopted. 새 8개 중 늦은 목록 보호 1개는 기존 코드도 통과했고 나머지 7개가 개선됐다. 추가 최신성 검사 3개는 재조회 후 수정 실패·빈 store의 늦은 상세·재조회 후 삭제 실패 복원을 확인했다. 근거: `.autoresearch/f10-evaluator.json`, `.autoresearch/f10-evaluation.jsonl`.
- 앱 `npm --prefix frontend run check` 통과(핵심 96개·흐름 8/8·하네스 6개, 기존 아바타 경고 4개). 서버 `./mvnw --batch-mode verify` 77개 통과(부분 수정 6개·DB 실패 1개 추가). 첫 서버 검사에서 테스트 클래스 간 아이템 UUID가 겹친 fixture 오류 6개를 확인해 ID를 분리한 뒤 전체 검사를 통과했다.
- 실제 개발 역할에 outfits mood/memo 열 UPDATE만 추가했다. table UPDATE=false, mood/memo=true, favorite/owner/date UPDATE와 DELETE=false를 조회로 확인했으며 스키마·RLS 정책은 변경하지 않았다. 실제 ES256 토큰·DB·HTTP·authStore/outfitStore 검사 24개 통과: 두 계정 부분 수정/지우기·다른 필드 보존·기존/새 조회 일치, 거부/사전 요청, 순차 부분 수정, 실제 첫 성공 후 주입한 후속 500의 확인 값 복구, 계정 전환 뒤 늦은 수정 차단과 원래 사용자 재조회, 기존 저장/목록/상세 회귀를 포함한다.
- 응답 지연·HTTP 500은 명시적으로 주입했고 연결 실패는 닫은 해당 서버 핸들과 실제 fetch 거부로 확인했다. 실기기 화면·운영 배포는 포함하지 않는다. 임시 계정 두 개와 해당 데이터만 정리한 뒤 기존 items/profiles/outfits 건수·전체 행 지문 일치를 확인하고 비밀 파일을 제거했다. 근거: `.autoresearch/f10-live-verification.json`.
- 변경 요청: [PR #221](https://github.com/Catsmanager/Clothic/pull/221), 이슈 #220. GitHub 자동 검증·main 통합 상태는 해당 PR 참조.

## 2026-11-12 — F-09 코디 서버 저장·재조회 전환 완료 (#218)

- 기준 main `fde7d80`과 `feat/218-save-outfits` 원격 ref 일치 확인 후 편집했다. 경로: 만들기 → SaveOutfitSheet/useSaveOutfitForm의 요청 UUID → addOutfit → 토큰 POST /api/outfits → 본인 행 저장 → store 반영·홈 이동 → 목록/상세 재조회. 기존 화면의 연속 클릭 방지, 실패 시 입력 유지와 성공 시 이동을 보존했다. 사용자 원본 Java 업그레이드 브랜치는 변경하지 않았다.
- 서버는 요청 ID·실제 날짜·기분/날씨·메모·아이템/색상만 받는다. 메모 100 UTF-16 단위는 기존 SaveOutfitMemoField의 maxLength=100에서 확인했다. 아이템 1~100개·ID 120자 이하·중복 없음, 선택된 아이템의 #RRGGBB만 허용한다. 서버 카탈로그 정적 ID 또는 본인 소유 UUID를 확인하고 다른 사용자 소유/없는 아이템은 400이다. 과거 기록의 미해석 ID·빈 착장·기분 문자열 읽기는 좁히지 않는다.
- 요청 UUID를 기존 PK로 사용해 최초 201·같은 내용 재시도 200·다른 내용/충돌 409로 처리한다. 같은 날짜의 다른 요청을 제한하지 않는다. ON CONFLICT DO NOTHING과 본인 행 재조회가 같은 트랜잭션에서 실행되어 동시 4건도 한 행과 같은 생성시각을 유지했다. 중복 보호는 행이 존재하는 동안이며 삭제 이후 재생/경합 방지는 F-12 완료 기준에 남겼다. 새 테이블·정책 변경은 없고 개발 역할에는 outfits INSERT만 추가했다(UPDATE/DELETE 불허).
- 앱은 한 번 연 저장 시트의 재시도에 UUID를 유지하며, 설정된 서버 오류 때 직접 쓰기로 우회하지 않는다. 계정 변경 뒤 늦은 저장 결과와 로컬 삭제된 ID는 반영하지 않고 서버 취소를 주장하지 않는다. 이전 중복 응답으로 현재 메모/즐겨찾기를 덮지 않으며 늦은 목록에서도 새 로컬 기록을 보존한다. 기존 직접 쓰기는 서버 주소 미설정 시 유지한다.
- 고정 실제 store 검사 16/24 → 24/24, 새 저장 검사 8개 baseline 실패/candidate 성공. evaluator/fixture/runtime/environment hash 일치, 모든 gate 통과·adopted. 근거: `.autoresearch/f09-evaluator.json`, `.autoresearch/f09-evaluation.jsonl`. 사용자 행동·리텐션 개선 수치가 아니다.
- `npm --prefix frontend run check` 통과(핵심 82개·흐름 8/8·하네스 6개, 기존 아바타 경고 4개). 서버 `./mvnw --batch-mode verify` 70개 통과(저장 API 8개·실패 응답 1개 추가): 전체 필드 재조회, 재시도/충돌·같은 날짜 다중 저장·null 필드·동시 요청·타인 아이템/키 충돌·입력/인증 거부·과거 행 보존·SQL/접속 정보 미노출.
- 실제 ES256 토큰·DB·HTTP·authStore/outfitStore 검사 18개 통과. A 5개/B 1개 코디로 서버 저장·기존/새 조회·상세 복원, 동시 저장·생성시각 보존·동일 요청 재시도, 임의 소유자/잘못된 입력·타인 아이템 거부, 저장/상세/목록 응답 지연 중 계정 전환·로그아웃·오류/재시도 확인. 응답 지연과 HTTP 500은 명시적 검증 주입이며 네이티브 화면·실기기·운영 배포는 확인하지 않았다.
- 임시 계정 두 개와 그 데이터만 정리했다. 검증 전/정리 후 기존 items/profiles/outfits 건수·정렬된 전체 행 지문이 일치했고 비밀 파일을 제거했다. 근거: `.autoresearch/f09-live-verification.json`.
- 최종 포맷 검사에서 실연동 검증 스크립트의 체인 줄바꿈 차이를 정리하고 코드 동작 불변을 확인했다. 변경 요청: [PR #219](https://github.com/Catsmanager/Clothic/pull/219), 이슈 #218. GitHub 자동 검증·main 통합 상태는 해당 PR 참조.

## 2026-11-12 — F-08 코디 상세 서버·앱 전환 완료 (#216)

- 기준 main `b6b7824`와 `feat/216-outfit-detail` 원격 ref 일치 확인 후 편집했다. 경로: 상세 딥링크/새로고침 → fetchOutfitById → 세션 토큰 GET /api/outfits/{id} → 인증 사용자+코디 ID 조건 → 빈 store 복원 → 오류/없음 상태·재시도·목록 복귀. 사용자 원본 Java 업그레이드 브랜치는 보존했다.
- 본인 기록만 200, 타인/없는 기록은 같은 404이며 ID만으로 먼저 조회하지 않는다. 잘못된 UUID·사용자 지정 쿼리 400, 누락/변조 토큰·비UUID 주체 401, DB 오류 500·접속 정보 미노출을 확인했다. 목록과 같은 필드·과거 ID·색상·날짜·생성시각을 그대로 반환하고 새 스키마/쓰기 권한은 추가하지 않았다.
- 앱은 404를 found:false/error:null로 구분하고 다른 실패는 오류로 종료한다. 설정된 서버 실패 때 직접 조회로 우회하지 않는다. 먼저 완료된 전체 목록·mutation·삭제, 계정 변경·로그아웃 뒤의 단건 응답은 현재 store를 덮지 않는다. 응답 ID를 검사하고 본문 읽기까지 제한 시간을 유지한다. 리뷰에서 대문자 UUID의 화면 조회 불일치를 정규화했고 잘못된 비문자열 경로가 예외나 무한 로딩이 되지 않게 방어했다.
- 고정 실제 store 검사: 기존 9/16 → 구현 16/16, 새 상세 검사 7개 전부 baseline 실패/candidate 성공. evaluator/fixture/runtime/environment hash 일치와 모든 gate 통과, adopted 기록. 이후 문구·UUID 경로 보완은 최종 전체 검사와 실환경 검증으로 확인했다. 근거: `.autoresearch/f08-evaluator.json`, `.autoresearch/f08-evaluation.jsonl`. 리텐션·화면 점수로 해석하지 않는다.
- `npm --prefix frontend run check` 통과(핵심 71개·흐름 8/8·하네스 6개, 기존 아바타 경고 4개). 서버 `./mvnw --batch-mode verify` 61개 통과(상세 5개·DB 실패 1개 추가). 실제 ES256 토큰·DB·HTTP·authStore/outfitStore 연동 14개 통과: 두 계정 상세 복원과 목록 필드 일치, 타인/없는 기록·잘못된 ID/사용자 지정 거부, 상세·목록 지연 중 계정 전환/로그아웃, 오류·재시도·자동 우회 없음. 응답 지연과 HTTP 500은 검증 주입이며 네이티브 화면·실기기는 확인하지 않았다.
- 표식을 다시 확인한 임시 계정 두 개와 그 계정 데이터만 정리했다. 검증 전/정리 후 기존 items/profiles/outfits 건수·정렬된 전체 행 지문이 일치했고 비밀 파일을 제거했다. 근거: `.autoresearch/f08-live-verification.json`. 운영 배포는 R-02/R-04에 남긴다.
- 변경 요청: [PR #217](https://github.com/Catsmanager/Clothic/pull/217), 이슈 #216. GitHub 자동 검증·main 통합 상태는 해당 PR 참조.

## 2026-11-12 — F-07 코디 목록 서버·앱 전환 완료 (#214)

- 기준 main `19e32a1`과 `feat/214-outfit-list` 원격 ref가 일치함을 편집 전에 확인했다. 사용자 원본 Java 업그레이드 브랜치는 변경하지 않았다. 경로: 홈/캘린더/저장한 코디/분석 화면 → 기존 fetchOutfits → 세션 토큰 GET /api/outfits → 인증 사용자 조건의 outfits 조회 → 현재 store 반영 → 오류 재시도/재방문.
- 기존 날짜·생성일 내림차순을 유지하고 완전히 같은 시각에는 ID 순서를 고정했다. Outfit 전체 필드, nullable 기분·날씨·메모, 색상 JSON, 과거 정적 ID/소유 UUID/미해석 ID를 보존한다. 사용자 지정 쿼리 400, 누락·변조·비UUID 주체 401, DB 실패 500 및 접속 정보 미노출을 검사했다. 스키마와 기존 RLS 정책은 변경하지 않고 개발 역할에 outfits SELECT만 추가했다.
- 앱은 서버 주소가 있을 때만 새 경로를 사용한다. 실패 시 자동 직접 조회를 하지 않으며 세션·요청 예외도 로딩을 종료한다. 리뷰에서 로컬 저장, 즐겨찾기 대기, 삭제 대기와 목록 재조회가 충돌하지 않는지 확인했고 실제 store 테스트를 추가했다. 기존 mutation 서버 전환은 후속 F 항목으로 유지한다.
- `npm --prefix frontend run check` 통과: 핵심 62개·소스 흐름 8/8·하네스 6개, 기존 아바타 경고 4개. `cd backend && ./mvnw --batch-mode verify` 55개 통과(코디 API 6개·실패 응답 1개 추가). 처음 앱 검사에서 신규 테스트 포맷 경고를 발견해 정리한 뒤 전체 검사를 통과했다.
- 실제 Supabase ES256 토큰/DB/서버와 실제 authStore/outfitStore 검사 9개 통과: 두 계정 빈 목록, 기존 앱 저장으로 만든 A 3개/B 1개 코디의 모든 필드·날짜/생성일 정렬 일치, 다른 사용자 격리, 사용자 지정/변조 거부, 계정 변경·로그아웃 뒤 지연 응답 차단, 서버 오류·연결 단절·재시도와 자동 우회 없음. 응답 지연과 HTTP 500은 검증 주입이며 실기기 화면은 검사하지 않았다.
- 표식을 재확인한 임시 계정 두 개와 해당 outfits/items/profiles만 정리했다. 검증 전/정리 후 기존 items/profiles/outfits 건수와 정렬된 전체 행 지문이 일치했고 비밀 파일을 제거했다. 근거: `.autoresearch/f07-live-verification.json`.
- 고정 wardrobe 평가기는 8 → 8, 모든 회귀 gate 통과이나 개선폭 0으로 evaluator 판정은 rejected다. `.autoresearch/f07-evaluation.jsonl`에 그대로 기록했다. 이 점수를 코디 API 기능이나 리텐션 개선으로 해석하지 않는다. F-07 완료 근거는 별도 명세의 서버·store·실환경 검증이며 운영 배포는 R-02/R-04에 남긴다.
- 변경 요청: [PR #215](https://github.com/Catsmanager/Clothic/pull/215), 이슈 #214. GitHub 자동 검증·main 통합 상태는 해당 PR 참조.

## 2026-11-12 — F-06 기본 옷의 서버 등록·앱 추가 전환 완료 (#212)

- F-05 병합 `6bdf02c`를 기준으로 `feat/212-add-catalog-items`를 만들고 같은 원격 ref 확인 후 변경했다. 실제 사용자 경로는 기존 item-select의 추가 버튼 → itemStore.addCatalogItem → 설정 시 POST /api/items → JWT 사용자 조건으로 items 등록 → 현재 계정 store 반영이다.
- 서버는 `catalogItemId`만 받고 앱 카탈로그와 일치 검사하는 메타데이터로 저장한다. 기존 부분 고유 인덱스와 `ON CONFLICT DO NOTHING`을 사용해 최초 201·중복 200, 같은 소유 UUID/기존 이름·생성시각 유지, 다른 사용자 분리와 동시 요청 한 행을 확인했다. 기존 catalog_item_id 없는 행과 정적 ID/소유 UUID 해석도 보존했다. 클라이언트 사용자 ID·임의 메타데이터·없는 템플릿은 거부한다.
- 앱 요청 모듈은 조회/추가의 토큰·본문까지 시간 제한·실행 시점 검증을 공유한다. 추가가 완료된 뒤 이전 목록 응답이 새 아이템을 지우는 회귀를 재현해 수정했다(관련 검사 20/21 → 21/21). 추가 성공 때 진행 중인 구조회와 로딩을 종료하고, 계정이 바뀌면 결과를 반영하지 않는다. 서버 저장까지 취소됐다고 표시하지 않는다.
- 앱 전체 검사 통과: 핵심 49개·흐름 소스 계약 8/8·하네스 6개(기존 아바타 경고 4개). Maven verify 48개 통과: 기존 39개 + 실제 PostgreSQL/HTTP 등록 8개·DB 오류 응답 1개. 서버/앱 카탈로그 일치 검사도 통과했다.
- 실환경 검사 13개 통과: 실제 ES256 사용자 두 계정의 등록·기존/새 조회 비교, 같은 템플릿 동시 등록 4건 → 한 행, 임의 소유자/메타데이터 거부, 추가·조회 응답 지연 중 계정 전환, 로그아웃·오류·재시도 및 출처 처리. 개발 역할에는 items INSERT만 추가하고 해당 테이블 UPDATE/DELETE 권한·다른 역할·RLS 정책은 바꾸지 않았다.
- 검증용 두 계정과 해당 행을 정리하고 기존 items/profiles/outfits 건수·전체 행 지문 일치를 다시 확인했다. 비밀 파일은 제거했다. 근거: `.autoresearch/f06-live-verification.json`. 네이티브 화면·실기기·운영 서버 배포는 포함하지 않는다. 응답 지연과 HTTP 500 주입 범위를 결과 파일에 구분했다.

- 변경 요청: [PR #213](https://github.com/Catsmanager/Clothic/pull/213). 자동 검증·main 통합 상태는 해당 PR 참조.

## 2026-11-12 — F-05 실제 Supabase 연결·조회 비교 완료 (#205 후속)

- 기준 `230cdba`, 기존 `feat/205-app-items-api`의 원격 ref가 같은 커밋임을 확인한 뒤 격리된 작업 트리에서 진행. 원본 Java 업그레이드 브랜치는 변경하지 않았다.
- 사용자 계속 진행 요청에 따라 기존 Clothic 프로젝트만 공식 관리 API로 재개했다. `INACTIVE` → `COMING_UP` → `ACTIVE_HEALTHY`, 공개 서명 키 주소의 HTTP 200과 사용 중인 ES256 키를 확인했다. 서명 키를 교체하거나 기존 비밀번호를 재설정하지 않았다.
- 없던 개발용 역할 `clothic_backend_dev`를 만들고 items/profiles 조회만 허용했다. 실제 JDBC 연결에서 현재 역할·RLS 우회·items SELECT 허용·INSERT 불허를 확인했다. 비밀번호는 무시된 `.env.local`(0600)에만 저장했다. 기존 역할과 RLS 정책은 변경하지 않았다.
- 첫 DB 연결의 Java 신뢰 경로 오류를 재현한 뒤, 공식 대시보드 소스에 지정된 루트 인증서를 사용해 `sslmode=verify-full`·`sslrootcert`로 연결을 확인했다. 인증서 검증을 끄지 않았다. 공식 인증서 SHA-256과 검증 범위는 `.autoresearch/f05-live-verification.json`에 기록했다.
- 브라우저 사전 요청이 인증 단계에서 401로 끝나는 문제를 재현해 명시적 출처 설정을 추가했다. `CLOTHIC_WEB_ALLOWED_ORIGINS`의 정확한 HTTP(S) 출처만 허용하며 미설정·다른 출처·지원하지 않는 메서드는 거부한다. 토큰 없는 실제 요청은 계속 401이다. 로컬 환경 실행 스크립트와 비밀값 없는 예제를 추가했다.
- 실제 store·Supabase 로그인/DB·Spring Boot 연결 검사 10개 통과: 두 사용자의 ES256 실토큰·빈 목록, 기존 쓰기 경로로 만든 소유 옷의 기존/새 조회 일치, 카탈로그 호환, 다른 사용자 지정·변조 토큰 거부, 계정 전환/로그아웃 뒤 늦은 응답 차단, 오류·재시도·자동 우회 없음, 브라우저 사전 요청 허용/거부. 응답 지연과 HTTP 500은 명시적으로 주입했다. 네이티브 UI·실기기 검증은 포함하지 않는다.
- 임시 검증 계정 두 개는 표식을 다시 확인하고 제거했다. 실제 profiles FK가 Auth 사용자 삭제를 제한하므로 해당 임시 계정의 items/profiles만 먼저 정리했다. 검증 전/정리 후 기존 items·profiles·outfits의 건수와 정렬된 전체 행 지문이 모두 일치했다. 로컬 임시 계정 비밀 파일도 제거했다.
- 검증: `npm --prefix frontend run check` 통과(핵심 42개·흐름 소스 계약 8/8·하네스 6개, 기존 아바타 경고 4개), `cd backend && ./mvnw --batch-mode verify` 39개 통과(출처 관련 7개 추가), 로컬 실행 스크립트 문법·실기동 health/사전 요청 HTTP 200·`git diff --check` 통과. F-05 완료. 운영 서버 배포·실기기 전체 회귀는 R-02/R-04에 남긴다.

- 실제 연결 검증 변경 요청: [PR #211](https://github.com/Catsmanager/Clothic/pull/211). GitHub 자동 검증·병합 상태는 PR 참조.

## 2026-11-11 — F-05 오류 복구·계정 전환 회귀 검증 (#205 후속)

- 브랜치: `feat/205-app-items-api`, 기준 `1ffd727954f17748eab080c6d4aa2636439abae8`. 기존 원격 브랜치를 같은 커밋으로 맞추고 ref 확인 후 수정. 동시에 진행 중인 Java 업그레이드와 분리하기 위해 `/private/tmp/clothic-f05-verification` 작업 트리를 사용했다.
- 실제 `itemStore`·`authStore`·Zustand를 실행하고 네이티브 SDK 및 외부 통신 경계만 대체한 테스트 6개 추가: 기존 직접 조회와 서버 응답 해석 일치, 계정 전환·로그아웃 뒤 늦은 응답 차단, 서버 오류 후 다른 사용자 데이터 비노출·재시도, 세션 없음, 세션 복원 예외 후 복구.
- 재현한 오류 2개 수정: `fetchItems`에서 세션 복원 등 예상 밖 예외가 나도 현재 요청의 로딩을 종료하고 재시도 오류를 표시한다. `itemsApi`는 헤더 수신 이후에도 본문 읽기가 끝날 때까지 10초 제한을 유지하고 `finally`에서 타이머를 정리한다.
- 같은 테스트로 수정 전 관련 14개 중 12개 통과·2개 실패, 수정 후 14개 통과. 전체 `npm --prefix frontend run check` 통과(핵심 42개·흐름 소스 계약 8/8·하네스 6개, 기존 아바타 경고 4개). 분리한 작업 트리에서 `cd backend && ./mvnw --batch-mode verify` 32개 통과(Java 21). 비교 기록은 `.autoresearch/f05-verification.jsonl`에 남겼다.
- 실환경 확인은 미완료: 로컬 `frontend/.env.local`에는 Supabase 공개 주소·anon key만 있고 `CLOTHIC_AUTH_*`·`CLOTHIC_DB_*` 및 검증용 사용자 토큰이 없다. 실제 프로젝트 공개 JWKS 주소는 일반 실행과 승인된 재실행 모두 DNS 해석 실패. 프로젝트 중지·삭제 여부나 현재 서명 방식은 이 실패만으로 판단할 수 없다.
- F-05는 `[ ]` 유지. 실제 Supabase 토큰·DB 역할 확인 후 두 조회 경로 결과와 계정 전환을 실제 환경에서 비교해야 한다. F-06과 운영 배포는 진행하지 않았다.
- GitHub 통합 추적: [PR #209](https://github.com/Catsmanager/Clothic/pull/209). 병합·CI 상태는 해당 PR 참조.
- 후속 읽기 전용 확인: 기존 Supabase 명령줄 인증으로 `npx --yes supabase projects list --output json` 실행 성공. 앱 설정과 일치하는 Clothic 프로젝트(`pjjkkwphdkqwqjhlayqe`)의 관리 상태가 `INACTIVE`로 반환됐다. 이는 확인 시점의 비활성 상태를 보여주며, 중지 이유·데이터 상태까지 증명하지 않는다. 프로젝트 재개는 기존 앱의 연결에도 영향을 주므로 사용자 선택을 요청했으며 아직 실행하지 않았다. 실제 인증·DB 설정 확인과 F-05 실연동은 계속 미완료다.

## 2026-11-10 — F-13 본인 프로필 조회·변경 서버 API (#207)

- 기준: main 082d751, 원격 feat/207-profile-api 동일 SHA 확인 후 편집. 선행 F-02 병합 확인.
- profile 패키지: Profile 엔티티(profiles, 읽기 + 두 불리언 설정만 변경), ProfileRepository(findById·save), ProfileService(본인 ID 조건), ProfileController GET/PATCH /api/profile. PATCH 본문은 Map으로 받아 허용 키 2개·불리언 타입을 직접 검사(Jackson 3의 미지 필드 기본 허용에 의존하지 않음). 행 없음은 404, 생성하지 않음.
- 테스트 DB 권한에 profiles select/update 추가. ProfileApiTest 5개: 가입 트리거가 만든 행 조회(username null, 기본값 true/false), 변경→재조회 복원·부분 변경 유지·타 사용자 불변, 빈/미지 키/비불리언/비JSON 400, 401, 404.
- 검증: Maven verify 32개 통과. 첫 실행에서 @JsonIgnoreProperties(ignoreUnknown=false)가 미지 키를 거부하지 않아(200) 명시적 키 검사로 교체 후 통과.
- 미확인: 앱의 알림 설정 화면 전환·재로그인 복원(F-14), 실제 Supabase DB 역할. 앱 코드 변경 없음.

## 2026-11-10 — F-05 앱의 내 옷 조회 서버 전환, 설정형 코드까지 (#205)

- 기준: main 9bec2c3, 원격 feat/205-app-items-api 동일 SHA 확인 후 편집. 선행 F-04 병합 확인.
- frontend/lib/itemsApi.ts 추가: EXPO_PUBLIC_CLOTHIC_API_URL 해석, Bearer 토큰, 10초 시간 제한(AbortController), 응답 실행 시점 검증(UserItem 형태, 비허용 카테고리 행 제외, 비허용 태그 제거, 깨진 형식은 전체 거부), 401/5xx/연결 실패/시간 초과를 사용자 메시지로 변환.
- stores/itemStore.ts fetchItems: 서버 주소가 설정된 경우에만 세션 토큰으로 새 API 호출. 미설정이면 기존 Supabase 직접 조회 유지. 늦은 응답 차단(generation/sequence)과 loading/loaded/error 규칙 유지, 실패 시 자동 우회 없음. addCatalogItem 등 쓰기 경로는 변경 없음.
- .env.example·types/env.d.ts·frontend/README.md에 설정 설명.
- 검증: tests/itemsApi.test.mjs 7개 추가, test:core 35개 통과, npm run check 통과(소유 계약 8/8·flow 8/8·하네스 6개), 웹 export 성공. evaluator·fixture는 변경하지 않음.
- 미완료: 실제 개발 환경에서 서버 경로와 기존 경로 결과 비교, 계정 전환·서버 오류 시 이전 사용자 데이터 미노출 확인. 서버의 Supabase DB 역할·실토큰 확인(USER_ACTION_ITEMS)이 먼저 필요해 plan F-05는 [ ] 유지.

## 2026-11-10 — F-04 내 옷 목록 API GET /api/items (#203)

- 기준: main 75ef7bf, 원격 feat/203-items-api 동일 SHA 확인 후 편집. 선행 F-03 병합 확인.
- ItemController(GET /api/items), ItemResponse(UserItem과 같은 9개 필드·순서), ItemContract(앱 constants/items.ts의 카테고리 7종·스타일 태그 10종과 mapRow 규칙 재현). 사용자 ID는 토큰 sub만 사용, userId/user_id 파라미터는 400, sub 비UUID는 401.
- 검증: Maven verify 27개 통과(기존 20 + ItemsApiTest 6 + ItemsApiFailureTest 1). 실제 HTTP + HS256 테스트 토큰 + 임베디드 PostgreSQL 17. DB 실패는 MockitoBean으로 DataAccessException을 던져 500과 오류 본문에 SQL·계정·password 문자열 없음을 확인. 이 테스트는 DB 설정 없이도 서버가 기동함을 함께 확인.
- 미확인: 실제 Supabase 토큰·DB 연결, 앱 전환(F-05). 앱 코드 변경 없음. ItemContract의 허용값은 앱 상수와 수동으로 맞춰야 하며 자동 동기화는 없다.

## 2026-11-10 — F-03 본인 아이템 데이터 조회 (#201)

- 기준: main 7876127, 원격 feat/201-items-repository 동일 SHA 확인 후 편집. 선행 F-02 병합 확인.
- Spring Data JPA + PostgreSQL 드라이버 추가. Item 엔티티(읽기 전용, items 테이블), ItemRepository(findByUserIdOrderByCreatedAtDescIdAsc만 노출), ItemQueryService(user_id 조건 고정, readOnly). ddl-auto=none, 미설정 시 기동 유지(initialization-fail-timeout=-1, JDBC 메타데이터 접근 끔). CLOTHIC_DB_* 환경변수.
- 로컬에 psql·Docker 없음 → 테스트 전용 임베디드 PostgreSQL 17.11(zonky, darwin-arm64 바이너리 추가, BOM으로 버전 고정). 테스트가 auth 스텁 → 저장소 migration 4개 → 권한 순으로 스키마를 만든다. migration이 빈 DB에서 순서대로 적용되지 않는 기존 문제(profiles 생성 전 alter)는 스텁에서 profiles를 미리 만들어 우회하고 USER_ACTION_ITEMS에 기록.
- 검증: Maven verify 20개 통과(기존 15 + DB 5). validate가 매핑 오류를 실제로 잡는지 열 이름을 틀리게 바꿔 실패 확인 후 복구. RLS 관찰: bypassrls 없는 역할은 JWT 문맥 없이 0행, request.jwt.claim.sub 설정 시 본인 행만. 백엔드 역할은 bypassrls + 서버 user_id 조건으로 설계.
- 미확인: 실제 Supabase DB 역할·권한·접속 경로, HTTP API(F-04). 앱 코드 변경 없음.

## 2026-11-10 — F-02 Supabase 사용자 토큰 서버 검증 (#199)

- 기준: main 7d6f179, 원격 feat/199-supabase-token-verification 동일 SHA 확인 후 편집. 변경 전 backend Maven verify 통과(baseline).
- Spring Security + OAuth2 Resource Server 추가. /api/health만 공개, 나머지 /api/**는 Bearer 토큰 필수. 서명·만료·iss·aud·sub 검증. 설정형 디코더: CLOTHIC_AUTH_JWK_SET_URI(ES256/RS256) 또는 CLOTHIC_AUTH_HMAC_SECRET(HS256) 중 하나, 둘 다 없으면 보호 경로 전부 401(fail-closed), 둘 다 있으면 기동 실패. GET /api/me가 검증된 sub를 반환.
- 테스트: HS256 10개, ES256+로컬 JWKS HTTP 서버 3개, 미설정 1개, health 1개 = 15개 통과. 테스트 키는 모두 테스트가 생성, 실제 비밀키·토큰 미사용.
- 미확인: 실제 Supabase 프로젝트의 서명 키 종류와 실토큰 검증. 이 환경에서 pjjkkwphdkqwqjhlayqe.supabase.co DNS 해석이 차단돼 JWKS 조회 불가. 사용자 확인 항목으로 docs/operations/USER_ACTION_ITEMS.md에 추가. 앱 코드 변경 없음, DB 연결 없음.

## 2026-11-10 — P-09 PR 자동 병합 규칙 (#197)

- 사용자 요청: 작업 완료 후 PR 생성에서 멈추지 않고 병합까지 자동으로 진행. 기준 main bc9c347, 원격 docs/197-auto-merge-rule 동일 SHA 확인 후 편집.
- CLAUDE.md CRITICAL 규칙, AGENTS.md, clothic-task-workflow 스킬에 병합 조건(앱·서버 CI 통과, mergeable, 로컬 작업 요청 아님), merge commit 방식, stacked PR 처리, 미병합 시 보고 규칙을 추가. 강제 push·보호 규칙 우회·브랜치 삭제는 계속 금지.
- 같은 요청으로 P-06~P-08 PR #192(76350f6)·#193(f3991f2)·#194(bc9c347)를 CI 통과 확인 후 순서대로 main에 병합. 쌓인 PR은 base를 main으로 바꾼 뒤 병합. plan.md 실행 기록에 병합 커밋 반영.
- 사용자 추가 요청: 지침·스킬은 Claude(CLAUDE.md)와 Codex(AGENTS.md·.codex/skills/) 양쪽에 함께 반영하는 규칙을 세 문서에 추가.
- main 브랜치 보호 설정은 없음(R-01 미완료). 코드 변경 없음.

## 2026-11-10 — P-08 루트 문서 정리 (#191)

- 기준: chore/190-components-home 899896d, 원격 chore/191-root-docs 동일 SHA 확인 후 편집. 사용자 승인한 구조 개선 3/3.
- USER_ACTION_ITEMS.md → docs/operations/USER_ACTION_ITEMS.md. docs/README.md 목록과 APP_STORE_SUBMISSION_CHECKLIST.md 참조 갱신. 문서 내용은 변경하지 않음(2026-07-27 기준 항목의 유효성 재점검은 별도).
- 루트 .gitignore에 .vscode/ 추가.
- 검증: 저장소 내 Markdown 상대 링크 검사 통과, `git check-ignore .vscode` 확인. 코드 변경 없음.

## 2026-11-10 — P-07 홈 전용 컴포넌트 폴더 정리 (#190)

- 기준: chore/189-legacy-evaluators 0fe54ed, 원격 chore/190-components-home 동일 SHA 확인 후 편집. 사용자 승인한 구조 개선 2/3.
- HomeHeader·HomeMenuSheet·HomeBackgroundSheet·TodayRecordSheet·MoodMemoCard·DateWeatherBar → frontend/components/home/, SaveOutfitSheet → components/save-outfit/. 이동 파일의 상대 import와 app/(tabs)/index.tsx·create.tsx import만 갱신, 컴포넌트 내용은 변경하지 않음.
- AvatarCard는 check-user-flow-contract-v4.mjs와 autoresearch 스킬이 경로를 직접 읽어 제외. CoreDataState·OutfitAvatar·ItemPreviewThumb·DonutChart는 여러 기능이 공유해 루트 유지.
- 검증: `npm run check` 통과(typecheck·lint·format, 핵심 28개, 소유 계약 8/8, 하네스 6개), `expo export --platform web` 성공. 실기기·브라우저 화면 확인은 하지 않음(파일 이동만이라 런타임 동작 변화 없음으로 판단).

## 2026-11-10 — P-06 legacy 평가기·flow 스크립트 분리 (#189)

- 기준: main 6bb8708, 원격 chore/189-legacy-evaluators 동일 SHA 확인 후 편집. 사용자 승인한 구조 개선 1/3.
- HARNESS/evaluator.json·v2~v5 → HARNESS/legacy/ (README 추가), frontend/scripts/check-user-flow-contract.mjs·v2·v3 → frontend/scripts/legacy/. legacy 스크립트의 root 계산과 체인 경로만 새 위치에 맞게 수정, manifest 내용은 변경하지 않음.
- 참조 갱신: docs/operations/TEST_PLAN.md(v6 기준), autoresearch 스킬, HARNESS/loop.md·context.md, .autoresearch/state.json(status awaiting-v6-baseline, legacy 경로), TODO.md 이력 주석.
- 검증: 변경 전 baseline `npm run check` 통과, 변경 후 동일 통과(핵심 28개·소유 계약 8/8·하네스 6개, Prettier 통과). legacy v3 스크립트 단독 실행 FLOW_SCORE 11/12로 동작 확인. 아바타 기존 경고 4개 유지.
- 현역 evaluator-v6-*의 fixtureFiles에 이동 파일이 없어 bundle hash 영향 없음. experiments.jsonl 과거 항목의 경로는 당시 위치로 보존.

## 2026-11-10 — P-05 frontend/backend 디렉터리 분리 (#187)

- 기준: #186 서버 작업 a3bdc575, 원격 chore/187-frontend-backend-layout의 동일 SHA 확인 후 편집.
- Expo 소스·앱 설정·로컬 의존성과 환경 파일을 frontend/로 이동. backend/는 독립 서버, docs/·supabase/·HARNESS/·공통 자동화는 루트에 유지.
- 앱 CI/EAS 실행·npm 캐시·Vercel 빌드 경로, 현재 문서·스킬 참조를 갱신. 앱 내부 에셋 문자열과 Supabase 연결 대상은 유지.
- 과거 evaluator-v4/v5 기록을 보존하고 새 경로용 v6 manifest를 추가. 과거 기록과 새 기록을 같은 실험 쌍으로 비교하지 않는다.
- 검증: frontend npm run check (핵심 28개·하네스 6개), 웹 export, backend Maven verify (HTTP 통합 1개), 버전 1.1.1 일치, 소유 계약 8/8, actionlint·스킬 검증, 로컬 문서 링크 75개와 기존 앱 파일 242개 보존 확인. 아바타 기존 경고 4개 유지.
- GitHub Actions 42781302107 앱·서버 CI 통과(6d7b78d), P-05 완료 체크. PR #188; 선행 서버 PR #186은 main 병합(2b36d0d).
- 운영 앱·서버 배포 및 실기기 검증은 수행하지 않음. 폴더 이동 커밋 6d7b78d의 Vercel 프리뷰 status success 확인. 운영 배포와 같은 의미로 취급하지 않는다.

## 2026-11-10 (feat: F-01 Spring Boot 서버 기동·상태 확인, #185)

- plan.md의 F-01을 먼저 읽고 `feat/185-backend-health` 원격 시작 SHA `3d1408c` 확인 후 편집.
- Java 21·Spring Boot 4.1.2·Maven Wrapper 기반 backend 골격, GET /api/health와 실제 HTTP 통합 테스트, 서버 CI 작업 추가.
- Initializr 생성 버전 4.1.2.RELEASE는 Maven Central 404, 4.1.2는 200으로 확인해 부모 버전만 실제 제공 버전으로 고정.
- 로컬 Maven verify 성공: 실제 HTTP 통합 테스트 1개, 실패·오류 0. 앱 npm run check도 통과.
- 인증·DB·앱 연결·운영 배포는 포함하지 않음. 사용자 요청에 따른 frontend/backend 폴더 분리를 별도 작업으로 진행하며, F-01은 서버 CI까지 확인할 때까지 미완료로 유지.

## 2026-11-10 (chore: plan.md 우선 확인과 기능별 완료 체크, #183)

- 루트 plan.md를 기능별 실행 상태의 기준으로 추가. 기능 ID·선행 조건·검증 가능한 완료 기준과 구현/병합/배포 구분 기록을 구성.
- AGENTS·CLAUDE·작업 스킬의 첫 순서를 plan.md 읽기로 통일하고 구현·검증 완료 후 해당 항목만 체크하도록 반영.
- TODO와 기존 상세 마이그레이션 문서는 실행 체크를 중복 관리하지 않고 plan.md를 참조하도록 정리.
- 작업 브랜치 `chore/183-feature-plan`의 원격 시작 SHA `bae6388` 확인 후 파일 변경. 서버 구현은 별도 F-01 작업에서 진행.

## 2026-11-10 (ci: PR 검증과 버전 지정 iOS 릴리스 분리, #181)

- 작업 브랜치 `chore/181-versioned-release-workflow`를 원격에 먼저 만들고 시작 SHA `59c45fe` 확인 후 편집.
- CI를 모든 PR과 main push 대상으로 변경하고, main CI 완료에 따른 자동 iOS 릴리스를 정식 app-vX.Y.Z Release 게시 또는 태그 수동 실행으로 분리.
- 태그·버전 파일·main 커밋·EAS 빌드 메타데이터 검증과 명시적 빌드 ID 제출을 추가. 제출 job에도 프로젝트 의존성 설치 추가.
- 앱·패키지는 1.1.1인데 잠금 파일 버전 표시가 달라 해당 메타데이터만 동기화. 의존성 목록·앱 표시 버전은 변경하지 않음.
- 전체 검사에서 로컬 보존 백업이 포맷 대상에 포함되는 문제를 확인하고 `.gitignore`·`.prettierignore`에 `.local-backups/` 제외 추가. 백업 내용은 변경하지 않음.
- CICD 문서와 작업 스킬에 버전 준비 시점, 앱/서버 릴리스 분리, 설정과 실제 운영 검증의 경계 반영.
- main 보호 규칙 없음, app-store protection rules 비어 있음을 읽기 전용 확인. 이번에 저장소 보호 설정·실제 태그·Release·빌드·스토어 제출은 변경·실행하지 않음.
- 검증: 로컬 `npm run check` 통과(핵심 테스트 22개·하네스 6개·소스 계약 8개), actionlint 1.7.12·스킬 형식 검사·버전 검사·로컬 링크 56개·잘못된 태그의 CLI 실패 처리 통과. 기존 아바타 품질 경고 4개는 유지.
- 로컬 검사는 Node 25.6.0과 Command Line Tools Python/Git 경로에서 수행. GitHub의 Node 20 실행과 실제 EAS·Apple 처리는 별도 확인 대상으로 구분.

## 2026-11-10 (chore: 최소 작업별 원격 브랜치 선행 규칙, #178)

- `.codex/skills/clothic-task-workflow/SKILL.md`와 자동 발견용 메타데이터 추가. 코드·문서·스킬 변경 모두 파일 수정 전 GitHub 원격 브랜치와 시작 커밋을 확인하도록 규정.
- `AGENTS.md`를 진입점으로 추가하고 CLAUDE의 작업 규칙·자동 임포트와 연결.
- 기존 변경 보존, 독립적인 완료 기준, 원격 생성 실패 시 편집 중단, 읽기 전용 요청 제외, 같은 작업의 후속 수정은 브랜치 재사용을 명시.
- 작업 브랜치 `chore/178-task-branch-workflow`를 GitHub에 먼저 만들고 원격 SHA `69d64d6`을 확인한 뒤 편집.
- 실행 코드·연결 설정 변경 없음. 새 스킬과 경로를 갱신한 기존 스킬 2개의 공식 형식 검사, 자동 발견 메타데이터와 진입점, 로컬 링크 53개, git diff --check 통과.

## 2026-11-10 (docs: 문서 폴더 주제별 정리, #177)

- 기존 문서 21개를 product·architecture·design·avatar·auth·operations·migration으로 분리하고 `docs/README.md`에 탐색 목록·새 문서 배치 규칙 추가.
- 문서 상대 링크, CLAUDE 지침, 기존 스킬 참조, 소스 주석의 현재 문서 경로를 함께 갱신. 날짜가 있는 과거 LOG의 당시 경로는 보존.
- 마이그레이션 계획서의 GitHub 개수는 계획 작성 당시 스냅샷임을 명시.
- 작업 브랜치 `docs/177-organize-documents`를 GitHub에 먼저 생성하고 원격 ref를 확인한 뒤 편집.
- 실행 로직·정책 내용·운영 설정 변경 없음. 문서 21개 이동·내용 보존, 로컬 링크 50개, 소스 3개 파일의 주석 외 변경 없음, 해당 파일 Prettier 검사 통과.

## 2026-11-10 (docs: Spring Boot 마이그레이션 학습·작업 계획)

- `73c9863`의 조회 코드와 RLS 정의를 기준으로 `docs/SPRING_BOOT_MIGRATION_PLAN.md` 작성.
- Supabase 인증·PostgreSQL을 유지하고 사용자별 아이템 조회부터 Spring Boot로 전환하는 단계와 검증 기준 정리.
- Java/Javac 21.0.13 실행 확인. 전역 Maven·Gradle·Docker·psql은 현재 셸 경로에서 찾지 못함.
- GitHub 열린 PR 0개, 열린 이슈 #168·#174·#175 확인. 이번 문서 작성에서는 이슈 상태 변경·새 PR 생성 없음.
- 코드 변경 없음. 프로젝트 생성·의존성 설치·앱 연결 변경·운영 데이터 접근·배포는 수행하지 않음.
- 문서 경로·작업 범위·체크리스트를 검토하며, 애플리케이션 테스트는 문서 변경만으로 생략.

## 2026-08-03 (feat: 기본 카탈로그와 사용자 내 옷장 분리)

### 목표와 결정

- 이슈 #165 / 브랜치 `agent/wardrobe-ownership`
- 정적 아바타 카탈로그는 둘러보기 템플릿, Supabase `items`는 사용자가 보유를 확인한
  실제 내 옷장으로 역할을 분리
- 실제 의류 사진 업로드와 커뮤니티는 PRD 제외 범위를 유지하고 후속 검증 항목으로 기록

### 변경

- `items.catalog_item_id` 추가 마이그레이션과 사용자별 템플릿 중복 방지 인덱스
- 코디 편집기는 사용자 소유 아이템만 표시하고, 빈 상태에서 기본 옷 둘러보기로 연결
- 아이템 선택 화면에 `내 옷장`/`기본 옷 둘러보기`를 분리하고 템플릿 탭 한 번으로
  사용자 item을 저장한 뒤 바로 착용
- 신규 코디는 사용자 item UUID를 저장
- 홈·캘린더·코디 목록/상세는 기존 정적 catalog id도 계속 렌더링
- 통계·챌린지·잠자는 옷장은 소유가 확인된 아이템만 분석하며, 같은 템플릿을 추가한 경우
  과거 정적 id 기록을 분석 alias로 연결
- 사용자 item UUID가 선택한 정적 아바타 레이어를 재사용하도록 `assetId` 렌더링 경로 추가
- item fetch와 추가 액션은 계정 reset generation을 확인하고 중복 추가를 복구

### 측정·검증

- `wardrobe-ownership-v5` evaluator를 기능 변경 전에 별도 커밋으로 고정
- 알려진 실패/통과 합성 입력 evaluator 테스트 2/2 PASS
- AutoResearch `wardrobe-ownership-20260803-v2`: `0/8 → 8/8`, gate 통과로 채택
- 옷장 카탈로그·과거 ID 호환·미소유 분석 제외 core test 4/4 PASS
- `npm run typecheck`, `npm run lint`, source-contract-v4 8/8 PASS
- `npm run check` PASS: 정적 검사, avatar gate, core test 24/24, v4 flow 8/8,
  AutoResearch runner 회귀 6/6
- Expo Web export PASS: 95 assets, 약 33MB, JS 2.2MB
- Supabase migration dry-run 후 remote 적용 및 local/remote `20260803000100` 일치 확인
- `verify:environment`: 온라인 검사에서 `expo` 56.0.17→56.0.18,
  `expo-router` 56.2.16→56.2.17 권장 패치 차이로 실패. 기능 범위 밖 의존성 변경은 미적용
- Browser session이 없어 실제 클릭·320pt·200% 글자·스크린리더 검증은 미실행

## 2026-07-27 (chore: main → TestFlight release pipeline)

- `.github/workflows/eas-build.yml`를 `workflow_run` 기반으로 전환해 `main` CI 성공 커밋만
  iOS production build를 실행하도록 구성
- `eas build --wait` 후 `app-store` GitHub Environment 승인 뒤
  `eas submit --latest --non-interactive`로 TestFlight 업로드
- `EXPO_TOKEN`, EAS iOS signing/App Store Connect API key, `app-store` Required reviewers를
  저장소 외부 설정으로 명시
- App Store 자동 공개가 아니라 TestFlight 업로드 후 Apple 심사가 필요하다는 경계를 문서화

## 2026-07-27 (feat: 반복 기록 유저 플로우 + 측정 하네스 강화)

### 목표와 기준선

- 목표: 첫 코디 저장 → 다음날 재방문 → 캘린더/통계 확인 → 다시 코디 만들기 흐름의 막힘 제거
- 실제 D1/D7 analytics는 개인정보 범위가 정해지지 않아 수집하지 않음
- 고정 `habit-journey` fixture와 evaluator를 합성 리텐션 proxy로 사용
- 최초 기록(후속 감사에서 v1-v3는 비재현 legacy로 강등):
  - v1 `FLOW_SCORE=0/8`, core logic 0/3
  - v2 복구/알림 정직성 `8/10`
  - v3 반복 행동 CTA `10/12`

### 채택한 개선

- 날짜/재방문
  - `useCurrentDateKey`: 로컬 자정 timer + AppState active 동기화
  - 홈·날짜 바·캘린더·통계·챌린지·잠자는 옷장이 같은 live date를 사용
  - 캘린더 월 이동 시 선택일을 해당 월 오늘/1일로 재설정
- 데이터 신뢰
  - 실제 아이템이 있는 row만 월·주 통계와 챌린지·코디 목록·캘린더에 포함
  - 코디가 없을 때 홈 기분/메모가 빈 outfit row를 만들지 않고 코디 작성으로 연결
- 복구/다음 행동
  - 홈의 첫 기록 CTA와 저장된 오늘 코디 상세 CTA
  - 홈·캘린더·통계·챌린지·잠자는 옷장 공통 loading/error/retry 상태
  - 알림 센터 retry 추가
  - 실제 producer가 없는 알림 설정은 준비 중/비활성으로 표시해 자동 발송 오해 제거
  - 잠자는 옷장 추천 아이템을 착용한 상태로 편집기 시작
  - 챌린지 안내에서 코디 작성으로 직접 이동
- 하네스/skill
  - versioned evaluator manifest·30일 fixture·core test·flow contract 추가
  - schema-v4 AutoResearch runner가 manifest의 명령·metric·환경·gate만 사용하고,
    pair 사전 검증·finite metric·process-group timeout·runtime/worktree/surface hash를 기록
  - `HARNESS`를 Baseline → Candidate → Compare → Adopt/Reject → Stop 계약으로 강화
  - `npm run check`와 CI가 정적·avatar·core logic·habit-flow proxy를 모두 실행
  - `.autoresearch/experiments.jsonl` append-only 기록과 resume state 추가
- 아바타 파이프라인 안전성
  - `avatar:add` unknown/duplicate/positional/boolean 값 오용 거부
  - 신규 ID의 같은 카테고리 `--preview-from` 복사와 checker 검증
  - alpha coverage·corner/border·원거리 소형 component 검사 및 SHA 고정 legacy warning
  - malformed/alpha254/single-pixel/detached-component 회귀 테스트

### 실험 결과

- v1-v3의 3개 adopted 기록은 CLI-controlled evaluator와 mutable alias 때문에 비재현 legacy
- 현재 상태: `habit-journey-v4` baseline 기록 전(`.autoresearch/state.json`)
- core/avatar logic: 18/18 PASS, source-contract-v4: 8/8 PASS
- runner 회귀: pair preflight·gate failure·환경 고정·metric·output 경로·timeout 6/6 PASS

### 남은 결정/한계

- 하루 한 코디 vs 복수 코디 및 기존 diary-only row 저장 모델은 제품/스키마 결정 필요
- 실제 D1/D7 측정은 analytics 이벤트·동의·보관기간·개인정보 정책 승인 전 미수집
- 자동 인앱 알림 producer와 푸시/로컬 알림은 없음. 푸시는 MVP 제외
- Browser session이 없어 실제 클릭·320pt·200% 글자·스크린리더 검증은 미실행
- GitHub 인증 문제로 issue/commit/push/PR은 진행하지 않음

## 2026-07-26 (fix: 핵심 흐름 안정화 + 아바타/품질 skill 자동화)

### 처리 항목

- 작업 브랜치: `fix/core-flow-avatar-pipeline`
- 전체 UX·코드·아바타 감사를 병렬 수행하고 MVP 성공 흐름과 계정 격리 문제를 우선 수정
- GitHub 이슈 생성은 GitHub App 404 및 로컬 `gh` 토큰 만료로 실패해 로컬 브랜치에서만 진행

### 변경

- 계정 격리
  - outfit/item/notification/notification-prefs store에 reset 추가
  - 로그아웃·계정 삭제·사용자 변경 시 사용자별 메모리 상태 초기화
  - reset 전 시작된 비동기 응답이 새 계정 store를 다시 채우지 않도록 generation guard 추가
  - 계정 전환 중 코디 저장은 DB insert 전에 중단
  - 로그아웃 실패 시 기존 세션을 유지하고, 성공이 확정된 뒤에만 인증/store를 초기화
  - 동일 필드 쓰기는 key별 queue로 DB 순서를 보장하고 version·confirmed 값으로 최신 rollback만 반영
  - 전체 조회는 request sequence로 latest-wins 처리하고 pending favorite/read/prefs를 merge
- 코디 흐름
  - 전체 아이템 보기의 선택 결과를 기존 편집 초안에 1회 반영
  - 카테고리·하위 분류·아이템 버튼의 접근성 role/label/selected 상태 보강
  - 상세 딥링크/웹 새로고침 시 ID 단건 재조회, loading/error/retry/not-found 상태 추가
  - 삭제 중 재조회 tombstone과 history 없는 직접 링크의 목록 fallback 추가
  - 상세를 스크롤 가능하게 하고 저장된 색상 override swatch 반영
- 아바타 파이프라인
  - 실제 규격을 1024×1536(2:3) RGBA full canvas로 확정하고 상충 문서/캘린더 비율 동기화
  - `avatar:add`를 현재 7개 카테고리, seasons, dry-run, 명시적 replace, 사전 검증, 실패 rollback 방식으로 재작성
  - `sips` 의존 제거. checker를 catalog ↔ map ↔ disk 1:1, 중복/고아 PNG,
    category/path, CRC/IDAT/IEND, 실제 RGBA decode·투명/가시 픽셀 검사로 강화
  - CRLF 입력, 새 colorKey replace의 이전 파일 정리, 메타데이터 제어문자 방어
  - `$clothic-avatar-pipeline`: ImageGen 후보 생성 → chroma 제거 → 사람 승인 → 안전 등록 workflow
  - `$clothic-quality-gate`: PRD·계정 격리·UX/접근성·에셋 비용·빌드 release audit workflow
- 문서
  - ASSET_PLAN, avatar README/pipeline/scale roadmap, DATA_MODEL, DESIGN_SYSTEM, TEST_PLAN, TODO, USER_ACTION_ITEMS 갱신
- 빌드 상태
  - Expo SDK 56 권장 패치 버전에 맞춰 Expo 계열 6개 패키지와 react-native-screens 갱신
  - 비강제 `npm audit fix`로 프로덕션 high 취약점 제거

### 리뷰에서 확인한 후속 위험

- 계정 삭제 Edge Function은 auth 삭제 전에 데이터를 순차 삭제해 중간 실패 시 부분 유실 가능
- fresh migration은 profiles 생성 전에 alter를 실행하는 순서 문제
- 하루 한 코디/복수 코디와 mood·memo-only row 집계 정책 미확정
- Web export asset 비용이 크며 full-canvas layer용 별도 썸네일 필요
- textMuted/accent 버튼 색 대비와 주요 화면 loading/error 처리는 후속 개선 필요
- 프로덕션 audit에는 Expo CLI/build 체인의 moderate 10건이 남음. npm의 자동 해소안은
  Expo 46 강제 다운그레이드라 적용하지 않음
- 개발 의존성에는 ESLint 전이 `brace-expansion` high가 남음. ESLint 10 강제 업그레이드가
  필요하므로 Expo 호환성 확인 후 별도 처리

### 검증

- `npm run typecheck` → PASS
- `npm run lint` → PASS
- `npm run format:check` → PASS
- `npm run avatar:check` → PASS (36 assets, 1024×1536, catalog/map/files synchronized)
- `npm run expo:check` → PASS (Dependencies are up to date)
- `npm run doctor` → PASS (21/21)
- `avatar:add` dry-run / temp fixture 신규 등록 / replace / checker 실패 rollback → PASS
- 손상 CRC/IHDR-only PNG 거부 / CRLF 등록 / 새 colorKey replace 이전 파일 정리 → PASS
- 두 신규 skill `quick_validate.py` + 독립 forward test → PASS
- Expo Web export → PASS (95 assets, 약 33MB, JS 2.2MB)
- 인앱 Browser 세션이 없어 실제 클릭 기반 시각 회귀 검증은 미실행

## 2026-06-23 (feat: 잠자는 옷장에 현재 계절 코디 아이템 전체 표시)

### 처리 항목
- 이슈 #159 관련 / 작업 브랜치: feat/sleeping-season-classification (PR #158에 통합)
- 별도 '내 옷장' 탭 대신, 옷장(잠자는 옷장)에서 코디한 아이템을 상대적(미착용 긴) 순서로 확인하도록 조정
- (앞서 만든 내 옷장 토글/그리드 작업은 사용자 요청으로 폐기 — 미커밋 상태에서 되돌림)

### 변경
- constants/sleepingWardrobe.ts — SleepingTier에 'active'(14일 미만, 배지 없음) 추가
- lib/sleepingWardrobe.ts — 14일 미만 제외 로직 제거. 현재 계절 코디 아이템 전체를 반환, 일수로 active/attention/sleeping 분류
- components/sleeping-wardrobe/SleepingItemList.tsx — active는 배지 미표시, 빈 상태 문구 보정
- docs/DATA_MODEL.md — 규칙 갱신(현재 계절 전체 노출 + 14일 미만 배지 없음). 'N벌' 카운트는 30일+ 유지
- 현재 계절 아님(계절 보관 중)·착용 기록 없음은 계속 제외. 정렬 기본값 미착용 긴 순 유지

### 검증
- npx tsc --noEmit → exit 0 / 변경 파일 eslint → exit 0

## 2026-06-23 (feat: 잠자는 옷장 계절 메타데이터 기반 분류)

### 처리 항목
- 이슈 #157 / 작업 브랜치: feat/sleeping-empty-state-cta (PR #155에 통합)
- 아이템에 내부 계절 메타데이터 추가, 잠자는 옷장을 '현재 계절 + 미착용 일수'로 분류. #156(하위 30%)을 대체

### 변경
- constants/items.ts — Season 타입('spring'|'summer'|'fall'|'winter'|'all') + CatalogItem.seasons 필드 추가
- constants/itemCatalog.ts — 36개 아이템에 seasons 배정(옷 종류 기준 제안값)
- stores/itemStore.ts — 사용자 등록 아이템 기본값 seasons: ['all']
- lib/season.ts(신규) — getCurrentSeason(월 기준 3-5/6-8/9-11/12-2), isInSeason
- constants/sleepingWardrobe.ts — SLEEPING_RATIO 제거 → SLEEPING_ATTENTION_DAYS(14)/SLEEPING_DAYS(30), SleepingTier('attention'|'sleeping'), SleepingItem.tier 추가
- lib/sleepingWardrobe.ts — 현재 계절 아이템만 대상, 14~29일 관심 필요 / 30일+ 잠자는 옷. 14일 미만·비계절·기록 없음은 제외(계절 보관 중 숨김)
- hooks/useSleepingWardrobe.ts — sleepingCount(30일+) 추가
- 컴포넌트: SleepingItemList(구간 배지), SleepingSummaryBanner('N벌'+30일+ 카운트), SleepingHelpSheet(계절 안내 문구만), more.tsx(배너에 sleepingCount 전달)
- docs/PRD.md, docs/DATA_MODEL.md, docs/OVERVIEW.md 개정
- 주간/월간 통계·챌린지는 계절 무관 → 미변경. 계절 선택/필터 UI 없음(내부 로직 전용)

### 검증
- npx tsc --noEmit → exit 0 / npx expo lint → exit 0

## 2026-06-23 (feat: 잠자는 옷장 기준 절대 30일 → 상대 하위 30%)

### 처리 항목
- 이슈 #156 / 작업 브랜치: feat/sleeping-empty-state-cta (base: main, PR #155에 통합)
- 절대 30일 기준은 기록이 2~4주뿐인 사용자에게 빈 화면을 만듦. 착용 기록이 있으면 항상 '가장 오래 안 입은 옷'이 보이도록 상대 기준으로 전환

### 변경
- lib/sleepingWardrobe.ts — 30일 경과 필터 제거. 착용 기록 있는 아이템을 마지막 착용일 오래된 순 정렬 후 하위 30%(ceil(n×0.3), 최소 1개) 반환. today 인자 제거
- constants/sleepingWardrobe.ts — SLEEPING_THRESHOLD_DAYS(30) → SLEEPING_RATIO(0.3)
- 문구: SleepingSummaryBanner / SleepingHelpSheet / SleepingItemList 빈 상태를 상대 기준으로 수정
- docs/PRD.md, docs/DATA_MODEL.md, docs/OVERVIEW.md — '잠자는 옷장' 정의를 하위 30%로 개정
- 챌린지 '잠자는 옷 깨우기'는 lib/challenges.ts의 독립 30일 로직이라 미변경(완료 조건은 고정 기준이 적절)

### 검증
- npx tsc --noEmit → exit 0 / npx expo lint → exit 0

## 2026-06-23 (feat: 잠자는 옷장 신규 사용자 빈 화면 개선)

### 처리 항목
- 이슈 #154 / 작업 브랜치: feat/sleeping-empty-state-cta (base: main)
- 잠자는 옷장은 코디 기록 역산 기반이라 신규 사용자는 가입 직후 빈 화면. 막다른 빈 상태가 이탈 원인이 될 수 있어 안내 + 행동 유도로 개선

### 변경
- components/sleeping-wardrobe/SleepingItemList.tsx — 필터 아님 빈 상태에:
  - 설명 문구를 "코디를 기록하면 … 30일 지난 옷을 모아준다"로 변경(언제·왜 채워지는지 안내)
  - "오늘 코디 기록하기" CTA 버튼 추가 → router.push('/create')
- 계산 로직/데이터 모델은 변경 없음. 빈 상태 UI만 개선
- 검토 중 시안 B("아직 안 입은 옷")는 옷장이 고정 카탈로그(buildCatalogItems)라 전체 목록이 노출되어 폐기

### 검증
- npx tsc --noEmit → exit 0 / npx expo lint → exit 0

## 2026-06-23 (feat: 아이템 표시 이름 색상 제거 + 선택 그리드 색 스와치)

### 처리 항목
- 이슈 #149 / 작업 브랜치: feat/strip-color-from-item-names (base: develop)
- 아이템 표시 이름에 섞여 있던 색상 단어가 썸네일과 중복되어 정보 정리

### 변경
- constants/itemCatalog.ts — name에서 색상 단어만 제거(18개). 형태/패턴/소재 단어는 유지(스트라이프·데님 등). color 필드는 보존
  - 예: 블랙 블라우스→블라우스, 크림 가디건→가디건, 그레이 플리츠 스커트→플리츠 스커트, 청색 치마→치마
- components/item-select/ItemGrid.tsx — 이름 옆에 color 기반 색 점(스와치) 추가. 색은 데이터에 유지하되 이름에서 분리해 표시
- 적용 범위: 이름은 전 화면(데이터), 색 점은 선택 그리드에만

### 리뷰에서 확인
- name은 표시 전용(아이템 참조/저장은 id) → DB·통계 매칭 영향 없음
- 이름 제거 후에도 카테고리 내 이름 충돌 없음

### 검증
- npx tsc --noEmit → 에러 없음 / npx expo lint → exit 0 / prettier → 정합

## 2026-06-21 (docs: 이미지 최적화 가이드 작성 — 에셋 미변경)

### 처리 항목
- 작업 브랜치: docs/image-optimization-guide (base: develop)
- 큰 온보딩/옷장 일러스트(합 ~3.7MB) 최적화 권고를 별도 문서로 작성. 사용자 요청에 따라 이미지 에셋 자체는 건드리지 않음

### 변경
- docs/IMAGE_OPTIMIZATION.md 신규 — 대상/용량, 자동 미적용 사유(cwebp·pngquant 미설치, sips 한계), 권장 방법(디자이너 WebP 재출력 / pngquant / cwebp), 검증 체크리스트

### 검증
- 문서만 추가, 코드 변경 없음 → tsc/lint 생략

## 2026-06-21 (chore: CI 액션 버전 bump — Node 20 deprecation 해소)

### 처리 항목
- 이슈 #144 / 작업 브랜치: chore/ci-bump-actions (base: develop)
- develop CI 경고(actions/checkout@v4·setup-node@v4가 Node 20 타깃, deprecation) 해소

### 변경
- .github/workflows/ci.yml — actions/checkout v4→v5, actions/setup-node v4→v5. 프로젝트 빌드 node-version(20)은 유지

### 검증
- 설정만 변경(앱 코드 없음) → PR의 CI 실행으로 검증

## 2026-06-21 (chore: 미사용 온보딩 이미지 3개 제거 ~1.1MB)

### 처리 항목
- 이슈 #136 / 작업 브랜치: chore/remove-unused-onboarding-assets (base: develop)
- 온보딩 메모/리포트는 코드 컴포넌트로, 옷장은 wardrobe.png로 렌더되어 아래 3개 PNG가 어디서도 참조되지 않음 → 제거. 사용자 승인(2026-06-21)

### 변경 (삭제)
- assets/onboarding/onboarding_03_memo.png (128K)
- assets/onboarding/onboarding_04_closet.png (872K)
- assets/onboarding/onboarding_05_report.png (112K)

### 리뷰에서 확인한 사항
- `git grep`으로 develop·feat/onboarding-flow-redesign 양쪽에서 코드 참조 0건 확인(정적 require만 사용하는 코드베이스라 동적 참조 없음)
- git 이력으로 복구 가능

### 검증
- npx tsc --noEmit → PASS / npx expo lint → PASS (코드 참조 없어 영향 없음)

## 2026-06-21 (fix: 코디 에디터 아이콘 전용 버튼 접근성 라벨 추가)

### 처리 항목
- 이슈 #130 / 작업 브랜치: fix/icon-button-a11y (base: develop)
- 아이콘 전용 인터랙티브 버튼이 접근성 이름이 없어 스크린리더가 용도를 못 읽던 문제 보완. 앱 전역 아이콘 버튼 감사로 발견

### 변경
- components/outfit-editor/EditorActionPanel.tsx — 실행취소·랜덤 버튼에 `accessibilityRole="button"` + `accessibilityLabel` 추가 (라벨 텍스트가 버튼 바깥 형제라 버튼 자체엔 이름이 없었음)
- components/outfit-editor/ItemPickerPanel.tsx — 전체보기(grid) 버튼에 동일 보완 (텍스트 전혀 없던 버튼)

### 리뷰에서 확인한 사항
- contact/profile/SleepingBottomBanner/ChallengeListItem/BadgeShelf/SleepingToolbar는 텍스트가 버튼 자식이라 접근성 이름이 잡힘 → 비대상
- HomeHeader 등 기존 컨벤션 및 PR #127(온보딩 '다음' 버튼)과 동일 패턴
## 2026-06-21 (fix: 온보딩 capture 슬라이드 번호 badge '01' 복원)

### 처리 항목
- 이슈 #124 / 작업 브랜치: fix/onboarding-capture-badge-124 (base: feat/onboarding-flow-redesign)
- 온보딩 리디자인에서 첫 feature 슬라이드 'capture'의 badge가 누락되어 화면 번호가 02·03·04로만 보이던 회귀 수정

### 원인
- constants/onboarding.ts에서 슬라이드 id를 s1→capture로 바꾸는 과정에서 기존 `badge: '01'`이 함께 삭제됨 (`git diff main`에서 `- badge: '01'` 확인). memo(02)/closet(03)/report(04)는 유지되어 첫 번호만 빠진 형태

### 변경
- constants/onboarding.ts — capture 슬라이드에 `badge: '01'` 복원. OnboardingSlideView는 `slide.badge` 존재 시에만 badge를 렌더하므로 데이터만 보정하면 해소
## 2026-06-21 (fix: 온보딩 '다음' 화살표 버튼 접근성 라벨 추가)

### 처리 항목
- 이슈 #126 / 작업 브랜치: fix/onboarding-next-a11y-126 (base: feat/onboarding-flow-redesign)
- OnboardingControls의 다음(arrow-right) 버튼이 아이콘 전용 TouchableOpacity인데 접근성 라벨이 없어 스크린리더 사용자가 용도를 알 수 없던 문제 보완

### 변경
- components/onboarding/OnboardingControls.tsx — 다음 버튼에 `accessibilityRole="button"`, `accessibilityLabel="다음"` 추가. HomeHeader 등 기존 아이콘 버튼 컨벤션과 동일. 일러스트 내부 chevron은 비인터랙티브 장식이라 제외
## 2026-06-21 (feat: 온보딩 건너뛰기(Skip) 버튼 추가)

### 처리 항목
- 이슈 #128 / 작업 브랜치: feat/onboarding-skip-button-128 (base: feat/onboarding-flow-redesign)
- RN 온보딩 베스트프랙티스(경험자용 skip) 반영. 사용자 승인(2026-06-21) 후 진행. reduced-motion·버튼 라벨 정리는 범위 제외

### 변경
- app/onboarding.tsx — 우상단에 '건너뛰기' 버튼 추가. 마지막 슬라이드 제외(`!isLast`) 시 노출, 동작은 기존 goStart 재사용(completeOnboarding 후 /login replace). absolute 배치(zIndex 10)로 슬라이드 레이아웃 영향 없음. accessibilityRole/Label 포함(코드베이스 버튼 컨벤션)

### 검증
- npx tsc --noEmit → PASS
- npx expo lint → PASS (exit 0)
## 2026-06-21 (chore: 미사용 로그인 캐릭터 이미지 제거 2MB)

### 처리 항목
- 이슈 #138 / 작업 브랜치: chore/remove-unused-login-asset (base: develop)
- login.tsx가 login-character-cropped.png(220K)를 쓰는데 오타 철자 구버전 login-charater.png(2MB)가 미사용으로 남아 제거

### 변경 (삭제)
- assets/auth/login-charater.png (~2MB)

### 리뷰에서 확인한 사항
- `git grep`으로 develop·feat/onboarding-flow-redesign 양쪽 참조 0건
- splash-icon.png(32K)도 데드 후보지만 splash 빌드 민감 영역이라 이번 범위 제외(후속 확인 권장)

### 검증
- npx tsc --noEmit → PASS / npx expo lint → PASS
## 2026-06-21 (chore: 미사용 splash-icon.png 제거)

### 처리 항목
- 이슈 #142 / 작업 브랜치: chore/remove-unused-splash-icon (base: develop)
- create-expo-app 잔재로 보이는 미참조 splash-icon.png 제거. 사용자 승인(2026-06-21)

### 변경 (삭제)
- assets/splash-icon.png (30K)

### 리뷰에서 확인한 사항
- app.json에 splash 키/플러그인 없음
- `npx expo config --type introspect`에 splash-icon.png 참조 없음(기본 SplashScreen storyboard/theme 이름만 존재), 제거 후에도 introspect exit 0
- 전체 `grep` 참조 0건

### 검증
- npx tsc --noEmit → PASS / npx expo lint → PASS / expo config introspect → exit 0
## 2026-06-21 (fix: 알림 아이콘 DB값 방어 — 누락/빈 값 폴백)

### 처리 항목
- 이슈 #134 / 작업 브랜치: fix/notification-icon-fallback (base: develop)
- notificationStore.mapRow가 row.icon을 무검증 `as` 캐스팅 → DB icon이 null/빈 문자열이면 NotificationItem의 `<Feather name={icon}>`가 깨진 아이콘 렌더. 사용자 승인(2026-06-21)

### 변경
- constants/notifications.ts — `NOTIFICATION_TYPE_ICONS`(reminder→edit-3, wardrobe→archive, system→bell, mock과 동일) 추가
- stores/notificationStore.ts — `resolveIcon(icon, type)` 추가: icon이 비어있으면 타입별 기본 아이콘 폴백, 유효 값은 그대로 사용(정상 아이콘을 임의 allowlist로 떨구지 않음). mapRow가 이를 사용

### 검증
- npx tsc --noEmit → PASS / npx expo lint → PASS
## 2026-06-21 (fix: 홈 헤더 안읽은 알림 배지를 실데이터 기준으로 — 목데이터 제거)

### 처리 항목
- 이슈 #140 / 작업 브랜치: fix/home-unread-badge-real-data (base: develop)
- HomeHeader가 안읽은 알림 표시(unreadDot+접근성 라벨)를 하드코딩 MOCK_NOTIFICATIONS로 계산 → 실제 알림 상태와 무관하게 빨간 점이 항상 표시되던 회귀(실데이터 전환 후 잔재) 수정

### 변경
- components/HomeHeader.tsx — MOCK_NOTIFICATIONS 대신 useNotificationStore의 실제 notifications로 hasUnread 계산, 마운트 시 fetchNotifications(알림 화면과 동일 패턴)
- constants/notifications.ts — 더 이상 쓰이지 않는 MOCK_NOTIFICATIONS 배열 제거. AppNotification 타입은 NotificationItem이 사용하므로 유지. 헤더 주석 갱신

### 검증
- npx tsc --noEmit → PASS / npx expo lint → PASS
- MOCK_NOTIFICATIONS 잔여 참조 0건(grep)
## 2026-06-21 (feat: 온보딩 reduced-motion 존중 + 첫 슬라이드 버튼 라벨 정리)

### 처리 항목
- 이슈 #132 / 작업 브랜치: feat/onboarding-a11y-motion-label (base: feat/onboarding-flow-redesign)
- 사용자 승인(2026-06-21) 후 보류했던 온보딩 개선 2건 적용

### 변경
- hooks/useOnboardingPager.ts — AccessibilityInfo로 '동작 줄이기' 설정을 감지(초기값 + reduceMotionChanged 구독, ref 보관)해 goNext의 scrollToOffset `animated`를 `!reduceMotion`으로. 구독은 cleanup에서 해제
- components/onboarding/OnboardingControls.tsx — 첫 슬라이드(단일 아님) 버튼 라벨 '시작하기' → '다음'. 실제 동작(다음 이동)과 일치시키고 마지막 '시작하기'(앱 진입)와 의미 중복 해소. 단일 슬라이드 경우의 '시작하기'는 유지

### 검증
- npx tsc --noEmit → PASS / npx expo lint → PASS
- 실앱(Playwright, web): 첫 슬라이드 버튼 "다음" 표시(count 1), "시작하기" 미표시(count 0), 페이지/콘솔 에러 0

## 2026-06-20 (chore: Vercel 웹 데모 배포 설정 추가)

### 처리 항목 (이슈 #114)
- Expo 웹 정적 빌드를 Vercel에 데모로 올릴 수 있도록 설정 파일만 추가 (코드 로직 변경 없음)
- 코드의 web 분기(SecureStore→web 대체)는 이미 구현돼 있어 추가 수정 불필요

### 변경
- `vercel.json` 신규 — buildCommand(`expo export -p web`), outputDirectory(`dist`), Expo Router용 SPA rewrite(`/(.*)`→`/index.html`)
- `package.json` — `vercel-build` 스크립트 추가

### 검증
- `npx expo export -p web` 성공 → `dist/` 생성 확인
- `npx tsc --noEmit` 통과 / `npx expo lint` exit 0

### 알려진 한계 (데모 한정)
- Apple 로그인 버튼은 네이티브 전용 → 웹에서 동작 안 함 (이메일 로그인은 가능)
- 웹 auth 저장소가 in-memory → 새로고침 시 로그아웃 (유지하려면 web localStorage 어댑터 분기 별도 필요)
- Vercel 환경변수 `EXPO_PUBLIC_SUPABASE_URL`/`EXPO_PUBLIC_SUPABASE_ANON_KEY`는 대시보드에서 사용자가 등록해야 함

## 2026-06-19 (refactor: 아바타 에셋 폴더를 카테고리와 1:1 정렬)

### 처리 항목
- 신규 아이템 파일 prefix·폴더가 논리 카테고리와 어긋난 문제 정리 (원피스·가디건이 `top/`에 들어가 있었음)
- `assets/avatar/dress/`, `assets/avatar/outer/` 폴더 신설 → 폴더 = `Category` 1:1
- 빈 `assets/avatar/bag/` 제거 (`bag`은 카테고리가 아니라 accessory의 subCategory라 죽은 폴더였음)

### 변경
- 파일 이동: `top/top_004_cream_onepiece.png` → `dress/dress_001_cream_onepiece.png`, `top/top_007_cream_cardigan.png` → `outer/outer_001_cream_cardigan.png`
- `constants/itemCatalog.ts`: top 섹션에 섞여 있던 두 항목을 `outer`/`dress` 섹션으로 분리, id·imagePath 갱신 (`top_004`→`dress_001`, `top_007`→`outer_001`)
- `lib/avatarAssets.ts`: 동일 id·require 경로 갱신. preview·layerOrder 값은 그대로 유지해 렌더 결과 보존
- `docs/ITEM_ASSET_FLOW.md`: 폴더 규칙 예시에 outer/dress 추가, "폴더명=Category 1:1" 명시
- 신규 미커밋 아이템이라 DB `outfit` 참조 마이그레이션 불필요. id 참조는 위 두 파일에만 존재함을 grep으로 확인

### 검증
- `npx tsc --noEmit` 통과
- `npx expo lint` 통과 (에러·경고 없음)
- 잔여 참조(`top_004`/`top_007`) grep 0건

## 2026-06-16 (fix: TestFlight 90683 NSMotionUsageDescription 누락 해결)

### 처리 항목
- TestFlight 업로드 시 경고 90683(Missing purpose string / NSMotionUsageDescription) 발생
- 원인: expo-location이 Core Motion 프레임워크에 링크되어 바이너리가 Motion API를 참조하나, `motionUsagePermission: false`로 Info.plist에서 목적 문자열을 제거하고 있었음. Apple은 API 참조가 있으면 사용 여부와 무관하게 목적 문자열을 요구함

### 변경 (app.json)
- expo-location 플러그인 `motionUsagePermission`을 `false` → 사용자용 목적 문자열로 변경 → 다음 EAS 빌드 시 Info.plist에 NSMotionUsageDescription 생성됨

### 검증
- 코드 변경 없음 (app.json 설정만 수정) → tsc/lint 생략. 다음 EAS 빌드에서 효과 검증

## 2026-06-15 (docs: 개인정보 처리방침 코드 대조 정정·보강)

### 처리 항목
- 기존 docs/PRIVACY_POLICY.md 초안을 실제 코드/수집 흐름과 대조해 부정확·누락 보완 (신규 작성 아님 — 기존 문서 개정)
- 확인: 분석/크래시/광고 SDK 없음, 결제 SDK 없음(package.json), Apple·Kakao 로그인 사용, 위치는 When-In-Use 일시 사용·미저장, Supabase 국외 저장

### 변경 (docs/PRIVACY_POLICY.md)
- 시행일 2026-06-15, 문의처 hyeonjij450@gmail.com(앱 contact.tsx에 이미 공개된 주소) 기입
- 수집 항목: Apple 로그인 추가, 프로필·알림설정·날씨·색상·즐겨찾기·인앱알림 명시
- 삭제: "기기/로그(오류 로그) 자동 수집" — 실제 미수집이라 과장 기재 제거, "분석·광고·크래시 도구 미사용" 명시
- 제3자: Apple을 결제가 아닌 로그인으로 정정, "결제 기능 없음" 명시(CLAUDE.md 결제 금지와 일치)
- 신규: 개인정보 국외 이전(Supabase) 조항 추가
- English Summary 동일 내용으로 갱신
- 2026-06-16: 운영자=진현지, 저장 리전=대한민국(서울) 기입. 리전이 국내이므로 "국외 이전" 조항을 "데이터 저장 위치 및 처리 위탁"으로 정정(국내 저장, 인프라는 해외 법인 Supabase, Inc. 운영). 모든 placeholder 해소

### 검증
- 코드 변경 없음 (문서만 수정) → tsc/lint 생략

## 2026-06-16 (feat: 앱 내 개인정보 처리방침 화면을 정식 내용과 동기화)

### 처리 항목
- app/privacy.tsx가 3문단 stub("정식 문서는 공개 전 업데이트")이라 Apple 심사에 약한 신호 → docs/PRIVACY_POLICY.md 확정 내용으로 교체
- 수집항목·이용목적·보관기간·처리위탁(Supabase 대한민국 리전)·이용자 권리·안전성·문의처(운영자 진현지, hyeonjij450@gmail.com) 7개 섹션을 SECTIONS 배열로 구조화해 렌더

### 변경
- app/privacy.tsx — SECTIONS 데이터 + map 렌더, sectionTitle/effectiveDate 스타일 추가. 기존 SafeAreaView/SettingsHeader/ScrollView 구조 유지

### 검증
- npx tsc --noEmit PASS / npx expo lint PASS

## 2026-06-15 (chore: iOS 미사용 권한 제거 — 앱스토어 심사 대비)

### 처리 항목
- 앱스토어 심사 점검 중, app.json의 expo-location 플러그인이 `locationAlwaysAndWhenInUsePermission`만 한글로 지정 → @expo/config-plugins의 createPermissionsPlugin(applyPermissions)이 관리 키 전부를 주입하는 구조라, 빌드 Info.plist에 상시(Always) 위치 2종 + WhenInUse(영어 기본) + NSMotionUsageDescription(영어 기본)까지 들어감을 확인
- 추가로 expo-secure-store 플러그인이 NSFaceIDUsageDescription(영어 기본)을 주입. 단 코드(lib/supabase.ts·lib/keyValueStore.ts)는 SecureStore를 requireAuthentication 없이 사용 → 생체인증 미사용
- 실제 사용 권한은 "사용 중 위치(When In Use)"뿐. 미사용 권한이 선언되면 Apple 5.1.1(목적 문구·미사용 권한)·2.5.4(백그라운드 위치 정당화) 리젝 위험

### 변경
- app.json
  - expo-location: `locationWhenInUsePermission`(한글)로 변경, `locationAlwaysAndWhenInUsePermission`/`locationAlwaysPermission`/`motionUsagePermission`을 `false`로 명시 삭제
  - expo-secure-store: 객체 형태로 바꿔 `faceIDPermission: false`로 NSFaceIDUsageDescription 삭제

### 검증
- `npx expo config --type introspect` → iOS Info.plist 위치 권한이 `NSLocationWhenInUseUsageDescription`(한글) 1종만 남음. NSLocationAlways*/NSMotion/NSFaceID 제거 확인
- `npx tsc --noEmit` PASS / `npx expo lint` PASS (코드 변경 없음, 설정만 수정)

## 2026-06-15 (docs: 챌린지/잠자는 옷장 'mock' 표기 정정 — 실데이터 기반)

### 처리 항목
- 앱스토어 심사 점검 중, TODO.md·USER_ACTION_ITEMS.md가 챌린지 화면을 "mock"으로 표기했으나 실제 코드는 실데이터 기반임을 확인 (문서-코드 불일치)
- lib/challenges.ts의 buildChallengeData가 outfits/items에서 streak·조합·비오는날·배지 등을 모두 계산 → mock 아님. 배너/안내에 placeholder 문구 없음
- 사용자 결정: 동작하는 기능이므로 숨기지 않고 그대로 MVP 포함, 문서만 정정

### 변경
- TODO.md — 챌린지 화면 항목의 "(mock 데이터)" 표기 제거 및 실데이터 기반 명시
- USER_ACTION_ITEMS.md — "결정이 필요한 항목"의 챌린지/잠자는 옷장 mock 관련 항목을 해소 처리

### 검증
- 코드 변경 없음 (문서만 수정) → tsc/lint 생략

## 2026-06-14 (fix: 비밀번호 재설정 링크가 재설정 화면 대신 홈으로 이동)

### 처리 항목
- 이슈 #99 / 작업 브랜치: fix/password-reset-recovery-redirect-99
- 문제: 재설정 이메일은 정상 발송되나 링크 클릭 시 `/reset-password`가 아니라 홈으로 이동
- 원인: 앱이 PKCE 흐름(`flowType: 'pkce'`)을 쓰는데, Supabase verify 엔드포인트가 콜백으로 리다이렉트할 때 `type=recovery`를 떨굼 → 콜백이 재설정 흐름을 구분 못 하고 일반 로그인으로 취급 → 홈(`/(tabs)`)으로 보냄. (Site URL / Redirect URLs 설정은 정상이었음)
- 해결: `redirect_to`에 `intent=recovery` 표식을 직접 심어 콜백이 재설정 흐름을 인식하도록 함

### 신규/변경
- stores/authStore.ts
  - `sendPasswordReset` — `redirect_to`를 `Linking.createURL('auth/callback', { queryParams: { intent: 'recovery' } })`로 변경. Supabase가 `&code=...`를 덧붙여도 표식 유지
  - `handleAuthCallback` — `type=recovery`(implicit) 또는 `intent=recovery`(PKCE, 우리 표식)면 recovery로 인식

### 리뷰에서 발견·반영
- PKCE에선 `exchangeCodeForSession`이 `SIGNED_IN`만 발생시키고 `PASSWORD_RECOVERY` 이벤트는 안 떠서 이벤트 기반 감지는 부적합 → redirect_to 표식 방식 채택 (웹 새로고침·기기 무관하게 동작)
- Kakao/이메일 가입 콜백은 `intent`를 안 붙이므로 영향 없음 (recovery=false → 홈)
- 진단 중 간헐적 `/login` 이동은 일회용 링크 재사용(`otp_expired`) 때문이었고 코드 버그 아님

### 검증
- npx tsc --noEmit → PASS / npx expo lint → PASS
- 웹 실제 동작: 새 메일 → 링크 1회 클릭 → 재설정 화면 정상 진입 확인

## 2026-06-12 (feat: 코디 저장 시 아이템 색상 선택 — 통계 색상 정확도)

### 처리 항목
- 이슈 #87 / 작업 브랜치: feature/outfit-item-color-87
- 문제: 통계 '가장 많이 입은 색상'이 아이템 고정 색(`item.color`)만 집계 → 같은 아이템은 항상 같은 색으로만 카운트되어 실제 착용 색을 반영 못 함(색이 아이템에 1:1로 묶인 구조적 한계)
- 해결: 코디 저장 시 공통 8색 팔레트로 아이템별 색을 고를 수 있게 하고(기본값=원래 색, 강제 선택 없음), 선택 색을 `Outfit.itemColors`로 저장해 통계가 우선 집계. 아바타 그림은 그대로(A안: 통계용 메타데이터). TODO Post-MVP '옷 색 변경(확장 B)'의 데이터+통계+UI 부분 구현

### 신규/변경
- stores/outfitStore.ts — NewOutfit/Outfit에 itemColors(Record<itemId,hex>) 추가, mapRow 폴백(`?? {}`), insert payload에 item_colors
- lib/database.types.ts — outfits Row/Insert/Update에 item_colors 추가
- hooks/useSaveOutfitForm.ts — itemIds→items 입력 변경, 아이템별 색상 상태/기본값/setItemColor 추가
- components/save-outfit/ItemColorPicker.tsx — 신규. 착용 아이템별 색상 선택 UI. **접이식(아코디언)**: 기본은 현재 색만 표시, 탭한 아이템만 팔레트 펼침, 선택 시 접힘 (선택 피로도 최소화 — TODO 색상 방향 노트 반영)
- components/SaveOutfitSheet.tsx — **2단계 마법사**: 1단계 아이템 색상 → 2단계 날씨/기분/메모. 단계 인디케이터·이전/다음 네비. 화면당 항목을 줄여 저장 피로도 감소. (열릴 때 1단계 초기화는 effect 대신 prop 변화 시 렌더 중 보정 — react-hooks set-state-in-effect 회피)
- components/save-outfit/SaveOutfitActions.tsx — 단계별 재사용 위해 라벨/핸들러(secondary·primary) 받도록 일반화
- app/(tabs)/create.tsx — SaveOutfitSheet에 equippedItems 전달
- lib/monthlyStats.ts — `outfit.itemColors[itemId] ?? item.color`로 집계

### 리뷰에서 발견·반영
- 아바타 색/통계 색 불일치 가능성(픽셀 스프라이트는 고정색) → 사용자 합의로 A안(메타데이터만) 채택, 향후 틴트 에셋 완료 시 동일 itemColors로 아바타 구동 가능
- 기존 코디/구 DB 호환: itemColors 옵셔널 폴백으로 마이그레이션 없이 읽기 안전

### 검증
- npx tsc --noEmit → PASS / npx expo lint → PASS

### 남은 문제 (사용자 작업)
- DB 마이그레이션 필요: `alter table outfits add column if not exists item_colors jsonb not null default '{}'::jsonb;` (미적용 시 저장 insert가 실패)

## 2026-06-12 (fix: 즐겨찾기 토글 실패 시 Alert 피드백 추가)

### 처리 항목
- 이슈 #84 / 작업 브랜치: fix/favorite-toggle-error-feedback
- "즐겨찾기 버튼이 동작하지 않는다" 제보 진단: 근본 원인은 DB에 is_favorite 컬럼 미존재(사용자 마이그레이션 필요). 토글은 낙관적 업데이트 후 update 실패 시 조용히 롤백만 되어 사용자에게 무피드백이던 문제를 보완

### 신규/변경
- app/outfits.tsx — onToggleFav를 async로 바꿔 toggleFavorite 반환 에러를 Alert로 안내 (Alert import 추가)
- app/outfit/[id].tsx — 상세 화면 별 버튼도 동일하게 onToggleFav 콜백 추출 + 실패 시 Alert (Alert는 기존 import 활용)
- 코드베이스 관례 준수: create.tsx·item-new.tsx의 Alert.alert('...실패', error)와 동일 패턴

### 검증 (실기동, Expo web + Playwright)
- npx tsc --noEmit → PASS / npx expo lint → PASS
- 별 탭 시: 낙관적 flip(@80ms '즐겨찾기 해제'=켜짐) → PATCH /outfits 400(is_favorite 컬럼 없음) → 롤백('즐겨찾기 추가'=꺼짐). **에러 분기 도달 확정** → 이 시점에 Alert 실행
- Alert 다이얼로그 자체는 react-native-web에서 no-op이라 web에선 미표시 — 네이티브(모바일)에서만 시각 확인 가능. 코드 경로와 표시될 에러 문자열은 검증됨

### 남은 문제 (사용자 작업)
- 근본 해결은 DB 마이그레이션: `alter table outfits add column if not exists is_favorite boolean not null default false;` 실행 시 즐겨찾기 정상 동작
- #78(item_ids text[]) 마이그레이션도 함께 미적용 상태

## 2026-06-12 (feat: 빈 코디 저장 차단 + 통계 색상/스타일 실데이터 검증)

### 처리 항목
- 이슈 #82 / 작업 브랜치: feature/empty-outfit-save-guard
- ① 아이템 0개로 코디 저장이 가능하던 문제 → 저장 버튼 비활성으로 차단·유도
- ② 사용자 등록 아이템의 월간 리포트 색상 집계 실기동 검증
- ③ "많이 입은 스타일" 카드 구현 가능성 판단 → **유지 결정** (PRD 핵심 기능 "스타일 분석" 명시 + 아이템 등록 시 스타일 태그 선택 + monthlyStats 집계 이미 동작. 비어 보였던 건 코디 저장 실패(#78)로 데이터가 없었기 때문)

### 신규/변경
- components/outfit-editor/CreateHeader.tsx — saveDisabled prop 추가 (item-new 저장 버튼의 disabled 관례와 동일: opacity 0.35 + accessibilityState + 접근성 힌트)
- app/(tabs)/create.tsx — 장착 아이템 0개면 저장 버튼 비활성

### 검증 (실기동, Expo web + Playwright)
- npx tsc --noEmit → PASS / npx expo lint → PASS
- 저장 가드: 빈 코디에서 aria-disabled=true·강제 클릭에도 시트 안 열림 / 장착 시 활성·시트 열림 / 해제 시 다시 비활성
- 아이템 등록(UI) → 코디 저장(사용자 아이템 2종) → /outfits 정상 (사용자 아이템은 uuid라 마이그레이션 없이도 저장 가능)
- 통계: 색상 "레드 50% / 블루 50%" 팔레트 이름으로 정확 집계, 아이템 TOP 5 정상, **스타일 #feminine/#chic/#casual 각 1회 정상 집계** — 검증 데이터 정리 완료

### 남은 문제
- outfits.item_ids 마이그레이션(#78)은 여전히 미적용 — 카탈로그 아이템(top_002 등) 코디 저장은 계속 실패 상태 (사용자 작업 필요)
- 스타일 카드 표기가 영문 태그(#feminine)인데 아이템 등록 화면은 한글(페미닌) — 한글 라벨 통일을 후속 작업으로 제안
## 2026-06-12 (feat: 잠자는 옷장 실데이터 전환 — mock 제거, outfits 기반 역산)

### 처리 항목
- 이슈 #80 / 작업 브랜치: feature/sleeping-wardrobe-real-data
- 잠자는 옷장 화면의 mock 데이터(SLEEPING_ITEMS 18종)를 제거하고 DATA_MODEL.md 계산 규칙(outfits에서 마지막 착용일 역산 → 30일 이상)을 실구현

### 신규/변경
- constants/sleepingWardrobe.ts — mock 18종·고정 카운트 제거. SleepingCategory를 앱 표준(top/bottom/shoes/hair/accessory)으로 통일(#74 피드백), SLEEPING_THRESHOLD_DAYS(30)·라벨 헬퍼 추가
- lib/sleepingWardrobe.ts 신규 — buildSleepingItems(outfits, items): 아이템별 마지막 착용일 역산 후 30일 이상만 반환. getSleepingDays 공용화(SleepingItemList의 중복 구현 제거)
- hooks/useSleepingWardrobe.ts — itemStore(카탈로그+사용자 아이템)·outfitStore 실데이터 연결, fetch on mount, 카테고리별 counts·totalCount 노출. 필터/정렬 로직은 유지
- components/sleeping-wardrobe/SleepingCategoryTabs.tsx — counts prop화, 새 카테고리 라벨·아이콘(신발 footsteps, 헤어 cut, 악세서리 glasses)
- components/sleeping-wardrobe/SleepingFilterSheet.tsx — 분류 칩 한글 라벨 매핑 (세부 필터는 styleTags 기반)
- components/sleeping-wardrobe/SleepingItemList.tsx — "데이터 없음"(아직 잠자는 옷이 없어요)과 "필터 결과 없음" 빈 상태 구분
- app/(tabs)/more.tsx — 훅의 totalCount/counts 연결

### 리뷰에서 확인한 사항
- 착용 기록이 없는 아이템은 판정 기준일이 없어 제외(DATA_MODEL 규칙 그대로). "등록만 하고 한 번도 안 입은 사용자 아이템"을 포함할지는 정책 결정 필요 — 후속 검토
- 카탈로그 아이템의 잠자는 판정은 outfits.item_ids 마이그레이션(#78) 적용 후부터 동작 (현재 DB는 uuid[]라 카탈로그 id가 코디에 저장되지 못함)

### 검증 (실기동, Expo web + Playwright + Supabase 픽스처)
- npx tsc --noEmit → PASS / npx expo lint → PASS
- 픽스처(사용자 아이템 3종 + 코디 3건: 63일 전·42일 전·2일 전)로 확인:
  - 잠자는 옷 2개 집계 (2일 전 착용 아이템은 제외) / 카테고리 카운트 전체2·상의1·신발1·나머지0
  - 수면일수 배지 63일째·42일째, 마지막 착용일 표기 정확
  - 정렬 토글(오래된 순↔최신 순) 순서 반전 확인
  - 빈 카테고리 탭 → "조건에 맞는 옷이 없어요" + 필터 초기화 동작
  - 필터 시트: 분류 한글 라벨, styleTags 세부 필터(vintage → 부츠만) 동작
  - 픽스처 삭제 후 기본 빈 상태 "아직 잠자는 옷이 없어요" 표시 확인 (검증 데이터 정리 완료)

## 2026-06-12 (fix: 코디 저장 실패 원인 규명 — outfits.item_ids uuid[]→text[] 마이그레이션)

### 처리 항목
- 이슈 #78 / 작업 브랜치: fix/outfit-item-ids-text-array
- 코디저장→통계 flow 실기동 검증(Expo web + Playwright) 중 발견: 아이템을 장착한 코디 저장이 실패 (`invalid input syntax for type uuid: "top_002"`, 22P02)

### 원인
- DB `outfits.item_ids`가 `uuid[]`(DATA_MODEL.md 설계)인데, 앱 전체(에디터→아바타 렌더→캘린더→통계)는 카탈로그 스프라이트 id(문자열)를 item id로 사용
- lib/database.types.ts는 이미 `string[]`이라 타입체크로는 잡히지 않음. 빈 배열은 통과해서 "빈 코디만 저장되는" 형태로 증상이 가려짐
- 웹에서는 Alert.alert가 no-op이라 저장 실패가 무피드백으로 삼켜짐 (모바일에서는 Alert 표시됨)

### 신규/변경
- docs/DATA_MODEL.md — outfits 스키마 `item_ids text[]`로 정정, 2026-06-12 마이그레이션 블록 추가, itemIds 주석을 "카탈로그 id 또는 Item.id 혼합"으로 명확화. 코드 변경 없음
- **사용자 작업 필요**: Supabase SQL Editor에서 `alter table outfits alter column item_ids type text[] using item_ids::text[];` 실행

### 검증 (실기동, Expo web + Playwright)
- 로그인 → 코디만들기 → top_002/bottom_010/shoes_001 장착 → 저장 시트(날씨/기분/메모) → 저장: **실패 재현** (시트 유지, 통계 미반영)
- 필드별 분리 insert 진단: mood/weather/memo 단독 OK, item_ids에 'top_002' 포함 시에만 22P02 → 원인 확정
- 헤어/악세서리 빈 카테고리 "추후 업데이트될 예정입니다" 문구 정상 표시 확인
- 빈 코디 저장은 성공: /outfits 목록 표시, 통계 "총 코디 수 1회" 집계 정상 (검증 데이터는 삭제 완료)
- 마이그레이션 적용 후 풀 플로우 재검증 필요

## 2026-06-12 (feat: 목데이터 제거 + 가방→헤어 카테고리 교체 + 빈 카테고리 안내 문구)

### 처리 항목
- 이슈 #76 / 작업 브랜치: feature/real-assets-catalog-cleanup
- 실제 아바타 PNG 에셋 추가(사용자 제작: top_002, bottom_009~011, shoes_001/002/007, base 갱신)에 맞춰 카탈로그를 실물 기준으로 정리

### 신규/변경
- constants/itemCatalog.ts — 실제 에셋 보유 7종만 남기고 목데이터 26종 제거 (accessory '없음' 포함)
- constants/items.ts — Category에서 'bag' → 'hair' 교체. 헤어는 RENDER_ORDER에서 상의 위 레이어. 가방은 accessory 서브카테고리('가방')로 이동
- components/outfit-editor/CategoryRail.tsx — 카테고리 이모지 👜 → 💇
- components/outfit-editor/ItemPickerPanel.tsx, components/item-select/ItemGrid.tsx — 빈 카테고리/서브카테고리에 "추후 업데이트될 예정입니다 / 조금만 기다려주세요" 빈 상태 문구 추가
- lib/avatarAssets.ts — 실제 PNG require 매핑 + 미리보기 스케일(사용자 선행 작업 포함)

### 리뷰에서 확인한 사항
- 'bag'/'accessory_004' 참조는 constants/items.ts 외에 없음 — 컴포넌트들은 ITEM_CATEGORIES/CATEGORY_LABELS를 동적으로 참조하므로 타입 교체만으로 전파됨
- 잠자는 옷장의 '신발/가방'은 자체 SleepingCategory 타입(별개 기능)이라 영향 없음
- 주의: DB(items.category='bag')에 저장된 사용자 아이템이 있다면 isCategory 가드에 걸려 화면에서 제외됨. 과거 코디의 삭제된 목 아이템 id는 렌더 시 자동 무시됨(크래시 없음)

### 검증
- npx tsc --noEmit → PASS
- npx expo lint → PASS (error/warning 없음)
## 2026-06-11 (잠자는 옷장 피드백 반영: 죽은 어포던스 제거·수면일수 배지·빈 상태 개선)

### 처리 항목
- 이슈 #74 / 작업 브랜치: feature/sleeping-wardrobe-ui-feedback
- 잠자는 옷장 화면 검토 후 UI 문제 반영

### 신규/변경
- components/sleeping-wardrobe/SleepingItemList.tsx
  - 아이템 카드가 onPress 없는 TouchableOpacity + chevron(>)이라 "탭하면 이동"처럼 보이던 죽은 어포던스 제거 (상세 화면이 없으므로 비인터랙티브 View로)
  - 수면 일수를 텍스트("337일")에서 pill 배지("337일째")로 변경, 180일 이상 장기 수면은 danger 톤으로 강조
  - 빈 상태에 "필터 초기화" 버튼 추가(기존 clearFilters 연결) — 안내문만 있고 복구 동선이 없던 문제
- app/(tabs)/more.tsx — SleepingItemList에 hasActiveFilter/onClearFilters 전달

### 피드백만 (이슈 #74에 기록, 별도 작업 제안)
- 화면 전체가 mock 데이터(SLEEPING_ITEMS) — itemStore·outfitStore 실데이터로 "마지막 착용일" 계산 가능 (PRD 핵심 요구의 실구현)
- 카테고리 체계가 앱 표준(top/bottom/shoes/bag/accessory)과 불일치 — 실데이터 전환 시 정리
- 카테고리 탭·툴바 sticky 고정 검토

### 검증
- npx tsc --noEmit → PASS
- npx expo lint → PASS
## 2026-06-11 (월간 리포트 피드백 반영: 색상명 표시·집계 기준·레이아웃 정렬)

### 처리 항목
- 이슈 #71 / 작업 브랜치: feature/monthly-stats-feedback (PR #70 머지로 develop 정상화 → develop 위로 리베이스, PR #72 base를 develop으로 전환)
- 월간 리포트 화면 검토 후 버그·UX 문제 반영 + 색상 방향 결정 반영

### 신규/변경
- constants/colorPalette.ts 신규 — 8색 공용 팔레트 + hex→팔레트 최근접 매칭(resolvePaletteColor). app/item-new.tsx의 로컬 COLOR_OPTIONS/COLOR_LABELS을 이 모듈 기반으로 교체(중복 제거)
- lib/monthlyStats.ts — 색상 집계를 hex 원값 대신 팔레트 색상명 기준으로 그룹화(#1C1C1C·#2A2A2A → 블랙). **색상 방향 결정: 색은 옷이 가진 속성으로 보고 카탈로그(개발자 큐레이션)·사용자 아이템을 모두 집계**(어제 검토 중 논의된 "카탈로그 제외"안은, 개발자가 카탈로그 색을 의미 있게 등록하기로 하면서 철회). topItems에 id 포함, 0% 항목 필터
- components/monthly-stats/TopColorsCard.tsx — 범례에 hex 대신 색상명 표시, 방어용 빈 상태(아이템 삭제로 색 못 구한 경우) 추가
- components/monthly-stats/TopItemsCard.tsx — React key를 label(중복 가능) → id로
- components/monthly-stats/TopStylesCard.tsx — 태그/횟수가 좌우로 분리돼 대응을 알 수 없던 레이아웃을 행 단위(태그+횟수)로 재구성
- components/monthly-stats/TotalOutfitsCard.tsx — diff 0일 때 "지난 달보다 0회 ↑" → "지난 달과 동일"(중립색)
- components/monthly-stats/MonthNavigator.tsx — nextDisabled prop 추가(미래 달 이동 차단), 접근성 라벨 보강
- app/(tabs)/stats.tsx — 월간 카드(월 의존)를 먼저, 옷장 현황 카드(월 무관)를 뒤로 재배치. 현재 달에서 다음 달 버튼 비활성화. 공유 메시지 색상도 색상명으로 표기
- TODO.md — "색상 방향(2026-06-11 결정)" 섹션 추가: 현재=색은 옷 속성·모두 집계, 확장=방향 3(확장 B, 기본색+선택 시 색 변경 옵션, 피로감 최소화). Post-MVP 항목을 확장 B 기준으로 갱신

### 검증
- npx tsc --noEmit → PASS
- npx expo lint → PASS (exit 0)
- Metro(8081) iOS 번들 200 정상

## 2026-06-11 (fix: homeHint.ts 병합 오류 수정 — develop 빌드 실패 해소)

### 처리 항목
- 이슈 #69 / 작업 브랜치: fix/home-hint-bad-merge
- origin/develop의 lib/homeHint.ts에 구버전(SecureStore 직접 사용)과 신버전(keyValueStore 사용)이 한 파일에 합쳐진 채 커밋되어 있어(잘못된 충돌 해결 추정) tsc·Metro 번들링이 모두 실패하던 문제

### 신규/변경
- lib/homeHint.ts — keyValueStore 기반 신버전(#63 리팩토링 의도)만 남기고 구버전 잔재 제거. 함수 시그니처 동일

### 검증
- npx tsc --noEmit → PASS
- npx expo lint → PASS
- npx expo start --port 8081 → packager-status:running, iOS 번들 200(약 9.3MB)·Web 번들 정상 (수정 전에는 양쪽 모두 SyntaxError)

## 2026-06-09 (PRD 스코프 정합: 알림 화면 추가)

### 처리 항목
- 이슈 #65 / 작업 브랜치: docs/prd-add-notifications-scope
- 최근 추가된 인앱 알림 화면(app/notifications.tsx 등)이 PRD MVP 범위 목록에 없어 스코프 불일치 → 기능 유지 결정에 따라 PRD를 코드에 맞춤

### 신규/변경
- docs/PRD.md — MVP 범위에 "알림 화면 (인앱 알림 목록 — 푸시 알림 아님)" 추가
- docs/PRD.md — 제외 범위의 "푸시 알림"에 단말 푸시 발송만 제외이며 인앱 알림 목록은 포함임을 명시
## 2026-06-09 (안티패턴 정리: 타입 우회 + 스토리지 폴백 중복)

### 처리 항목
- 이슈 #63 / 작업 브랜치: refactor/storage-dedup-tabbar-typing

### 신규/변경
- app/(tabs)/_layout.tsx — webStickyTabBar의 `as never` 제거
  - web 전용 값 `position: 'sticky'`만 `as ViewStyle['position']`로 캐스팅, 변수는 `ViewStyle | null`로 타입 지정 → bottom/zIndex 타입 체크 복구
- lib/keyValueStore.ts 신규 — `isWeb ? localStorage : SecureStore` 폴백을 `getStoredValue`/`setStoredValue` 단일 모듈로 추출
- lib/onboarding.ts, lib/homeHint.ts — 복붙된 폴백 로직을 keyValueStore 헬퍼 사용으로 교체(각 ~22줄 → ~11줄). 함수 시그니처 유지

### 검증
- npx tsc --noEmit → PASS
- npx eslint (변경 4파일) → PASS
## 2026-06-11 (HARNESS 문서 정비: CLAUDE.md 연결 및 중복·오타 정리)

### 처리 항목
- 이슈 #67 / 작업 브랜치: docs/harness-cleanup
- HARNESS/*.md가 CLAUDE.md에서 참조되지 않아 Claude Code가 자동으로 읽지 않는 문제(죽은 설정) 및 문서 간 중복·충돌 정리

### 신규/변경
- CLAUDE.md — 작업 방식 섹션을 @HARNESS 임포트로 교체(router/context/loop/roles 자동 로드), 검증 명령어 섹션 신설(tsc/lint), TODO 규칙을 "TODO 진행 요청 시"로 범위 한정
- HARNESS/router.md — 규칙 섹션의 의미 없는 "9" 한 줄 제거(오타)
- HARNESS/context.md — 문서 우선순위 명시(PRD > ADR > 기타), 문서·코드 불일치 시 확인 후 수정 규칙 추가
- HARNESS/roles.md — loop.md Report와 중복되던 최종 답변 형식 제거, loop.md Report로 일원화
- HARNESS/loop.md — Report 항목에 "리뷰에서 발견·수정한 문제" 추가

### 비고
- 문서 변경만. 코드 변경 없음.

## 2026-06-07 (설정/프로필 + 계정 삭제 + 로고)

### 처리 항목
- 이슈 #46(번들), #45(계정 삭제) / 작업 브랜치: feature/profile-settings-and-logo

### 신규/변경
- 설정/프로필/약관/개인정보/문의/앱정보 화면, 홈 메뉴 시트, 약관 링크 컴포넌트
- 계정 삭제: supabase/functions/delete-account(Edge Function), authStore.deleteAccount, app/profile.tsx UI(2단계 확인)
  - Edge Function은 JWT 검증 후 service_role로 outfits/items/profiles + auth 계정 삭제
  - 배포 필요(사용자): `supabase functions deploy delete-account`
- tsconfig: supabase/functions를 앱 타입체크에서 제외
- 앱 로고: icon/splash/favicon/android-icon 에셋 교체(1024² 아이콘), app.json adaptive 배경색 변경
- 통계/잠자는 옷장 화면 보강

### 검증
- npx tsc --noEmit → PASS
- npx expo lint → PASS

## 2026-06-01 (챌린지 화면 구현)

### 처리 항목
- TODO: Phase 4 — 챌린지 화면 (제공된 디자인 시안 기준, mock 데이터)
- 작업 브랜치: feature/challenge-screen

### 신규/변경
- constants/challenges.ts 신규
  - Challenge/Badge/ChallengeSummary 타입 + mock 데이터(히어로 통계, 챌린지 4종, 배지 5종)
  - 아이콘은 string literal union으로 두고 표현은 컴포넌트에서 매핑 (constants에 RN 의존 없음)
- components/challenge/ChallengeHeader.tsx 신규 — 뒤로가기 + 타이틀 + 도움말 (outfits.tsx 헤더 패턴)
- components/challenge/ChallengeHeroCard.tsx 신규 — 격려 메시지·연속/주간 기록 통계·아바타(OutfitAvatar)·하트 말풍선
- components/challenge/ChallengeListItem.tsx 신규 — 챌린지 카드(아이콘/제목/설명/상태칩/진행바/진행도/chevron)
- components/challenge/ChallengeList.tsx 신규 — "진행 중인 챌린지" 섹션 + 진행 개수 + 리스트
- components/challenge/BadgeShelf.tsx 신규 — "획득한 배지" 가로 스크롤, 잠금 배지 표시
- components/challenge/ChallengeBottomBanner.tsx 신규 — 자동 진행 안내 배너
- app/challenge.tsx 신규 — 위 컴포넌트 조립 (잠자는 옷장 화면과 동일 구조)
- components/HomeHeader.tsx 변경 — 동작 없던 bell 아이콘을 award 아이콘으로 교체, /challenge 진입 동선 연결
  - (PRD가 푸시 알림을 MVP 제외하므로 bell 아이콘은 의미 없음 → 챌린지 진입으로 활용)

### 비고
- 진행도/배지는 mock. 추후 코디 저장 데이터 기반 실제 진행 로직으로 대체 예정(별도 항목).
- 디자인 시스템 토큰(colors/spacing/radius), 카드/태그/아이콘 규칙 준수. any 미사용, import type 사용.

### 검증
- npx tsc --noEmit → PASS
- eslint (변경 파일) → PASS
- npx prettier --check (변경 파일) → PASS
## 2026-06-07 (홈 화면 실시간 날씨 연동)

### 처리 항목
- 홈 DateWeatherBar의 하드코딩 날씨(`⛅ 22°C`)를 실제 API 연동으로 교체
- 작업 브랜치: feature/weather-api / 이슈 #37

### 신규/변경
- lib/weather.ts 신규 — Open-Meteo 현재 날씨 조회(`fetchCurrentWeather`), WMO 코드→아이콘/설명 매핑. API 키 불필요(무료, 비용 없음)
- hooks/useWeather.ts 신규 — expo-location 권한 요청 → 현재 위치 → 날씨 조회. 권한 거부/실패 시 'error'
- components/DateWeatherBar.tsx 변경 — useWeather 사용, 성공 시 아이콘+기온 표시, 그 외(로딩/에러)엔 날짜만 표시
- app.json 변경 — expo-location 플러그인 + 위치 권한 안내 문구 추가
- package.json — expo-location 추가

### 비고
- Open-Meteo는 API 키·카드 등록이 없어 과금 위험 0.
- 위치 권한 거부 또는 조회 실패 시 날씨 영역을 숨기고 날짜만 표시(폴백).
- 함께 작업한 AvatarCard 변경(방 배경 비율 수정·액션 버튼 제거)은 별도 변경분으로 이 브랜치에 미포함.

## 2026-06-01 (코디 저장 시트 책임 분리)

### 처리 항목
- GitHub Issue: #32 Refactor save outfit sheet responsibilities
- 작업 브랜치: feature/refactor-save-outfit-sheet

### 신규/변경
- hooks/useSaveOutfitForm.ts 신규
  - mood/weather/memo 상태, chip toggle, 저장 input 생성 로직을 sheet UI에서 분리
- components/save-outfit/OptionChipGroup.tsx 신규
  - 날씨/기분 chip 그룹 렌더링 공통화
- components/save-outfit/SaveOutfitMemoField.tsx 신규
  - 저장 시트 memo 입력 UI 분리
- components/save-outfit/SaveOutfitActions.tsx 신규
  - 취소/저장 버튼과 saving indicator UI 분리
- components/SaveOutfitSheet.tsx 축소
  - 기존 218줄 → 90줄
  - modal shell, title, 섹션 조립, 저장 submit 연결만 담당

### 검증
- npm run typecheck → PASS
- npm run lint → PASS
- npx prettier --check 변경 파일 → PASS
- git diff --check → PASS

## 2026-06-01 (캘린더 화면 책임 분리)

### 처리 항목
- 완료된 리팩토링 GitHub Issue 정리: #12, #14, #16, #18, #20, #22, #24, #26, #28 닫기
- GitHub Issue: #30 Refactor calendar screen responsibilities
- 작업 브랜치: feature/refactor-calendar-screen

### 신규/변경
- lib/calendar.ts 신규
  - 6주 캘린더 cell 생성 로직을 route 화면에서 분리
- hooks/useCalendarMonth.ts 신규
  - 연/월 이동, 오늘 날짜 key, 선택 날짜 상태, 월별 cell 계산을 hook으로 분리
- components/calendar/CalendarHeader.tsx 신규
  - 월 이동 헤더 UI 분리
- components/calendar/CalendarGrid.tsx 신규
  - 요일 헤더, 날짜 grid, 날짜 선택, mini avatar 렌더링 분리
- components/calendar/SelectedOutfitCard.tsx 신규
  - 선택 날짜의 날씨/아이템/memo 상세 카드 분리
- app/(tabs)/calendar.tsx 축소
  - 기존 335줄 → 54줄
  - route 화면은 outfit fetch, 날짜별 outfit map, 선택 outfit item 파생, 섹션 조립만 담당

### 검증
- npm run typecheck → PASS
- npm run lint → PASS
- npx prettier --check 변경 파일 → PASS
- git diff --check → PASS

## 2026-06-01 (공통 코디 아바타 렌더링 분리)

### 처리 항목
- GitHub Issue: #22 Refactor shared outfit avatar rendering
- 작업 브랜치: feature/refactor-outfit-avatar

### 신규/변경
- components/OutfitAvatar.tsx 신규
  - 현재 코디 화면들이 공통으로 쓰는 base avatar 이미지 렌더링을 단일 컴포넌트로 분리
- components/AvatarCard.tsx
  - 홈 카드의 직접 `BASE_AVATAR` import 제거 후 `OutfitAvatar` 사용
- components/outfit-editor/AvatarPreview.tsx
  - 코디 생성 preview의 base avatar 렌더링을 `OutfitAvatar`로 교체
- app/(tabs)/calendar.tsx
  - 캘린더 mini avatar 렌더링을 `OutfitAvatar`로 교체
- app/outfits.tsx, app/outfit/[id].tsx
  - 코디 목록/상세의 base avatar 렌더링을 `OutfitAvatar`로 교체
- 온보딩 일러스트는 프레젠테이션 전용 시안이므로 이번 공통화 범위에서 제외
## 2026-06-01 (아이템 카탈로그 데이터 모듈 분리)

### 처리 항목
- GitHub Issue: #28 Refactor item catalog data module
- 작업 브랜치: feature/refactor-item-catalog-data

### 신규/변경
- constants/itemCatalog.ts 신규
  - 33개 static item catalog 배열을 전용 데이터 모듈로 분리
- constants/items.ts 축소
  - 기존 373줄 → 68줄
  - Category/StyleTag/CatalogItem 타입, category label/subcategory/render order, helper 함수 public API 유지
  - 기존 `ITEMS`, `getItemsByCategory`, `getItemById`, `isCategory` import 경로 유지

### 검증
- item id 개수 확인 → 33개
- npm run typecheck → PASS
- npm run lint → PASS
- npx prettier --check 변경 파일 → PASS
- git diff --check → PASS
## 2026-06-01 (인증 화면 공통 UI 분리)

### 처리 항목
- GitHub Issue: #24 Refactor shared auth screen components
- 작업 브랜치: feature/refactor-auth-screens

### 신규/변경
- components/auth/AuthScreen.tsx 신규
  - SafeAreaView, KeyboardAvoidingView, 중앙 content, footer 배치 공통화
- components/auth/AuthHeader.tsx 신규
  - 인증 화면 제목/설명 typography 공통화
- components/auth/AuthTextField.tsx 신규
  - label + TextInput 필드 스타일과 기본 입력 props 공통화
- components/auth/AuthSubmitButton.tsx 신규
  - submit 버튼, disabled opacity, loading indicator 공통화
- components/auth/AuthErrorText.tsx 신규
  - 인증 에러 텍스트 표시 공통화
- components/auth/AuthFooterLink.tsx 신규
  - 로그인/회원가입 전환 footer link 공통화
- components/auth/AuthDivider.tsx 신규
  - 로그인 화면의 "또는" 구분선 컴포넌트 분리
- app/login.tsx 축소
  - 기존 259줄 → 138줄
  - 로그인/카카오 인증 상태와 submit 흐름은 유지하고 반복 UI를 공통 컴포넌트로 교체
- app/signup.tsx 축소
  - 기존 230줄 → 119줄
  - 회원가입 validation/auth 흐름은 유지하고 반복 UI를 공통 컴포넌트로 교체
## 2026-06-01 (아이템 선택 화면 책임 분리)

### 처리 항목
- GitHub Issue: #26 Refactor item select screen responsibilities
- 작업 브랜치: feature/refactor-item-select-screen

### 신규/변경
- hooks/useItemSelect.ts 신규
  - route category 검증, active subcategory 상태, category label, filtered items 계산 분리
- components/item-select/ItemSelectHeader.tsx 신규
  - 아이템 선택 헤더 UI 분리
- components/item-select/ItemSubCategoryTabs.tsx 신규
  - 서브카테고리 탭 UI 분리
- components/item-select/ItemGrid.tsx 신규
  - 3열 아이템 그리드와 카드 렌더링 분리
- app/item-select.tsx 축소
  - 기존 182줄 → 32줄
  - 라우트 화면은 hook 호출, router.back 연결, 섹션 조립만 담당
## 2026-06-01 (공통 날짜 유틸 분리)

### 처리 항목
- GitHub Issue: #20 Refactor shared date utilities
- 작업 브랜치: feature/refactor-shared-date-utils
- 기준: 닫힌 리팩토링 PR #13, #15, #17, #19 확인 후 후속 작업

### 신규/변경
- lib/date.ts 신규
  - YYYY-MM-DD 로컬 날짜 key, 월 key, 요일 라벨, 날짜 표시 포맷 함수 분리
  - `parseDateKey`는 `YYYY-MM-DD`를 로컬 Date로 파싱해 UTC 파싱 시차 문제를 피하도록 구성
- components/DateWeatherBar.tsx
  - 로컬 요일/날짜 포맷 helper 제거 후 공통 유틸 사용
- components/SaveOutfitSheet.tsx
  - 오늘 날짜 생성 로직을 `getTodayDateKey`로 교체
- app/(tabs)/index.tsx
  - 오늘 코디 조회 날짜 key 생성 로직 공통화
- app/(tabs)/calendar.tsx
  - 캘린더 cell key, 요일 헤더, 선택 날짜 표시 로직 공통화
- app/outfits.tsx, app/outfit/[id].tsx
  - 코디 목록/상세 날짜 표시 helper 제거 후 공통 유틸 사용
- lib/monthlyStats.ts
  - 월 key 생성 로직을 `lib/date.ts`로 이동

### 검증
- npm run typecheck → PASS
- npm run lint → PASS
- npx prettier --check 변경 파일 → PASS
- git diff --check → PASS

## 2026-05-31 (월간 통계 화면 책임 분리)

### 처리 항목
- GitHub Issue: #18 Refactor monthly stats screen responsibilities
- 작업 브랜치: feature/refactor-monthly-stats

### 신규/변경
- lib/monthlyStats.ts 신규
  - 월 key 생성, 월간 리포트 데이터 계산, 아이템/색상/스타일 집계 분리
- hooks/useMonthNavigation.ts 신규
  - 연/월 상태와 이전/다음 월 이동 로직 분리
- components/monthly-stats/StatsHeader.tsx 신규
- components/monthly-stats/MonthNavigator.tsx 신규
- components/monthly-stats/StatsCard.tsx 신규
- components/monthly-stats/TotalOutfitsCard.tsx 신규
- components/monthly-stats/TopColorsCard.tsx 신규
- components/monthly-stats/TopItemsCard.tsx 신규
- components/monthly-stats/TopStylesCard.tsx 신규
- components/monthly-stats/StatsTipCard.tsx 신규
- components/monthly-stats/EmptyStatsCard.tsx 신규
- app/(tabs)/stats.tsx 축소
  - 기존 466줄 → 79줄
  - 라우트 화면은 outfit fetch, 월 상태, 리포트 계산 결과와 섹션 조립만 담당
## 2026-05-31 (잠자는 옷장 화면 책임 분리)

### 처리 항목
- GitHub Issue: #16 Refactor sleeping wardrobe screen responsibilities
- 작업 브랜치: feature/refactor-sleeping-wardrobe

### 신규/변경
- constants/sleepingWardrobe.ts 신규
  - 잠자는 옷장 mock 데이터, 카테고리 타입, 정렬 타입, 카테고리별 카운트 분리
- hooks/useSleepingWardrobe.ts 신규
  - 선택 카테고리, 정렬 상태, 필터링/정렬된 item 목록, 정렬 토글 담당
- components/sleeping-wardrobe/WardrobeHeader.tsx 신규
- components/sleeping-wardrobe/SleepingSummaryBanner.tsx 신규
- components/sleeping-wardrobe/SleepingCategoryTabs.tsx 신규
- components/sleeping-wardrobe/SleepingToolbar.tsx 신규
- components/sleeping-wardrobe/SleepingItemList.tsx 신규
- components/sleeping-wardrobe/SleepingBottomBanner.tsx 신규
- app/(tabs)/more.tsx 축소
  - 기존 634줄 → 44줄
  - 라우트 화면은 hook 결과와 섹션 컴포넌트 조립만 담당
## 2026-05-31 (온보딩 화면 책임 분리)

### 처리 항목
- GitHub Issue: #14 Refactor onboarding screen responsibilities
- 작업 브랜치: feature/refactor-onboarding-screen

### 신규/변경
- constants/onboarding.ts 신규
  - 6개 온보딩 슬라이드 데이터, 리포트 샘플 데이터, 컨페티 데이터를 화면 파일 밖으로 분리
- hooks/useOnboardingPager.ts 신규
  - FlatList ref, 현재 인덱스, 스크롤 동기화, 다음 슬라이드 이동 로직 분리
- components/onboarding/OnboardingSlideView.tsx 신규
  - welcome/feature/final 슬라이드 텍스트 레이아웃 담당
- components/onboarding/OnboardingControls.tsx 신규
  - 첫 화면/중간 화면/마지막 화면의 하단 버튼·도트 UI 담당
- components/onboarding/OnboardingIllustrations.tsx 신규
  - 6개 슬라이드 일러스트 렌더링 담당
- components/onboarding/layout.ts 신규
  - 온보딩 화면 width/height 상수화
- app/onboarding.tsx 축소
  - 기존 785줄 → 62줄
  - 라우트 화면은 인증 완료 처리, FlatList 조립, 하단 컨트롤 연결만 담당

### 검증
- npm run typecheck → PASS
- npm run lint → PASS
- npx prettier --check 변경 파일 → PASS

## 2026-05-31 (코디 생성 화면 책임 분리)

### 처리 항목
- GitHub Issue: #12 Refactor outfit creation screen responsibilities
- 작업 브랜치: feature/refactor-create-screen
- 기준: 이전 카탈로그 리팩토링 브랜치 위에 stacked 작업

### 신규/변경
- hooks/useOutfitEditor.ts 신규
  - active category/subcategory, equipped item state, undo/redo history, filtered items, 저장 itemIds 파생을 담당
- components/outfit-editor/CreateHeader.tsx 신규
- components/outfit-editor/CategoryRail.tsx 신규
- components/outfit-editor/AvatarPreview.tsx 신규
- components/outfit-editor/EditorActionPanel.tsx 신규
- components/outfit-editor/ItemPickerPanel.tsx 신규
- app/(tabs)/create.tsx 축소
  - 기존 461줄 → 87줄
  - 라우트 화면은 저장 시트 상태, 저장 액션, 섹션 조립만 담당

### 검증
- npm run typecheck → PASS
- npm run lint → PASS
- npx prettier --check 변경 파일 → PASS

## 2026-05-31 (카탈로그/데이터 흐름 리팩토링)

### 처리 항목
- 사용자 결정: hair는 현재 제품 범위에서 제외하고, 추후 추가 가능하도록 유지
- 사용자 작업 규칙 추가: 모든 작업은 이슈 생성 → 작업 브랜치 → 완료 후 PR 생성 흐름으로 진행

### 신규/변경
- constants/items.ts — 단일 아이템 카탈로그로 정리
  - ITEM_CATEGORIES, SUB_CATEGORIES, isCategory 추가
  - hair는 현재 Category에서 제외, 추후 확장 가능 주석 보강
- constants/mockItems.ts 삭제 — create/item-select가 constants/items.ts를 사용하도록 전환
- app/(tabs)/create.tsx — hair 카테고리 제거, ITEMS 기반 선택 UI로 변경
- app/item-select.tsx — ITEMS 기반 목록 + category 파라미터 런타임 검증 추가
- app/(tabs)/index.tsx — 오늘 저장된 outfit의 mood/memo 표시
- app/(tabs)/calendar.tsx — mock outfits 제거, outfitStore 데이터 기반 날짜 표시/상세 카드로 변경
- app/(tabs)/stats.tsx — mock 월간 리포트 제거, 저장된 outfits/itemIds 기반 클라이언트 통계 계산
- stores/authStore.ts — initialize 중 auth listener 중복 등록 방지, 초기화 예외 시 로딩 고착 방지
- CLAUDE.md / docs/ARCHITECTURE.md / TODO.md — 실제 구조와 작업 규칙 반영

### 검증
- npm run typecheck → PASS
- npm run lint → PASS
- npx prettier --check 대상 변경 파일 → PASS
- git diff --check → PASS

### 남은 리스크
- GitHub CLI 토큰 만료로 이슈/PR 생성은 미완료
  - `gh auth status`: token invalid
  - 필요 조치: `gh auth login -h github.com` 재인증 후 issue/PR 생성
- 잠자는 옷장(app/(tabs)/more.tsx)은 여전히 mock 데이터 기반

## 2026-05-31 (코디 저장 — Phase 4)

### 처리 항목 (TODO 1개): 코디 저장 (mood, weather, memo)
- HARNESS 절차: router(C) → context 선언 → loop(plan·draft·review·revise·report) → roles
- 사용자 결정: 저장 입력을 '저장 바텀시트(모달)'로 받음

### 신규/변경
- stores/outfitStore.ts — addOutfit(NewOutfit) 추가
  - supabase.auth.getUser()로 user_id 확보(미로그인 시 에러 반환), outfits insert + 목록 맨 앞 반영
  - NewOutfit 타입 export
- components/SaveOutfitSheet.tsx (신규) — 저장 바텀시트(Modal)
  - 날씨/기분 칩 선택(토글), 한 줄 메모(50자), 저장/취소, saving 중 로딩·비활성화
  - 날짜는 오늘(YYYY-MM-DD) 자동
- app/(tabs)/create.tsx — '저장' 버튼에 시트 연결
  - 선택 아이템 id 수집 → addOutfit → 성공 시 router.replace('/outfits'), 실패 시 Alert

### 검토(Reviewer)/수정(Reviser)
- 미로그인 사용자: addOutfit에서 '로그인이 필요합니다' 반환 → create에서 Alert 처리
- create.tsx:30 기존 unused CATEGORY_ICONS 경고는 이번 범위 밖이라 미수정(유지)

### 검증
- npm run typecheck → PASS
- npm run lint → PASS (신규 파일 경고 0; 기존 mock 화면 warning만 잔존)
- npm run format:check → PASS
- ⚠️ 미검증(불가): 실제 저장 DB 왕복 — .env.local 실제 키 + is_favorite 컬럼 마이그레이션 필요(사용자)
  + 미로그인 시 저장 불가(설계대로)

### 남은 리스크
- 아이템 PNG 부재로 코디는 색상 placeholder 기반 — item_ids는 저장되나 시각 렌더는 base 아바타
- 저장 후 /outfits 목록에서 확인 가능(이전 PR #7과 연결)

## 2026-05-31 (코디 목록/상세 조회 — Phase 4)

### 처리 항목 (TODO 1개): 코디 목록 / 상세 조회
- HARNESS 절차 준수: router(C 작업) → context 선언 → loop(plan·draft·review·revise) → roles(writer·reviewer·reviser)
- 사용자 결정: ① 코디 목록/상세 조회 처리 ② '코디 저장'은 탭이 아닌 별도 화면 ③ 즐겨찾기(★) 포함

### 신규/변경
- stores/outfitStore.ts (신규) — Zustand. outfits Supabase 연동
  - fetchOutfits(date 내림차순), toggleFavorite(낙관적 업데이트+롤백), removeOutfit
  - DB(snake_case) Row → 앱(camelCase) Outfit 매핑, is_favorite 미존재 DB 방어(?? false)
  - MOOD_LABELS / WEATHER_LABELS (DATA_MODEL Mood/Weather → 한글)
- app/outfits.tsx (신규) — 코디 저장 목록 화면(별도 스택, 탭 아님)
  - 전체 코디 / 즐겨찾기 탭, 3열 그리드 카드(아바타 썸네일·날짜·메모·★ 토글)
  - 빈 상태 / 로딩 / 에러+재시도, 하단 '새 코디 저장하기'(→ create) — 이미지 시안 반영
- app/outfit/[id].tsx (신규) — 코디 상세(아바타 카드·날씨/기분/메모·착용 아이템 칩·★ 토글·삭제)
- app/(tabs)/index.tsx — 홈 하단에 '저장한 코디 보기'(→ /outfits) 버튼 추가
- lib/database.types.ts — outfits에 is_favorite 추가 + 각 테이블 Relationships:[] 보강
  (supabase-js 2.106 update/delete가 never로 추론되던 타입 이슈 해소)
- docs/DATA_MODEL.md — Outfit.isFavorite + outfits.is_favorite 컬럼 + 마이그레이션 SQL 명시

### 검토(Reviewer)와 수정(Reviser)
- 이미지 우상단 '편집'·카드 '⋮' 메뉴: 별도 편집 기능이라 '조회' 범위에서 제외(의도적 축소)
- 상세 화면 삭제: '조회' 범위를 넘으나 이미지 ⋮ 메뉴가 암시하고 코디 관리에 필요해 유지(리스크로 보고)

### 검증
- npm run typecheck → PASS
- npm run lint → PASS (신규 파일 경고 0, 기존 mock 화면 warning 2건은 비차단)
- npm run format:check → PASS
- ⚠️ 미검증(불가): 실제 화면 렌더링·Supabase 왕복. 사유:
  (1) '코디 저장' 미구현이라 outfits 테이블이 비어 목록은 빈 상태로 보임
  (2) is_favorite 컬럼 마이그레이션은 사용자가 Supabase에서 실행해야 동작(DATA_MODEL.md SQL)
  (3) 아바타 썸네일 PNG 부재 → 카드/상세는 base 아바타로 표시

### 남은 리스크
- 코디 저장(다음 TODO) 완료 전에는 목록에 표시할 실데이터가 없음
- is_favorite 마이그레이션 전 즐겨찾기 토글은 DB 오류 가능(코드는 롤백 처리)

## 2026-05-31 (CI/CD 구축)

### 범위: CI 검증 + EAS 스캐폴딩 (사용자 결정)
- 선행: PR #2(feature/auth-onboarding) develop 머지 후, feature/ci-cd를 develop에서 분기
- .github/workflows/ci.yml: PR + develop/main push 시 Node 20·npm ci·typecheck·lint·format:check
- package.json: `typecheck: tsc --noEmit` 스크립트 추가
- app.json: ios.bundleIdentifier / android.package = `com.clothic.app` (사용자 결정)
- eas.json: development/preview/production 빌드 프로필 + production iOS submit(플레이스홀더)
- .github/workflows/eas-build.yml: 수동 트리거(workflow_dispatch) production 빌드(EXPO_TOKEN secret 필요)
- docs/CICD.md: CI 설명 + EAS/Apple 계정 준비·빌드·제출 + App Store 체크리스트
- components/DonutChart.tsx: 렌더 중 가변 변수(currentAngle) 재할당 ESLint error 해소
  (reduce 누적 배열로 시작 각도 사전 계산) — CI lint 통과 위해 필수였음

### 검증 (CI 단계 로컬 시뮬레이션)
- npm ci → PASS (lockfile 동기화 확인)
- npm run typecheck → PASS
- npm run lint → PASS (0 errors; warning 다수는 기존 mock 화면, 비차단)
- npm run format:check → PASS
- package.json/app.json/eas.json JSON 유효성 확인
- ⚠️ 미검증: 실제 EAS 빌드·App Store 제출 (Expo/Apple 계정 + EXPO_TOKEN secret 필요 — 사용자만 가능)

### 정정 (이전 주장 철회)
- 이전 대화에서 "package.json이 최초 커밋부터 깨진 JSON"이라고 했으나 **사실이 아님**.
  node JSON.parse로 최초 커밋·현재 모두 유효 JSON 확인. async-storage도 이미 제거된 상태였음.

## 2026-05-31 (저녁)

### 온보딩 화면 시안 반영 (재작업)
- app/onboarding.tsx — 제공된 6컷 시안에 맞춰 레이아웃·일러스트 정밀 재구성
  - 슬라이드 0(welcome): 텍스트 상단 → room_01 배경 위 아바타 일러스트(ImageBackground),
    하단 시작하기 버튼 → 도트 순
  - 슬라이드 1: 날짜(좌)/날씨(우) 분리 행 + 방 배경 카드 아바타 +
    사진/아바타/직접 선택 버튼(Feather image·MaterialCommunityIcons hanger·Feather plus, 아이콘+라벨)
  - 슬라이드 2: 날씨/오늘 기분(드롭다운 박스)/오늘 한 줄(입력 박스) 필드형 카드
  - 슬라이드 3: 옷장 박스(행거 레일·선반) + '잠자는 옷이 많아요' 배너(아이콘·제목·설명·chevron)
  - 슬라이드 4: 월간 리포트 카드 — 헤더/월 네비, 총 코디 수, DonutChart+범례(5색), TOP3 아이템
  - 슬라이드 5(final): 컨페티 + 아바타 → 중앙 정렬 텍스트 → 도트 → 시작하기 버튼
  - 하단 영역 분기: welcome(버튼→도트) / feature(도트 좌·화살표 우) / final(도트→버튼)
  - (후속) welcome '시작하기'를 goStart→goNext로 변경: 첫 화면 버튼이 다음 장으로 진행,
    온보딩 완료는 마지막 슬라이드 '시작하기'에서만. 사용자 결정(2026-05-31).
    웹에서 마우스로 스와이프 불가해 첫 장만 보이던 문제도 함께 해소(버튼만으로 6장 탐색 가능)
  - (후속2) 버튼을 눌러도 안 넘어가던 문제 수정: scrollToIndex(웹에서 getItemLayout 없이 실패)
    → scrollToOffset(next*SW)로 교체 + getItemLayout 지정. 인덱스 추적도
    onViewableItemsChanged → onScroll(offset/SW 반올림)로 변경(웹에서 더 안정적)
  - 기존 DonutChart 컴포넌트 재사용, 색상은 디자인 시스템(colors) 준수
- 범위: 화면 1개(onboarding.tsx)만 수정. 실제 일러스트 PNG(옷장·컨페티 아바타)는
  미보유 → 보유 에셋(base_female_01, room_01)+스타일/이모지로 시안 구조를 재현

### 검증
- npx tsc --noEmit → 에러 없음
- npx eslint app/onboarding.tsx → 통과
- npx prettier --check app/onboarding.tsx → 정합
- ⚠️ 미검증: 실제 렌더링(시각 확인은 사용자 npm run web/실기기 필요)

## 2026-05-31 (오후)

### 웹 SecureStore 크래시 수정
- 증상: `npm run web` 시 `ExpoSecureStore.default.getValueWithKeyAsync is not a function`
  (lib/onboarding.ts → authStore.initialize → app/_layout.tsx)
- 원인: expo-secure-store는 네이티브 전용 — web에 native 함수가 없음
  (lib/supabase.ts는 이미 Platform 가드 있었으나 lib/onboarding.ts는 누락)
- lib/onboarding.ts 수정 — Platform.OS === 'web'일 때 localStorage로 분기
  (supabase.ts의 storage 분기 정책과 동일, 웹에서도 온보딩 플래그 영속)

### 카카오 OAuth 외부 콘솔 진행 (사용자)
- Supabase Kakao provider 활성화 + REST API Key/Client Secret 설정 완료
- "이메일 없는 사용자 허용" 켜짐
- OAuth 흐름이 카카오 인증 서버까지 도달 확인(provider/키 동작)
- 잔여: 카카오 KOE205 — 요청 scope의 `account_email`이 카카오 동의항목 미설정.
  Supabase(GoTrue)가 Kakao에 account_email을 기본 주입하므로 클라이언트 코드로
  제거 불가 → 해결은 카카오 콘솔 동의항목에서 account_email을 "선택 동의"로 활성화

### 홈 카드 배경 적용
- assets/avatar/background/room_01.png 추가 — 방 배경 일러스트(1023×1537)
- components/AvatarCard.tsx 수정 — 단색 View를 ImageBackground로 교체,
  resizeMode="cover"로 카드에 채움. 아바타는 배경 위 중앙 유지, 액션 버튼은 absolute로 오버레이

### 검증
- lib/onboarding.ts: 웹 분기 추가, 네이티브 경로 기존 동작 유지
- AvatarCard.tsx: ImageBackground(RN 표준) import·교체, 구조 이상 없음
- ⚠️ 미검증(사용자): 실제 화면 렌더링 확인(npm run web / 실기기), 카카오 KOE205 해소 후 재시도

## 2026-05-31

### authStore (Zustand) 구현 (Phase 2)
- stores/authStore.ts 신규 — Supabase Auth 기반 Zustand store
  - 상태: session / user / initialized(세션 복원 완료 플래그)
  - initialize(): supabase.auth.getSession()으로 SecureStore 세션 복원 + onAuthStateChange 구독
  - signUpWithEmail / signInWithEmail / signOut — { error: string | null } 반환(화면 메시지용)
  - type import(Session, User) 사용, any 미사용, strict 통과
- 범위 한정: TODO 규칙대로 "authStore" 항목만 처리.
  로그인/회원가입 화면·인증 가드·카카오 OAuth는 다음 항목으로 남김.

### 검증
- npx tsc --noEmit → 에러 없음
- npx eslint stores/authStore.ts → 통과
- npx prettier --check stores/authStore.ts → 정합

### 로그인 화면 구현 (Phase 2)
- app/login.tsx 신규 — 이메일/비밀번호 로그인 화면
  - 입력 폼(이메일·비밀번호), useAuthStore().signInWithEmail 호출
  - 로딩 상태(ActivityIndicator)·에러 메시지·버튼 비활성화 처리
  - 성공 시 router.replace('/(tabs)'), 회원가입 링크 router.push('/signup')(다음 항목)
  - KeyboardAvoidingView(iOS), 기존 디자인 시스템(colors/spacing/radius) 준수
- 범위 한정: TODO 규칙대로 "로그인 화면" 항목만 처리.
  회원가입 화면·인증 가드·카카오 OAuth는 다음 항목으로 남김.

### 검증
- npx tsc --noEmit → 에러 없음
- npx eslint app/login.tsx → 통과
- npx prettier --check app/login.tsx → 정합(--write 적용 후)

### 회원가입 화면 구현 (Phase 2)
- app/signup.tsx 신규 — 이메일/비밀번호 회원가입 화면
  - 입력 폼(이메일·비밀번호·비밀번호 확인), useAuthStore().signUpWithEmail 호출
  - 클라이언트 검증: 비밀번호 최소 6자(Supabase 기본), 비밀번호 일치 확인
  - 로딩 상태·에러 메시지·버튼 비활성화, 성공 시 router.replace('/(tabs)')
  - 하단 '로그인' 링크 router.back() → login.tsx의 /signup 링크와 왕복 연결
  - login.tsx와 동일 디자인 시스템·레이아웃 적용
- 범위 한정: TODO 규칙대로 "회원가입 화면" 항목만 처리.
  인증 가드·카카오 OAuth는 다음 항목으로 남김.

### 검증
- npx tsc --noEmit → 에러 없음
- npx eslint app/signup.tsx → 통과
- npx prettier --check app/signup.tsx → 정합(--write 적용 후)

### 인증 가드 + AsyncStorage 정리 (Phase 2)
- 사용자 결정: 온보딩 플래그 저장소를 AsyncStorage→expo-secure-store로 교체
- lib/onboarding.ts 신규 — SecureStore 기반 온보딩 플래그 헬퍼
  (isOnboardingDone / setOnboardingDone, 키 'clothic_onboarding_done')
- stores/authStore.ts 확장 — 부트스트랩 게이트로 onboardingDone 상태 + completeOnboarding() 추가
  - initialize(): getSession()·isOnboardingDone() 병렬 로드 후 initialized 설정
- app/_layout.tsx 전면 수정 — 인증 가드
  - AsyncStorage 제거, useSegments 기반 분기:
    온보딩 미완료→/onboarding, 완료·미로그인→/login, 로그인→/(tabs)
  - 복원 완료(initialized) 전 ActivityIndicator 로딩 표시(깜빡임 방지)
- app/onboarding.tsx 수정 — AsyncStorage 제거 → completeOnboarding() 사용,
  완료 후 router.replace('/login') (미로그인 상태이므로)
- 패키지 제거: @react-native-async-storage/async-storage (npm uninstall)
- ⚠️ 규칙 위반(AsyncStorage 사용) 해소 완료 — TODO 현황 메모 갱신

### 검증
- grep AsyncStorage → 코드 사용처 0건(주석 언급만)
- npx tsc --noEmit → 에러 없음
- npx eslint (_layout/onboarding/authStore/lib/onboarding) → 통과
- npx prettier --check → 정합

### 다음 단계
- Phase 2 남은 항목: 카카오 OAuth Supabase 연동 설정

### 카카오 OAuth 연동 (Phase 2)
- lib/supabase.ts — auth.flowType: 'pkce' 추가 (모바일 OAuth code 교환)
- stores/authStore.ts — signInWithKakao() 추가
  - signInWithOAuth({ provider:'kakao', redirectTo: Linking.createURL('auth/callback'),
    skipBrowserRedirect:true }) → WebBrowser.openAuthSessionAsync로 인증창
  - 리다이렉트 URL의 code를 Linking.parse로 추출 → exchangeCodeForSession
  - 취소(success 아님) 시 에러 없이 종료, 성공 시 onAuthStateChange가 세션 갱신
- app/login.tsx — "카카오로 시작하기" 버튼 + '또는' 구분선, kakaoLoading 상태,
  email/kakao 동시 busy 처리
- docs/KAKAO_OAUTH.md 신규 — 카카오 디벨로퍼스/Supabase 대시보드 설정 가이드 +
  실기기 검증 체크리스트
- 한계 명시: 외부 콘솔(카카오 앱 등록·Supabase provider 키·Redirect URL)과
  실기기 OAuth 왕복은 직접 수행/검증 불가 → 코드+문서까지만 처리

### 검증
- npx tsc --noEmit → 에러 없음
- npx eslint (login/authStore/supabase) → 통과
- npx prettier --check → 정합
- ⚠️ 미검증: 실제 카카오 OAuth 왕복(콘솔 설정 + 실기기 필요, KAKAO_OAUTH.md 체크리스트)

### Phase 2 완료
- DB/RLS · authStore · 로그인/회원가입 화면 · 인증 가드 · 카카오 OAuth(코드) 모두 완료
- 잔여: 카카오 OAuth 실기기 검증(사용자), .env.local 실제 키 입력(사용자)

## 2026-05-30

### 문서 정비
- docs/ASSET_PLAN.md 신규 생성
- docs/DATA_MODEL.md 신규 생성
- docs/DESIGN_SYSTEM.md 신규 생성
- docs/PRD.md — 인증·Supabase MVP 범위 반영
- docs/ARCHITECTURE.md — Supabase 스택 전면 보강
- docs/ADR.md — ADR-002 (Supabase) 추가
- docs/TEST_PLAN.md — 인증·RLS 검증 항목 추가
- CLAUDE.md — 기술스택 Supabase 반영
- TODO.md — Phase 0~5 체크리스트 작성

### 프로젝트 초기화 및 홈 화면 구현
- Expo 56 + TypeScript + Expo Router 프로젝트 초기화
- 패키지: expo-router, react-native-safe-area-context, react-native-screens, zustand, @expo/vector-icons
- constants/colors.ts, constants/spacing.ts 생성
- app/_layout.tsx (root layout)
- app/(tabs)/_layout.tsx (탭 바: 홈, 캘린더, +, 통계, 더보기)
- app/(tabs)/index.tsx (홈 화면)
- components/HomeHeader.tsx
- components/DateWeatherBar.tsx
- components/AvatarCard.tsx (placeholder — 에셋 미제작)
- components/MoodMemoCard.tsx
- TypeScript strict mode 통과, 번들 빌드 성공

### 검증
- npx tsc --noEmit → 에러 없음
- Metro 번들 빌드 → 에러 없음

### 다음 단계
- 픽셀 에셋 제작 (ASSET_PLAN.md 참조)
- 코디 만들기 화면 구현

### 잠자는 옷장 화면 구현
- app/(tabs)/more.tsx — 잠자는 옷장 화면 전체 구현
  - 정보 배너 (잠자는 옷 총 개수 표시)
  - 카테고리 필터 탭 (전체·상의·하의·원피스·아우터·신발/가방)
  - 정렬 토글 (오래된 순 ↔ 최신 순)
  - 아이템 리스트 (썸네일·이름·태그·마지막 착용일)
  - 하단 코디 추천 배너
- app/(tabs)/_layout.tsx — '더보기' 탭을 '옷장'으로 변경 (archive-outline 아이콘)

### TODO 재점검 및 정정
- 실제 파일과 TODO.md 대조 → 체크 상태 정정, "현황 메모" 추가
- 확인: 화면 7종은 mock 데이터로 선구현, Supabase/인증/Zustand store는 미구현
- ⚠️ 규칙 위반 발견: app/_layout.tsx·onboarding.tsx의 AsyncStorage 사용
  (CLAUDE.md "AsyncStorage 금지"와 충돌 — Phase 2에서 정리 예정)

### Supabase 클라이언트 기반 구축 (Phase 1)
- 패키지 설치: @supabase/supabase-js ^2.106.2, expo-secure-store ~56.0.4, expo-web-browser ~56.0.5
- lib/supabase.ts 신규 — createClient + expo-secure-store 세션 어댑터
  (AsyncStorage 미사용, web은 Platform 가드, detectSessionInUrl:false)
- lib/database.types.ts 신규 — DATA_MODEL.md 기준 profiles/items/outfits 타입
- types/env.d.ts 신규 — EXPO_PUBLIC_* 환경변수 타입 선언 (@types/node 미도입)
- .env.local / .env.example 신규 — Supabase URL/anon key placeholder (실제 키는 사용자 입력)
- .gitignore 신규 — .env.local 커밋 제외

### 검증
- npx tsc --noEmit → 에러 없음

### 다음 단계
- 사용자: Supabase 프로젝트 생성 후 .env.local에 URL/anon key 입력
- Phase 2: authStore(Zustand) + 로그인/회원가입 화면, AsyncStorage → Supabase/SecureStore 정리

### ESLint / Prettier 설정 (Phase 1)
- devDeps: eslint ^9.39.4, eslint-config-expo ^56.0.4, prettier ^3.8.3, eslint-config-prettier ^10.1.8
- eslint.config.js 신규 — Expo flat config + prettier 충돌 규칙 비활성화
- .prettierrc 신규 — 기존 코드 스타일 반영(semi:false, singleQuote, trailingComma:es5, printWidth:100)
- .prettierignore 신규 — 코드만 대상(node_modules/assets/문서 제외)
- package.json scripts: lint / format / format:check 추가
- 신규 파일(lib·types·config) 모두 lint·prettier 통과

### 검증
- npx eslint . → 설정 정상 동작 (기존 코드에 1 error + 8 warning 검출, 이번 범위 밖이라 미수정)
- npx prettier --check → 코드만 검사(12개 기존 파일 미포맷, 별도 작업)
- npx tsc --noEmit → 에러 없음

### 알려진 후속 작업
- `npm run format` 으로 기존 코드 12파일 일괄 포매팅 (원할 때)
- components/DonutChart.tsx — react 렌더 후 변수 재할당 ESLint error (Phase 4 정리 시 수정)

### 에셋 구조·메타데이터 준비 (Phase 3 — 코드/구조 부분)
- 한계 명시: 픽셀 아트 PNG는 직접 생성 불가 → 주변 코드/구조만 정비 (사용자 승인)
- assets/avatar/{top,bottom,shoes,bag,accessory}/ 디렉토리 + .gitkeep 생성
- assets/avatar/README.md 신규 — 규격·네이밍·제작 체크리스트(33종 + base)
- constants/items.ts 신규 — 카탈로그 메타데이터 33종 (top10/bottom8/shoes6/bag5/accessory4)
  - 타입: Category, StyleTag(DATA_MODEL 기준), CatalogItem
  - imagePath는 문자열 경로(require 아님) → PNG 미제작 상태에서도 빌드 안전
  - RENDER_ORDER, CATEGORY_LABELS, getItemsByCategory/getItemById 헬퍼
- 미완료(불가): 상의/하의/신발/가방/액세서리 PNG 실제 제작 — 디자이너/이미지 툴 영역

### 검증
- 카테고리 카운트 10/8/6/5/4 = 33 확인
- npx tsc --noEmit → 에러 없음 / npx eslint constants/items.ts → 통과 / prettier 정합

### 발견한 충돌 (사용자 결정 필요)
- 문서(PRD/ASSET_PLAN/DATA_MODEL)에는 'hair' 카테고리 없음 →
  items.ts는 문서 기준 5종으로 작성
- 그러나 기존 UI(constants/mockItems.ts, app/(tabs)/create.tsx)에는 'hair' 존재
- 선택지: (A) 문서에 hair 추가 후 에셋 계획 확장 / (B) UI에서 hair 제거
- 현재 mockItems.ts는 UI가 사용 중이라 그대로 두고 병존 — Phase 4 수렴 시 정리

### F-01 검증 완료 기록 (2026-11-10)
- GitHub Actions 42780281186: Static · Core flow · Habit proxy, Spring Boot · Java 21 모두 success (a3bdc57).
- 로컬 Maven verify, 실제 HTTP 통합 테스트 1개 및 패키징 jar GET /api/health HTTP 200 확인. plan.md F-01 체크, PR #186 통합·배포는 별도.
