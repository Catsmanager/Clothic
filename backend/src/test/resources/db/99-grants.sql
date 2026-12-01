-- 테스트 전용: 백엔드 역할의 기능별 조회·추가 권한. RLS 정책은 그대로 적용된다.
grant usage on schema public to clothic_backend;
grant select on public.items to clothic_backend;
grant insert on public.items to clothic_backend;
grant usage on schema public to clothic_rls_probe;
grant select on public.items to clothic_rls_probe;
grant select, update on public.profiles to clothic_backend;
grant select on public.outfits to clothic_backend;
grant insert on public.outfits to clothic_backend;
grant update (mood, memo, is_favorite) on public.outfits to clothic_backend;
-- F-12: 본인 코디 삭제
grant delete on public.outfits to clothic_backend;
-- F-15: 본인 알림 조회
grant select on public.notifications to clothic_backend;
-- F-16: 본인 알림 읽음 처리
grant update (read) on public.notifications to clothic_backend;
-- F-17: 본인 알림 삭제
grant delete on public.notifications to clothic_backend;
