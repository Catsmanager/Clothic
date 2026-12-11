-- 테스트 전용(자체 스키마): 서버 역할의 기능별 권한. Supabase 스키마용 ../99-grants.sql과 같은 범위다.
grant usage on schema public to clothic_backend;
grant select, insert on public.items to clothic_backend;
grant select, update on public.profiles to clothic_backend;
grant select, insert on public.outfits to clothic_backend;
grant update (mood, memo, is_favorite) on public.outfits to clothic_backend;
-- S-02: 가입·로그인. 계정 생성 트리거가 profiles 행을 넣으므로 그 권한도 필요하다.
grant select, insert on public.users to clothic_backend;
grant insert on public.profiles to clothic_backend;
grant select, insert, update on public.refresh_tokens to clothic_backend;
-- F-12: 본인 코디 삭제
grant delete on public.outfits to clothic_backend;
-- F-15: 본인 알림 조회
grant select on public.notifications to clothic_backend;
-- F-16: 본인 알림 읽음 처리
grant update (read) on public.notifications to clothic_backend;
-- F-17: 본인 알림 삭제
grant delete on public.notifications to clothic_backend;
-- F-18: 본인 계정 삭제(연쇄 삭제는 참조 테이블 소유자 권한으로 실행된다)
grant delete on public.users to clothic_backend;
-- S-04·S-10: 메일 코드(저장·확인), 비밀번호 해시 변경, 이메일 확인 표시, 사용자 행 잠금
grant update (password_hash, email_verified_at) on public.users to clothic_backend;
grant select, insert, update on public.email_codes to clothic_backend;
