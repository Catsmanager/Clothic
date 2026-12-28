# Clothic

Expo 앱과 Spring Boot 마이그레이션 서버를 한 저장소에서 관리한다. 작업 전 [plan.md](plan.md)를 먼저 확인한다.

```text
frontend/   Expo·React Native 앱, 앱 설정·테스트·에셋
backend/    Java 25·Spring Boot 서버, Maven·서버 테스트
supabase/   기존 데이터베이스 마이그레이션·Edge Function
docs/      설계·기능·운영·학습 문서
HARNESS/    공통 검증 규칙·fixture·평가기준
.github/    공통 CI·앱 릴리스 workflow
.codex/     저장소 스킬
plan.md     기능별 작업·완료 상태
```

## 앱 실행

```bash
cd frontend
npm ci
npm start
```

앱 환경변수는 `frontend/.env.example`을 참고해 `frontend/.env.local`에 설정한다. 기본 앱은 Supabase Auth·데이터베이스를 사용하며, 선택적으로 `EXPO_PUBLIC_CLOTHIC_API_URL`로 Spring Boot 서버 API를, `EXPO_PUBLIC_AUTH_MODE=server`로 자체 이메일 인증을 연결할 수 있다.

## 서버 실행

```bash
cd backend
./mvnw spring-boot:run
```

상태 확인·내 옷·코디·프로필·알림 API(F-01~F-18)와 서버 소유 스키마(Flyway)·자체 이메일 가입/확인/로그인/비밀번호 재설정(S-01~S-04, S-10)이 로컬·테스트 기준으로 구현되어 있다. Apple·Kakao 서버 로그인(S-05·S-06), 운영 배포(R-02), 자체 DB 운영(S-07)은 후속 작업이다. 자세한 실행 방법은 [서버 안내](backend/README.md)를 참고한다.

## 검증

루트에서 앱은 `npm --prefix frontend run check`, 서버는 `backend/`에서 `./mvnw --batch-mode verify`로 확인한다. 전체 문서는 [docs/README.md](docs/README.md), 브랜치·버전·배포는 [운영 가이드](docs/operations/CICD.md)를 따른다.
