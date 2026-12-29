# Clothic 실행 계획

이 파일을 매 작업의 첫 확인 대상으로 사용한다. 상세 학습·설계 설명은 [마이그레이션 참고 문서](docs/migration/SPRING_BOOT_MIGRATION_PLAN.md), 개발·릴리스 절차는 [운영 가이드](docs/operations/CICD.md)를 참고한다.

## 작업·완료 규칙

1. 작업 시작 시 이 파일에서 사용자 요청에 해당하는 기능, 선행 조건, 완료 기준을 확인한다.
2. 한 작업 브랜치는 아래 기능 한 가지를 완료한다. 구현·검증에 필요한 코드·테스트·문서·CI 수정은 같은 단위에 포함한다.
3. 작업할 기능의 GitHub 이슈와 원격 브랜치를 먼저 확인한 뒤 파일을 수정한다.
4. 기능 구현과 명시한 검증이 끝난 항목만 `[x]`로 바꾼다. 계획 작성·코드 생성·커밋·PR 생성만으로 체크하지 않는다.
5. 미완료·실패·외부 설정 대기는 `[ ]`로 유지하고 아래 실행 기록에 이유를 적는다. 새로 발견한 기능은 미완료 항목으로 추가한다.
6. 완료 체크와 함께 검증 명령·결과·근거 파일·PR을 기록한다. 병합 여부와 운영 배포 여부는 별도로 표시한다.
7. TODO에는 중복된 기능별 체크리스트를 만들지 않고 이 파일로 연결한다. 이 파일은 지속 갱신하며 작업마다 새 계획 파일을 만들지 않는다.

## 범위와 전제

