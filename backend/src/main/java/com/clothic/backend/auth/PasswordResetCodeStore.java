package com.clothic.backend.auth;

import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 비밀번호 재설정 코드 저장소(S-04). 코드 원문은 받지 않고 해시만 다룬다. 시각은 DB 시계를 기준으로 한다. */
@Repository
class PasswordResetCodeStore {

    record Pending(UUID id, String codeHash) {
    }

    private final JdbcTemplate jdbc;

    PasswordResetCodeStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * 새 코드를 저장하고 이전 코드를 무효로 만든다. resendIntervalSeconds 안에 만든 코드가 있으면 아무것도 바꾸지
     * 않고 false를 돌려준다(메일 반복 발송 방지). 사용자 행을 잠가 같은 사용자의 동시 요청을 한 줄로 세운다.
     */
    @Transactional
    public boolean replace(UUID userId, String codeHash, long ttlSeconds, long resendIntervalSeconds) {
        jdbc.queryForList("select id from public.users where id = ? for update", UUID.class, userId);
        Integer recent = jdbc.queryForObject("""
                select count(*) from public.password_reset_codes
                where user_id = ? and created_at > now() - make_interval(secs => ?)
                """, Integer.class, userId, (double) resendIntervalSeconds);
        if (recent != null && recent > 0) {
            return false;
        }
        jdbc.update("update public.password_reset_codes set used_at = now() where user_id = ? and used_at is null",
                userId);
        jdbc.update("""
                insert into public.password_reset_codes (user_id, code_hash, expires_at)
                values (?, ?, now() + make_interval(secs => ?))
                """, userId, codeHash, (double) ttlSeconds);
        return true;
    }

    /**
     * 최신 유효 코드의 시도 횟수를 하나 올리고 해시를 돌려준다. 만료·사용·시도 한도 초과면 빈 값이다.
     * 조건을 UPDATE 자체에 두어 같은 코드로 동시에 확인해도 사용 처리된 뒤의 요청은 빈 값을 받는다.
     */
    Optional<Pending> attempt(UUID userId, int maxAttempts) {
        return jdbc.query("""
                update public.password_reset_codes set attempts = attempts + 1
                where id = (select id from public.password_reset_codes
                            where user_id = ? order by created_at desc limit 1)
                  and used_at is null and expires_at > now() and attempts < ?
                returning id, code_hash
                """, (row, index) -> new Pending(row.getObject("id", UUID.class), row.getString("code_hash")),
                userId, maxAttempts).stream().findFirst();
    }

    /** 코드를 사용 처리한다. 이미 사용됐으면 false. */
    boolean markUsed(UUID id) {
        return jdbc.update("update public.password_reset_codes set used_at = now() where id = ? and used_at is null",
                id) == 1;
    }
}
