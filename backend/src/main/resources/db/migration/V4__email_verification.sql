-- 가입 시 이메일 소유 확인 (plan.md S-10).
-- email_verified_at이 비어 있는 계정은 로그인할 수 없다. 메일 코드를 확인하거나 비밀번호 재설정(메일 코드)을 마치면 채운다.
-- 이 열이 생기기 전에 만든 계정도 비어 있다(운영 데이터 없이 새로 시작, ADR-004). 비밀번호 재설정으로 확인할 수 있다.
alter table users add column email_verified_at timestamptz;

-- S-04의 재설정 코드 테이블을 가입 확인 코드와 함께 쓰도록 이름을 바꾸고 용도를 구분한다.
alter table password_reset_codes rename to email_codes;
alter table email_codes add column purpose text not null default 'password_reset'
  check (purpose in ('password_reset', 'email_verification'));
alter table email_codes alter column purpose drop default;
drop index password_reset_codes_user_idx;
create index email_codes_user_purpose_idx on email_codes (user_id, purpose, created_at desc);
