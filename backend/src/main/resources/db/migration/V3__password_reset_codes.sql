-- 비밀번호 재설정 코드 (plan.md S-04).
-- 메일로 보낸 6자리 코드는 원문을 저장하지 않고 서버 서명 키로 만든 HMAC-SHA256 값만 둔다.
-- 한 사용자에게 유효한 코드는 최신 하나뿐이다. 새 코드를 만들 때 이전 코드는 used_at을 채워 무효로 만든다.
-- attempts는 틀린 입력을 포함한 확인 시도 횟수다. 한도를 넘으면 그 코드는 더 이상 받지 않는다.
create table password_reset_codes (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references users on delete cascade,
  code_hash text not null,
  expires_at timestamptz not null,
  attempts integer not null default 0 check (attempts >= 0),
  used_at timestamptz,
  created_at timestamptz not null default now()
);

create index password_reset_codes_user_idx on password_reset_codes (user_id, created_at desc);