- 2026-11-13 사용자 결정: 최종 목표는 Supabase에서 독립해 로그인과 데이터 저장을 직접 만든 서버에서 처리하는 것이다. 기존 가입자·데이터는 옮기지 않고 새로 시작한다. 근거: [ADR-004](docs/architecture/ADR.md#adr-004-supabase에서-독립해-로그인과-데이터-저장을-직접-운영한다). 독립 전환(S 항목)이 끝나기 전까지 현재 구현은 기존 Supabase Auth와 PostgreSQL을 사용한다.
- 현재 main의 카탈로그/소유 아이템 분리 구현을 보존한다. 기존 상세 문서의 73c9863 분석은 과거 기준이므로 API 연결 전 현재 타입·동작과 대조한다.
- 현재 `main`은 준비(P-01~P-09)·기능 전환(F-01~F-18)·자체 DB 스키마 및 이메일 인증(S-01~S-04, S-10)·보호/런타임/CORS(R-01, J-01, B-03)까지 코드·테스트 기준으로 완료되었으며 모두 아직 미배포 상태다. 남은 소셜 서버 로그인·자체 DB 운영·Supabase 제거·배포·기존 버그(S-05~S-09, R-02~R-04, B-01~B-02)는 아래 선행 조건에 따라 진행한다.
- F-05/F-06은 실제 Supabase 토큰·개발 DB와 연결한 store 조회·추가 실행 및 기존 조회 비교까지 확인했다. 운영 서버 배포와 실기기 전체 회귀는 R-02/R-04에서 별도로 확인한다.

## 준비 작업

- [x] **P-01 마이그레이션 학습·범위 계획** — 기존 흐름과 단계별 검증 기준을 문서화. 근거: [PR #176](https://github.com/Catsmanager/Clothic/pull/176).
- [x] **P-02 문서 탐색 구조** — 문서 주제별 분리와 링크 검증. 근거: [PR #179](https://github.com/Catsmanager/Clothic/pull/179).
- [x] **P-03 최소 작업별 원격 브랜치 규칙** — 작업 브랜치·원격 ref 확인 후 편집하도록 지침과 스킬 연결. 근거: [PR #180](https://github.com/Catsmanager/Clothic/pull/180).
- [x] **P-04 버전 지정 앱 릴리스 흐름** — 모든 PR CI와 버전·커밋·빌드 ID 검사 적용. 근거: [PR #182](https://github.com/Catsmanager/Clothic/pull/182). 실제 TestFlight 성공은 R-03에서 확인.

- [x] **P-05 frontend/backend 디렉터리 분리** — Expo 소스·설정·로컬 실행 환경을 frontend/로 옮기고 서버는 backend/에 둔다. CI·EAS·Vercel 경로와 현재 문서·스킬을 갱신한다. 앱 전체 검사·웹 export, 서버 Maven verify, 파일 보존·workflow·문서 링크 검사와 GitHub CI 통과로 완료한다. 선행: F-01. 운영 배포는 별도다. 추적: [#187](https://github.com/Catsmanager/Clothic/issues/187).
- [x] **P-06 legacy 평가기·flow 스크립트 분리** — v1~v5 evaluator manifest를 `HARNESS/legacy/`, v1~v3 user-flow 스크립트를 `frontend/scripts/legacy/`로 옮기고 현역 v6·v4 파일은 그대로 둔다. 참조 문서·state.json을 새 경로로 갱신하고 `npm run check` 통과로 완료한다. 추적: [#189](https://github.com/Catsmanager/Clothic/issues/189).
- [x] **P-07 홈 전용 컴포넌트 폴더 정리** — 홈 화면 전용 컴포넌트 6개를 `frontend/components/home/`, SaveOutfitSheet를 `save-outfit/`으로 옮기고 import를 갱신한다. AvatarCard는 v4 flow 검사 의존으로 제외한다. `npm run check`·웹 export 통과로 완료한다. 추적: [#190](https://github.com/Catsmanager/Clothic/issues/190).
- [x] **P-08 루트 문서 정리** — USER_ACTION_ITEMS.md를 `docs/operations/`로 옮기고 참조를 갱신하며 `.gitignore`에 `.vscode/`를 추가한다. 문서 링크 확인으로 완료한다. 추적: [#191](https://github.com/Catsmanager/Clothic/issues/191).
- [x] **P-09 PR 자동 병합 규칙** — 작업 완료 흐름을 PR 생성 → CI 통과 확인 → main 병합까지로 확장하고 CLAUDE.md·AGENTS.md·작업 스킬에 조건을 적는다. 문서 변경만이며 새 규칙으로 해당 PR을 병합해 완료한다. 추적: [#197](https://github.com/Catsmanager/Clothic/issues/197).
- [x] **P-10 로컬 포맷 검사 복구·문서 현황 동기화** — 로컬 미추적 `.github/modernize/`로 인한 Prettier 실패를 `.prettierignore`로 해소하고, `README.md`·`docs/architecture/ARCHITECTURE.md`·`backend/README.md`·`plan.md`·`CLAUDE.md`·`frontend/.env.example`의 현황 서술을 최신 `main` 기준으로 맞춘다. 로컬 `npm --prefix frontend run check` 통과·상대 링크 검증·CI 통과로 완료한다. 추적: [#258](https://github.com/Catsmanager/Clothic/issues/258).
- [x] **P-11 프론트엔드 Expo SDK 57 정렬·Hermes V1 회귀 해소·비파괴 보안 패치** — `expo-doctor`가 경고한 Expo SDK 56(RN 0.85.3)의 Hermes V1 메모리 회귀를 해소하기 위해 Expo SDK 57(`expo ~57.0.34`, `react-native 0.86.3`, `expo-*` SDK 57, `eslint-config-expo ~57.0.2`)로 정렬하고 `react-native-reanimated@4.5.1`·`react-native-worklets@0.10.1` `overrides`를 추가해 `npm audit fix` 충돌을 해소했다. `react@19.2.3`·`eslint@9`·`typescript@6`·`prettier@3.8.3`은 유지했다. 취약점 36건(Critical 2)→10건(Critical 0). 실기기·EAS 네이티브 빌드는 R-03/R-04에서 별도 확인한다. 추적: [#260](https://github.com/Catsmanager/Clothic/issues/260).
- [x] **P-12 백엔드 Spring Boot 4.2.1 및 테스트 의존성 업데이트** — `spring-boot-starter-parent`를 `4.1.2`→`4.2.1`, `embedded-postgres`를 `2.2.2`→`2.2.3`, `embedded-postgres-binaries`를 `17.11.0`→`17.12.0`, `greenmail`을 `2.1.3`→`2.1.19`로 올리고 `backend/README.md` 버전 표기를 맞췄다. Java 25 `clean verify`(두 스키마 각 144 테스트) 및 패키징 JAR HTTP `200 {"status":"ok"}` 통과. 추적: [#262](https://github.com/Catsmanager/Clothic/issues/262).
- [x] **P-13 GitHub Actions Node.js 24 LTS 업그레이드·배포 역할 초안 보정** — EOL이 지난 Node.js 20을 `.github/workflows/ci.yml`과 `.github/workflows/eas-build.yml`(3곳)에서 Node.js 24 LTS로 올리고 필수 검사 작업 이름은 유지했다. `docs/operations/CICD.md`의 배포용 역할 SQL 초안에 F-13/F-14 프로필 UPDATE 권한을 보정했다(미실행 초안). 추적: [#264](https://github.com/Catsmanager/Clothic/issues/264).

## 첫 옷 목록 전환

- [x] **F-01 서버 기동·상태 확인** — Java 21·Spring Boot 프로젝트가 Maven Wrapper로 실행되고, 실제 HTTP `GET /api/health`가 `200 {"status":"ok"}`를 반환한다. 서버 통합 테스트와 서버 CI가 통과한다. 인증·DB·앱 연결은 포함하지 않는다. 선행: P-01~04.
- [x] **F-02 로그인 사용자 검증** — Supabase 사용자 토큰을 서버에서 검증하고 신뢰할 수 있는 사용자 ID를 얻는다. 토큰 누락·변조·만료·잘못된 발급자·대상은 조회 전 `401`로 거부한다. 실제 프로젝트의 서명 방식도 확인한다. 선행: F-01.
- [x] **F-03 본인 아이템 데이터 조회** — 격리된 PostgreSQL에서 현재 items 스키마를 매핑하고 인증된 사용자 조건으로 조회한다. A·B 계정 격리, 빈 결과, catalog_item_id·날짜·배열 매핑과 접속 역할/RLS 동작을 검증한다. 선행: F-02.
- [x] **F-04 내 옷 목록 API** — `GET /api/items`의 응답 계약을 현재 UserItem과 대조해 확정하고, 정렬·빈 목록·허용 분류·오류 응답을 검증한다. 요청의 사용자 ID로 대상을 바꿀 수 없어야 한다. 선행: F-03.
- [x] **F-05 앱의 내 옷 조회 전환** — fetchItems가 토큰과 함께 새 API를 호출한다. 기존 카탈로그 해석·로딩·오류·재시도·계정 전환 및 늦은 응답 차단을 유지하고 기존 조회 결과와 비교한다. 선행: F-04.
- [x] **F-06 기본 옷을 내 옷장에 추가** — 사용자 확인으로 템플릿을 소유 아이템에 등록하는 서버 경로를 구현한다. 같은 사용자·템플릿 중복 방지와 기존 정적 ID/사용자 ID 호환을 검증하고 해당 앱 쓰기 경로를 연결한다. 선행: F-05.

## 나머지 기능 전환

각 항목은 해당 서버 경로와 앱 호출 경로를 연결하고, 본인 데이터 접근·실패 조건까지 검증한 뒤 완료 처리한다. 구현을 시작할 때 실제 기존 함수와 응답 계약을 다시 확인한다.

- [x] **F-07 코디 목록 조회** — 본인의 코디 목록과 정렬·빈 결과가 기존 동작과 일치한다. 선행: F-05.
- [x] **F-08 코디 상세 조회** — 본인 코디만 상세 조회하고 다른 계정·없는 ID의 처리가 명확하다. 선행: F-07.
- [x] **F-09 코디 저장** — 날짜·착장 아이템·색상·기분·메모를 본인 기록으로 저장하고 재조회한다. 유효성 검사와 중복 제출을 확인한다. 선행: F-06, F-08.
- [x] **F-10 코디 수정** — 기존 코디 필드 변경이 본인 데이터에만 적용되고 실패 시 앱 상태가 복구된다. 선행: F-09.
- [x] **F-11 즐겨찾기 변경** — 본인 코디의 즐겨찾기를 바꾸고 빠른 연속 입력·저장 실패·재조회 결과를 검증한다. 선행: F-08. 로컬 서버(두 스키마)·앱 검사로 확인했다. 실제 Supabase 개발 역할 권한 추가와 실연동 검사는 하지 않았다. 추적: [#222](https://github.com/Catsmanager/Clothic/issues/222).
- [x] **F-12 코디 삭제** — 본인 코디만 삭제하고 실패·재조회·연관 화면 갱신을 검증한다. 저장 재시도와 삭제의 경합으로 기록이 되살아나지 않는지도 확인한다. 선행: F-08. 로컬 서버(두 스키마)·앱 검사로 확인했다. 경합은 앱이 삭제한 저장 요청 ID의 재전송을 막는 방식이며 앱 재시작 후 재전송은 범위 밖이다. 실제 Supabase 개발 역할 권한·실연동은 하지 않았다. 추적: [#236](https://github.com/Catsmanager/Clothic/issues/236).
- [x] **F-13 프로필 조회·변경** — 본인 프로필만 조회·수정하고 재로그인 후에도 복원된다. 선행: F-02.
- [x] **F-14 알림 설정 변경** — 본인 알림 설정 조회·변경이 재로그인 후에도 유지되고 실패 시 복구된다. 선행: F-13. 서버 코드 변경 없이 앱을 F-13 API에 연결했고 store 검사(가짜 서버)로 확인했다. 실제 화면·실기기·실연동은 하지 않았다. 추적: [#238](https://github.com/Catsmanager/Clothic/issues/238).
- [x] **F-15 알림 목록 조회** — 본인 알림만 읽고 정렬·빈 결과·조회 실패를 구분한다. 선행: F-02. 로컬 서버(두 스키마)·앱 store 검사로 확인했다. 실제 화면·실연동은 하지 않았다. 추적: [#240](https://github.com/Catsmanager/Clothic/issues/240).
- [x] **F-16 알림 읽음 처리** — 개별·전체 읽음 처리가 본인 알림에만 적용되며 실패 시 상태가 복원된다. 선행: F-15. 로컬 서버(두 스키마)·앱 store 검사로 확인했다. 실제 화면·실연동은 하지 않았다. 추적: [#242](https://github.com/Catsmanager/Clothic/issues/242).
- [x] **F-17 알림 삭제** — 본인 알림만 삭제하고 목록·미읽음 상태를 갱신한다. 선행: F-15. 로컬 서버(두 스키마)·앱 store 검사로 확인했다. 실제 화면·실연동은 하지 않았다. 추적: [#244](https://github.com/Catsmanager/Clothic/issues/244).
- [x] **F-18 계정 삭제** — 본인 재인증·데이터 정리·세션 종료를 기존 계약과 대조한다. 격리된 테스트 계정에서 성공·실패·다른 사용자 보존을 검증한 뒤 운영 적용을 판단한다. 선행: F-06~17. 2026-12-01 사용자 결정: 자체 로그인(S-02)용 `DELETE /api/account`로 만들고 재인증은 기존처럼 유효한 접근 토큰으로 대신한다. 운영 적용 판단: Supabase 로그인 동안은 기존 `delete-account` 함수를 유지하고, 앱 연결은 S-03에서 한다. 추적: [#246](https://github.com/Catsmanager/Clothic/issues/246).

## Supabase 독립 전환

[ADR-004](docs/architecture/ADR.md#adr-004-supabase에서-독립해-로그인과-데이터-저장을-직접-운영한다)의 실행 항목이다. 각 항목은 착수할 때 현재 앱 동작(`frontend/stores/authStore.ts` 등)과 대조해 범위를 다시 확인한다. 새 의존성·외부 서비스가 필요한 선택은 착수 전에 제안하고 승인받는다.

- [x] **S-01 서버 소유 DB 스키마** — 사용자·프로필·아이템·코디·알림 테이블을 Supabase의 `auth.users`·`auth.uid()`·RLS에 의존하지 않는 스키마로 정의하고 Flyway 이력(`backend/src/main/resources/db/migration`)으로 관리한다. 빈 PostgreSQL 적용과 서버 테스트 전체의 자체 스키마 통과를 확인했다. 기본은 비활성이며 실제 서버 DB 적용은 S-07이다. 추적: [#231](https://github.com/Catsmanager/Clothic/issues/231).
- [x] **S-02 이메일 회원가입·로그인·토큰** — 서버가 비밀번호를 BCrypt 해시로 저장하고 접근 토큰(15분)·갱신 토큰(30일, 회전)을 발급·갱신·폐기한다. 자체 인증 설정에서는 서버가 발급한 토큰만 받는다. 잘못된 자격·만료·폐기·재사용·중복/동시 가입·사용자 격리를 서버 테스트로 확인했다. 이메일 소유 확인은 S-04, 시도 횟수 제한은 R-02에서 다룬다. 선행: S-01. 추적: [#233](https://github.com/Catsmanager/Clothic/issues/233).
- [x] **S-03 앱의 이메일 인증 전환** — 가입·로그인·세션 복원·토큰 갱신·로그아웃·계정 전환·계정 삭제(F-18의 `DELETE /api/account`)가 서버 인증으로 동작하고 세션은 expo-secure-store에 둔다. 만료·오프라인·서버 오류에서 로딩이 끝나고 이전 사용자 데이터가 보이지 않아야 한다. 선행: S-02. 2026-12-01 사용자 승인 설계: `EXPO_PUBLIC_AUTH_MODE=server`일 때만 사용(기본 Supabase 유지). 단위 검사와 로컬 서버·임시 DB·웹 번들의 실제 브라우저 흐름으로 확인했다. 기기의 secure-store 복원은 단위 검사로만 확인했고 실기기 확인은 R-04다. 추적: [#248](https://github.com/Catsmanager/Clothic/issues/248).
- [x] **S-04 비밀번호 재설정·변경** — 현재 앱이 제공하는 재설정 메일과 비밀번호 변경을 서버로 옮긴다. 메일 발송 수단(외부 서비스·비용)을 먼저 결정한다. 선행: S-02. 2026-12-11 사용자 결정: 발송은 Gmail SMTP(서버는 표준 SMTP), 메일의 6자리 코드를 앱에 입력하는 방식. 서버 테스트(두 스키마, 테스트용 SMTP 서버)와 로컬 서버·임시 DB·SMTP 수신기·서버 모드 웹 번들의 실제 브라우저 흐름으로 확인했다. 실제 Gmail 발송은 운영 환경변수 설정 후 R-02 ⑦에서 확인한다. 추적: [#252](https://github.com/Catsmanager/Clothic/issues/252).
- [ ] **S-05 Apple 로그인** — 서버가 Apple ID 토큰을 검증해 계정을 만들거나 연결한다. 실기기에서 확인한다. 선행: S-02.
- [ ] **S-06 Kakao 로그인** — 서버가 Kakao 인증 결과를 검증해 계정을 만들거나 연결한다. 출시 포함 여부는 기존 제품 결정 항목을 따른다. 선행: S-02.
- [ ] **S-07 운영 PostgreSQL 직접 운영** — 배포 서버에 PostgreSQL을 설치하고 외부에 공개하지 않은 채 서버와 연결한다. 전용 접속 계정, 자동 백업, 실제 복원 연습, 재부팅 후 복구를 검증한다. 선행: R-02, S-01.
- [ ] **S-08 앱의 Supabase 직접 호출 제거** — 앱에 남은 Supabase 호출과 직접 조회 경로, 관련 환경변수·의존성을 제거하고 "Supabase 사용" 지침을 CLAUDE.md·AGENTS.md 양쪽에서 갱신한다. 선행: F-11~F-18, S-03~S-06, S-10.
- [ ] **S-09 Supabase 종료와 기존 가입자 처리** — 기존 가입자 데이터의 삭제 방법·고지와 개인정보 처리방침 갱신을 정하고, 새 앱 버전 공개를 확인한 뒤 프로젝트를 종료한다. 삭제·종료는 되돌릴 수 없으므로 사용자가 직접 실행한다. 선행: S-07, S-08, R-03.
- [x] **S-10 가입 시 이메일 소유 확인** — Supabase 모드는 가입 확인 메일을 보내지만 서버 가입(S-02)은 바로 로그인되어 남의 이메일로 가입할 수 있었다. 2026-12-11 S-04 작업 중 발견. 선행: S-04. 2026-12-11 사용자 결정: 가입하면 S-04와 같은 6자리 코드를 메일로 보내고 코드를 확인해야 로그인된다(확인 전 로그인 불가). 서버 테스트(두 스키마, 테스트용 SMTP 서버)와 로컬 서버·임시 DB·SMTP 수신기·서버 모드 웹 번들의 실제 브라우저 흐름으로 확인했다. 실제 Gmail 발송은 R-02 ⑦. 추적: [#254](https://github.com/Catsmanager/Clothic/issues/254).

## 운영 전환과 기존 문제

- [x] **R-01 main 병합 보호** — 사용자 운영 방식에 맞는 PR·필수 검사 규칙을 실제 설정하고 강제 여부를 확인한다. 2026-12-13 사용자 선택: PR 필수(승인 0, 1인 개발), 앱·서버 CI 두 검사 필수, 관리자에게도 적용, 강제 push·삭제 금지. main 직접 push 거부와 검사 대기 중 병합 거부를 실제로 확인했다. 관리자 우회(`--admin`) 거부는 설정 조회로만 확인했다. 추적: [#256](https://github.com/Catsmanager/Clothic/issues/256).
- [ ] **R-02 서버 배포·복귀** — AWS Lightsail 서울의 Linux/Unix 공개 IPv4·1GB 가상 서버를 첫 검증 대상으로 선택했다. 이 첫 배포 단계의 서버는 기존 Supabase Auth·DB에 연결하며 독립 전환은 S 항목에서 진행한다. API 주소는 보유 도메인의 하위 주소(제안: `clothic-api.jinhyunji.kr`)를 사용한다. 별도 서버 버전과 환경변수·HTTPS·상태 확인·오류 관측·복귀 절차를 구성하고 배포 환경에서 검증한다. 현재는 계정 접속·HTTPS 주소 확인과 실제 배포/복귀 검증이 남아 있다. 배포 실행 전 확인할 조건: ① 배포 서버 런타임을 main과 같은 Java 25로 설치·확인 ② Supabase 프로젝트가 정지 상태가 아닌지 배포 직전 확인(정지 원인은 장기간 미사용 자동 정지로 확인) ③ 개발 역할과 분리한 배포용 DB 역할을 검토한 SQL로 만들고 권한을 조회로 확인 ④ 하위 주소의 DNS 등록과 인증서 발급 ⑤ 서버 장애 시 앱 복귀 기준 결정 ⑥ 가입·로그인·비밀번호 재설정(S-04)·이메일 확인(S-10) 경로의 요청 횟수 제한을 프록시에 적용 ⑦ 자체 인증으로 운영할 때 Gmail 앱 비밀번호 등 메일 환경변수 설정과 실제 발송 확인. 선행: F-04. 준비 추적: [#223](https://github.com/Catsmanager/Clothic/issues/223)·[#225](https://github.com/Catsmanager/Clothic/issues/225), [선행 조건](docs/operations/CICD.md#배포-실행-전-선행-조건), [결정 근거](docs/architecture/ADR.md#adr-003-spring-boot-첫-배포-대상은-aws-lightsail-서울)·[배포 절차](docs/operations/CICD.md#9-aws-lightsail-첫-배포-준비-r-02).
- [x] **J-01 Java 25 런타임 업그레이드** — backend의 컴파일 대상·서버 CI·현재 실행/배포 문서를 Java 25로 올렸다. 최신 main 기준 Java 21 baseline과 Java 25에서 서버 테스트 77개가 모두 통과했고 GitHub 서버 CI도 Java 25로 실행한다. 과거 Java 21 검증 기록은 이력으로 둔다. 배포 서버의 런타임 설치·확인은 R-02에서 한다. 추적: [#227](https://github.com/Catsmanager/Clothic/issues/227).
- [ ] **R-03 앱 릴리스 검증** — app-store 승인/태그 정책, 지정 버전 빌드와 TestFlight 처리, 실제 공개 버전 대조를 확인한다. 코드·설정 작성만으로 체크하지 않는다.
- [ ] **R-04 전체 사용자 흐름 회귀** — 가입·로그인·옷장·코디·캘린더·통계·접근성·계정 전환을 실기기에서 확인하고 전환 전후 데이터 보존을 검증한다. 선행: 필요한 F 항목과 R-02.
- [ ] **B-01 공개 정책 문서 복구** — 원문과 공개 주소를 대조하고 비로그인·모바일에서 본문을 확인한다. 추적: [#168](https://github.com/Catsmanager/Clothic/issues/168).
- [ ] **B-02 앱 진입 무한 로딩 복구** — 발생 환경에서 재현·원인 수정 후 정상 세션·만료·오프라인·서버 오류 모두 로딩이 종료되는지 검증한다. 추적: [#174](https://github.com/Catsmanager/Clothic/issues/174).
- [x] **B-03 웹 DELETE 요청 CORS 허용** — 서버 CORS 허용 메서드에 DELETE가 없어 웹에서 코디·알림·계정 삭제의 사전 요청이 403으로 막혔다. DELETE를 허용하고 사전 요청 검사를 GET·POST·PATCH·DELETE로 넓힌다. 기기 앱은 영향 없음. 추적: [#249](https://github.com/Catsmanager/Clothic/issues/249).

## 실행 기록

| 기능 | 구현·검증 | GitHub 통합 | 운영 배포 |
| --- | --- | --- | --- |
| P-01 | 계획 문서 확인 | #176 병합 | 해당 없음 |
| P-02 | 문서 이동·링크 검사 | #179 병합 | 해당 없음 |
| P-03 | 기존 작업 스킬 검증 | #180 병합 | 해당 없음 |
| P-04 | 로컬 검사·기존 PR CI 통과 | #182 병합 | 실제 앱 빌드·제출 미검증 |
| P-05 | 로컬 앱 전체 검사·핵심 테스트 28개·하네스 6개, 웹 export, Maven verify, 파일 보존·문서 링크 75개·workflow·스킬 검사 통과; GitHub CI 42781302107 앱·서버 통과(6d7b78d) | [PR #188](https://github.com/Catsmanager/Clothic/pull/188) (검증 완료, 통합 상태는 PR 참조) | 미배포 |
| P-06 | legacy 파일 이동 후 `npm run check` 통과(핵심 28개·소유 계약 8/8·하네스 6개), legacy v3 스크립트 단독 실행 확인(FLOW_SCORE 11/12), 현역 v6 manifest fixtureFiles 불변 | [PR #192](https://github.com/Catsmanager/Clothic/pull/192) 병합(76350f6) | 해당 없음 |
| P-07 | 컴포넌트 7개 이동 후 `npm run check` 통과(typecheck·lint·format·핵심 28개·소유 계약 8/8·하네스 6개), 웹 export 성공 | [PR #193](https://github.com/Catsmanager/Clothic/pull/193) 병합(f3991f2) | 해당 없음 |
| P-08 | 파일 이동·참조 2곳 갱신, 로컬 문서 링크 검사 통과, `git check-ignore .vscode` 확인. 코드 변경 없음 | [PR #194](https://github.com/Catsmanager/Clothic/pull/194) 병합(bc9c347) | 해당 없음 |
| P-09 | 규칙 문서 3개 갱신, 코드 변경 없음 | [PR #198](https://github.com/Catsmanager/Clothic/pull/198) | 해당 없음 |
| P-10 | `.prettierignore`에 `.github/modernize/` 제외 추가 및 문서 6종 현황 동기화. `EXPO_NO_TELEMETRY=1 npm --prefix frontend run check` 전체 통과(typecheck·lint·format·avatar·핵심 168/168·흐름 8/8·하네스 6/6), 버전 검사 `1.1.1`, 상대 링크 28개 중 깨진 링크 0건, `git diff --check` 통과. 구버전 PR #196·이슈 #195 종료 | [PR #259](https://github.com/Catsmanager/Clothic/pull/259) 병합(e6222c5) | 해당 없음 |
| P-11 | Expo SDK 57(`expo ~57.0.34`, `react-native 0.86.3`, `eslint-config-expo ~57.0.2`) 정렬, `overrides`(`react-native-reanimated: 4.5.1`, `react-native-worklets: 0.10.1`), 비파괴 `npm audit fix` 및 `package-lock.json` 재생성(`prettier 3.8.3` 유지). `npm ci` 성공, `verify:environment` 21/21 통과(Hermes V1 회귀 해소), `check` 전체 통과(핵심 168/168·흐름 8/8·하네스 6/6), `vercel-build` 성공, 버전 `1.1.1`. `npm audit` 36건(Critical 2·High 18·Moderate 16)→10건(Critical 0·High 5·Moderate 5). 실기기·EAS 빌드는 미확인 | [PR #261](https://github.com/Catsmanager/Clothic/pull/261) 병합(53c0b0f) | 미배포 |
| P-12 | `spring-boot-starter-parent` `4.1.2`→`4.2.1`, `embedded-postgres` `2.2.2`→`2.2.3`, `embedded-postgres-binaries` `17.11.0`→`17.12.0`, `greenmail` `2.1.3`→`2.1.19` 및 `backend/README.md` 버전 표기 동기화. Java 25 `clean verify`: 전환 전 스키마 144(113 통과·31 건너뜀·실패 0), 자체 스키마 144(143 통과·1 건너뜀·실패 0), 패키징 JAR `GET /api/health` → `200 {"status":"ok"}` 확인 | [PR #263](https://github.com/Catsmanager/Clothic/pull/263) 병합(68db4e9) | 미배포 |
| P-13 | `.github/workflows/ci.yml`(1곳)·`eas-build.yml`(3곳) `node-version` `20`→`24`(필수 검사 이름 유지), `docs/operations/CICD.md` 프로필 변경 문구 갱신 및 `profiles` UPDATE 권한 SQL 초안 추가(미실행). `EXPO_NO_TELEMETRY=1 npm --prefix frontend run check` 전체 통과(핵심 168/168·흐름 8/8·하네스 6/6), 버전 `1.1.1`, `git diff --check` 통과 | 이슈 [#264](https://github.com/Catsmanager/Clothic/issues/264) | 해당 없음 |
| R-02 준비 | 사용자 AWS 선택을 반영해 Lightsail 서울·1GB와 기존 Supabase 유지, 비용 경계·환경변수·HTTPS·관측·버전 복귀 검증 절차를 문서화. 코드 변경 없음. 실제 계정 접속·배포·복귀는 미검증이므로 미완료 유지 | 이슈 [#223](https://github.com/Catsmanager/Clothic/issues/223) | 미배포 |
| R-01 | GitHub 브랜치 보호 적용(API로 PUT 후 재조회: 필수 검사 2개·GitHub Actions 앱 ID 15368, enforce_admins true, 필요 승인 0, 강제 push·삭제 금지, strict false). 실제 확인: main 직접 push → `GH006 Protected branch update failed`(Changes must be made through a pull request, 2 of 2 required status checks are expected) 거부, PR #257 검사 대기 중 `gh pr merge` → base branch policy로 거부. main은 f016509 그대로. 관리자 우회 시도는 하지 않았다(설정값으로만 확인). 문서만 변경, 코드 변경 없음 | 이슈 [#256](https://github.com/Catsmanager/Clothic/issues/256) | 해당 없음(GitHub 설정은 즉시 적용) |
| S-10 | 사용자 결정(코드 확인 후 로그인). 가입 202(토큰 없음)·`POST /api/auth/verify-email/confirm·request`, 미확인 로그인 403(비밀번호 일치 시에만), 미확인 재가입은 비밀번호 교체·새 코드, 재설정 성공도 확인 처리. Flyway V4(`users.email_verified_at`, `password_reset_codes`→`email_codes`+용도). 앱: 가입·미확인 로그인 → `verify-email` 화면 → 로그인. Java 25 `clean verify`: 전환 전 스키마 144개 중 113 통과·31 건너뜀, 자체 스키마 143 통과·1 건너뜀(신규 8개: 가입 확인 7·미확인 계정 재설정 1, 기존 자체 인증 테스트는 실제 확인 흐름으로 계정 생성). 미확인 로그인 허용·비밀번호 확인 전 코드 소모·미확인 재가입 비밀번호 유지 변형은 각각 테스트 실패 확인 후 복구. 앱 핵심 168개·흐름·하네스 통과, 확인 후 대기 정보 유지 변형 실패 확인. 실제 확인: 로컬 서버+임시 PostgreSQL+SMTP 수신기+서버 모드 웹 번들 Playwright 15/15. 실제 Gmail 발송·실기기 미확인 | 이슈 [#254](https://github.com/Catsmanager/Clothic/issues/254) | 미배포 |
| S-04 | 사용자 결정(Gmail SMTP·6자리 코드)으로 `POST /api/auth/password-reset/request·confirm`, Flyway V3 `password_reset_codes`(HMAC 해시·15분·5회·1회용·60초 재요청 제한), 성공 시 갱신 토큰 전체 폐기. 앱: 서버 모드 비밀번호 찾기 링크 복원, 코드·새 비밀번호 입력, 변경 후 새 비밀번호로 로그인. Java 25 `clean verify`: 전환 전 스키마 136개 중 113 통과·23 건너뜀, 자체 스키마 135 통과·1 건너뜀(신규 11개, GreenMail로 실제 SMTP 수신). 갱신 토큰 폐기 제거·시도 한도 제거 변형은 각각 테스트 실패 확인 후 복구. 앱 핵심 166개(신규 4)·흐름·하네스 통과, 로그인 유지 제거 변형 실패 확인. 실제 확인: 로컬 서버(자체 스키마·자체 인증)+임시 PostgreSQL+SMTP 수신기+서버 모드 웹 번들 Playwright 13/13. 실제 Gmail 발송·실기기 미확인 | 이슈 [#252](https://github.com/Catsmanager/Clothic/issues/252) | 미배포 |
| S-03 | 서버 로그인 모드(`EXPO_PUBLIC_AUTH_MODE=server`): `lib/serverAuth.ts`·`authSession.ts`·`serverSessionStorage.ts` 신규, authStore 서버 분기, store 4개 토큰 조회 교체, 로그인 화면의 미지원 버튼 숨김. 신규 검사 24개(serverAuth 14·authStore 서버 모드 10), 변형 3종(갱신 경합 방지·단일 갱신·계정 전환 비우기 제거) 모두 검사 실패 확인 후 복구. 앱 핵심 162개·흐름·하네스 통과, 웹 export 두 모드 성공. 실제 확인: 로컬 서버(자체 스키마·자체 인증)+임시 PostgreSQL+서버 모드 웹 번들에서 Playwright 16/16(가입·로그인·틀린 비밀번호·로그아웃·계정 전환·새로고침·계정 삭제·데이터 API 200)과 접근 토큰 65초 서버의 실제 갱신 1회 확인. 실기기 미확인 | 이슈 [#248](https://github.com/Catsmanager/Clothic/issues/248) | 미배포 |
| B-03 | CORS 허용 메서드에 DELETE 추가. 수정 전 `CorsIntegrationTest` DELETE 사전 요청 403 실패 → 수정 후 Java 25 `clean verify` 두 스키마 125개(112/124 통과, 13/1 건너뜀). 허용 출처·헤더·자격 증명 정책 불변 | 이슈 [#249](https://github.com/Catsmanager/Clothic/issues/249) | 미배포 |
| F-18 | 자체 로그인용 `DELETE /api/account`(사용자 결정). Java 25 `clean verify`: 전환 전 스키마 125개 중 112 통과·13 건너뜀(자체 로그인 전용 3개 포함), 자체 스키마 124 통과·1 건너뜀(신규 5개: 본인 계정·데이터 전체 삭제와 다른 사용자 보존, 로그인·갱신 실패와 같은 이메일 재가입, 토큰·사용자 지정 쿼리 거부, Supabase 설정에서 404·불변, DB 실패 500 비노출). 삭제 조건을 넓히면 2개 실패 확인 후 복구. 앱 코드 변경 없음(연결은 S-03) | 이슈 [#246](https://github.com/Catsmanager/Clothic/issues/246) | 미배포 |
| F-17 | `DELETE /api/notifications/{id}`와 앱 removeNotification 연결. Java 25 `clean verify`: 전환 전 스키마 120개 중 110 통과·10 건너뜀, 자체 스키마 119 통과·1 건너뜀(신규 5개). 사용자 조건을 빼면 타인 알림 보존 테스트 실패 확인 후 복구. store 검사 기존 코드 13/19 → 19/19, 앱 핵심 138개·흐름·하네스 통과. 실제 화면·실연동 미실행 | 이슈 [#244](https://github.com/Catsmanager/Clothic/issues/244) | 미배포 |
| F-16 | `POST /api/notifications/{id}/read`·`/read-all`과 앱 markRead/markAllRead 연결. Java 25 `clean verify`: 전환 전 스키마 115개 중 105 통과·10 건너뜀, 자체 스키마 114 통과·1 건너뜀(신규 5개). 사용자 조건을 빼면 2개 실패 확인 후 복구. store 검사 기존 코드 7/13 → 13/13, 앱 핵심 132개·흐름·하네스 통과. 실제 화면·실연동 미실행 | 이슈 [#242](https://github.com/Catsmanager/Clothic/issues/242) | 미배포 |
| F-15 | `GET /api/notifications`(신규 notification 패키지)와 앱 fetchNotifications 연결(`frontend/lib/notificationsApi.ts`). Java 25 `clean verify`: 전환 전 스키마 110개 중 100 통과·10 건너뜀, 자체 스키마 109 통과·1 건너뜀(신규 5개). 사용자 조건을 빼면 3개 실패 확인 후 복구. 신규 store 검사 기존 코드 0/7 → 7/7, 앱 핵심 126개·흐름·하네스 통과. 실제 화면·실연동 미실행 | 이슈 [#240](https://github.com/Catsmanager/Clothic/issues/240) | 미배포 |
| F-14 | 앱 notificationPrefsStore를 `GET/PATCH /api/profile`에 연결(`frontend/lib/profileApi.ts` 신규). 서버 코드 변경 없음. 신규 store 검사 기존 코드 0/8 → 8/8(조회·형식/사용자 검사·한 필드 변경·재로그인 후 유지·실패 복원·연속 변경·대기 중 재조회·계정 전환·기존 경로). 응답 사용자 확인만 끄면 2개 실패. 앱 핵심 119개·흐름·하네스 통과. 실제 화면·실연동 미실행 | 이슈 [#238](https://github.com/Catsmanager/Clothic/issues/238) | 미배포 |
| F-12 | `DELETE /api/outfits/{id}`와 앱 removeOutfit 연결, 삭제한 저장 요청 ID 재전송 차단. Java 25 `./mvnw --batch-mode clean verify`: 전환 전 스키마 105개 중 95 통과·10 건너뜀, 자체 스키마 104 통과·1 건너뜀(신규 5개). 사용자 조건을 빼면 타인 기록 보존 테스트 실패 확인 후 복구. 앱 store 검사 기존 코드 38/47 → 47/47, 재전송 차단만 끄면 해당 테스트 1개 실패. 앱 핵심 111개·흐름·하네스 통과. 실제 Supabase 개발 역할 권한·실연동 미실행 | 이슈 [#236](https://github.com/Catsmanager/Clothic/issues/236) | 미배포 |
| F-11 | `PATCH /api/outfits/{id}/favorite`와 앱 toggleFavorite 연결. Java 25 `./mvnw --batch-mode clean verify`: 전환 전 스키마 100개 중 90 통과·10 건너뜀, 자체 스키마 99 통과·1 건너뜀(신규 6개). 사용자 조건과 트랜잭션을 함께 빼면 타인 기록 보존 테스트가 실패함을 확인 후 복구. 앱 store 검사 기존 코드 31/40 → 변경 후 40/40, 앱 핵심 104개·흐름·하네스 통과. 실제 Supabase 개발 역할 권한·실연동 미실행 | 이슈 [#222](https://github.com/Catsmanager/Clothic/issues/222) | 미배포 |
| S-02 | `POST /api/auth/signup·login·refresh·logout`, Flyway V2(users 이메일·비밀번호 해시, refresh_tokens). Java 25 `./mvnw --batch-mode clean verify`: 전환 전 스키마 94개 중 84 통과·10 건너뜀(자체 인증 테스트), 자체 스키마 94개 중 93 통과·1 건너뜀(RLS). 인증 테스트 13개 추가. 리뷰에서 공개 경로의 400·409가 401로 바뀌는 문제를 찾아 수정. 앱 연결·실제 서버 미적용 | 이슈 [#233](https://github.com/Catsmanager/Clothic/issues/233) | 미배포 |
| S-01 | Flyway(사용자 승인) 추가, `V1__initial_schema.sql`. Java 25 `./mvnw --batch-mode clean verify`: 전환 전 스키마 81/81, 자체 스키마 81개 중 80 통과·1 건너뜀(RLS 전용). 기존 77개에 빈 DB 기동·재실행·Supabase 객체 없음·삭제 연쇄·중복 방지 4개 추가. 열 이름을 틀리게 바꾸면 자체 스키마 실행만 실패하는지 확인 후 복구. 실제 서버 DB에는 미적용 | 이슈 [#231](https://github.com/Catsmanager/Clothic/issues/231) | 미배포 |
| 독립 결정 | 2026-11-13 사용자 결정(자체 로그인·자체 PostgreSQL, 새로 시작, `jinhyunji.kr` 하위 주소 사용)을 ADR-004와 S-01~S-09로 반영. 문서 변경만이며 구현·배포·Supabase 변경 없음 | 이슈 [#229](https://github.com/Catsmanager/Clothic/issues/229) | 미배포 |
| J-01 | 최신 main(685de24)에 Java 25 변경을 다시 적용. `./mvnw --batch-mode clean verify`: Java 21.0.13 baseline 77/77, Java 25.0.2 77/77 통과. 이전 로컬 전용 브랜치의 32개 시점 검증·커버리지·CVE 기록은 이번 검증에 포함하지 않음. 배포 서버 런타임은 미확인 | 이슈 [#227](https://github.com/Catsmanager/Clothic/issues/227) | 미배포 |
| R-02 선행 조건 | 2026-11-13 배포·DB 계획 점검 결과를 반영. Java 21 고정, Supabase 정지 확인, 배포용 역할 SQL 초안(미실행), HTTPS 주소 권장, 메모리 상한, 앱 복귀 기준을 문서화하고 J-01을 미완료 항목으로 등록. 읽기 전용 확인: Clothic 프로젝트 `ACTIVE_HEALTHY`(요금제·정지 원인은 미확인). 코드 변경 없음. 역할 생성·배포는 미실행 | 이슈 [#225](https://github.com/Catsmanager/Clothic/issues/225) | 미배포 |
| F-13 | 서버 범위 완료. Maven verify 32개 통과(프로필 5개 추가): 가입 트리거로 생긴 행 조회, 변경 후 재조회 복원, 부분 변경 시 나머지 유지, 다른 사용자 불변, 빈/미지 키(id·username)/비불리언/비JSON 400, 401, 행 없음 404(생성 안 함). 앱의 설정 화면 전환과 재로그인 복원 확인은 F-14 | [PR #208](https://github.com/Catsmanager/Clothic/pull/208) | 미배포 |
| F-10 | PATCH /api/outfits/{id}와 기분·메모 편집 연결. 제공/미제공/null, 본인/타인·없는 행·입력/인증 오류, 다른 필드 보존 확인. 연속 부분 수정·후속 실패·최신 재조회/상세/삭제 복원 보호. 앱 핵심 96개·흐름 8/8·하네스 6개, 서버 77개·실환경 24개 통과. 임시 계정 정리 후 기존 데이터 건수·전체 행 지문 일치. 근거: `.autoresearch/f10-live-verification.json` | [PR #221](https://github.com/Catsmanager/Clothic/pull/221), 이슈 #220 | 미배포 |
| F-09 | POST /api/outfits와 앱 저장 연결. 요청 UUID의 최초 201·중복 200·다른 내용 409, 동시 4건 한 행·동일 날짜 별도 저장·입력/본인 아이템 검증·재조회 확인. 앱 핵심 82개·흐름 8/8·하네스 6개, 서버 70개·실환경 18개 통과. 임시 계정 정리 후 기존 데이터 건수·전체 행 지문 일치. 근거: `.autoresearch/f09-live-verification.json` | [PR #219](https://github.com/Catsmanager/Clothic/pull/219), 이슈 #218 | 미배포 |
| F-08 | GET /api/outfits/{id}와 앱 상세 복원 연결. 본인·타인/없는 ID·잘못된 ID·인증·DB 실패 구분. 빈 store 복원, 늦은 목록/삭제/계정 전환 보호, 대문자 UUID 정규화 확인. 앱 핵심 71개·흐름 8/8·하네스 6개, 서버 61개·실환경 14개 통과. 임시 계정 정리 후 기존 데이터 건수·전체 행 지문 일치. 근거: `.autoresearch/f08-live-verification.json` | [PR #217](https://github.com/Catsmanager/Clothic/pull/217), 이슈 #216 | 미배포 |
| F-07 | GET /api/outfits와 앱 fetchOutfits 연결. 날짜·생성일 내림차순, 모든 Outfit 필드·정적/소유/과거 ID·색상·빈 결과·사용자 격리 확인. 앱 핵심 62개·흐름 8/8·하네스 6개, 서버 55개·실환경 9개 통과. 임시 계정 정리 후 기존 items/profiles/outfits 건수·전체 행 지문 일치. 근거: `.autoresearch/f07-live-verification.json` | [PR #215](https://github.com/Catsmanager/Clothic/pull/215), 이슈 #214 | 미배포 |
| F-06 | POST /api/items는 토큰 사용자와 서버 카탈로그만 사용. 최초/중복·동시 요청 한 행·다른 사용자 격리·임의 필드 거부·기존 ID 호환 확인. 앱 추가 경로·계정 전환·늦은 목록 회귀 수정. 앱 핵심 49개·흐름 8/8·하네스 6개, 서버 48개·실환경 13개 통과. 임시 계정 2개 정리 후 기존 items/profiles/outfits 건수·전체 행 지문 일치. 근거: `.autoresearch/f06-live-verification.json` | [PR #213](https://github.com/Catsmanager/Clothic/pull/213), 이슈 #212 | 미배포 |
| F-05 | 2026-11-12 실제 Supabase ES256 토큰·조회 전용 개발 역할·공식 CA를 사용하는 session pooler 연결 확인. 기존/새 조회 일치, 두 사용자 격리·계정 전환·로그아웃·늦은 응답·오류/재시도·출처 사전 요청 등 실연동 검사 10개 통과. 임시 계정 2개 정리 후 기존 items/profiles/outfits 건수·전체 행 지문 일치. 앱 핵심 42개·흐름 8/8·하네스 6개, 서버 39개 통과. 네이티브 화면·운영 배포는 별도. 근거: `.autoresearch/f05-live-verification.json`, LOG.md | [PR #211](https://github.com/Catsmanager/Clothic/pull/211) (실제 연결 검증), 이전 #206·#209·#210 병합 | 미배포 |
| F-04 | Maven verify 통과: 테스트 27개(HTTP API 7개 추가). HS256 토큰+임베디드 PostgreSQL로 200 목록(최신순, hat 카테고리 제외, 비허용 태그 제거, 필드 이름·순서 UserItem 일치), 빈 목록 [], 토큰 없음·위조 401, userId/user_id 파라미터 400(대상 불변), sub 비UUID 401, DB 실패 500(SQL·계정 미노출) | [PR #204](https://github.com/Catsmanager/Clothic/pull/204) | 미배포 |
| F-03 | Maven verify 통과: 테스트 20개(DB 5개 추가). 임베디드 PostgreSQL 17.11에 저장소 migration 적용, ddl-auto=validate 매핑 검증(열 이름을 틀리게 바꾸면 실패하는지 known-fail 확인), A·B 격리·빈 결과·catalog_item_id·text[]·timestamptz·정렬, RLS: 비우회 역할+JWT 없음 0행 / sub 설정 시 본인 행. 2026-11-12 실제 개발 역할·조회 권한과 session pooler의 검증된 암호화 연결 확인(F-05 실연동 기록) | [PR #202](https://github.com/Catsmanager/Clothic/pull/202) | 미배포 |
| F-02 | Maven verify 통과: 통합 테스트 15개(인증 14개 + health 1개). HS256·ES256(로컬 JWKS) 유효 토큰 200, 누락·다른 키·변조·만료·발급자·대상·sub 없음 401, 미설정 시 fail-closed. 2026-11-12 실제 프로젝트의 ES256 사용·두 임시 사용자의 실토큰 검증 확인(F-05 실연동 기록) | [PR #200](https://github.com/Catsmanager/Clothic/pull/200) | 미배포 |
| F-01 | Maven verify·실제 HTTP 통합 테스트 1개·패키징 jar HTTP 200 확인, GitHub 앱·서버 CI 통과(a3bdc57) | [PR #186](https://github.com/Catsmanager/Clothic/pull/186) 병합(2b36d0d) | 미배포 |

업데이트 시각과 검증 결과는 해당 작업의 [LOG.md](LOG.md)에도 남긴다. 전체 마이그레이션 추적 이슈는 [#175](https://github.com/Catsmanager/Clothic/issues/175)다.
