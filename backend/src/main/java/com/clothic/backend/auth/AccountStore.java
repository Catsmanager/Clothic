package com.clothic.backend.auth;

import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** 서버 소유 스키마의 users 테이블. 이메일은 호출 전에 정규화된 값이어야 한다. */
@Repository
class AccountStore {

    /** verified: 이메일 소유를 확인했는지(S-10). 확인하지 않은 계정은 로그인할 수 없다. */
    record Account(UUID id, String email, String passwordHash, boolean verified) {
    }

    private final JdbcTemplate jdbc;

    AccountStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * 이메일을 확인하지 않은 계정을 만든다. 같은 이메일이 이미 있으면 DuplicateKeyException이 난다.
     * 프로필 행은 DB 트리거가 만든다.
     */
    UUID create(String email, String passwordHash) {
        return jdbc.queryForObject(
                "insert into public.users (email, password_hash) values (?, ?) returning id",
                UUID.class, email, passwordHash);
    }

    Optional<Account> findByEmail(String email) {
        return jdbc.query("select id, email, password_hash, email_verified_at from public.users where email = ?",
                (row, index) -> new Account(row.getObject("id", UUID.class), row.getString("email"),
                        row.getString("password_hash"), row.getObject("email_verified_at") != null),
                email).stream().findFirst();
    }

    Optional<String> findEmail(UUID id) {
        return jdbc.query("select email from public.users where id = ?",
                (row, index) -> Optional.ofNullable(row.getString("email")), id)
                .stream().findFirst().flatMap(email -> email);
    }

    /** 메일 코드로 비밀번호를 바꾼다(S-04). 코드를 메일로 받았으므로 이메일 확인도 함께 표시한다(S-10). */
    int resetPassword(UUID id, String passwordHash) {
        return jdbc.update("""
                update public.users set password_hash = ?, email_verified_at = coalesce(email_verified_at, now())
                where id = ?
                """, passwordHash, id);
    }

    /** 확인하지 않은 계정에 다시 가입하면 새 비밀번호로 바꾼다(S-10). 이미 확인한 계정은 바꾸지 않고 0을 돌려준다. */
    int replaceUnverifiedPassword(UUID id, String passwordHash) {
        return jdbc.update("update public.users set password_hash = ? where id = ? and email_verified_at is null",
                passwordHash, id);
    }

    /** 이메일 확인을 표시한다(S-10). 이미 확인했으면 시각을 바꾸지 않는다. */
    void markVerified(UUID id) {
        jdbc.update("update public.users set email_verified_at = coalesce(email_verified_at, now()) where id = ?", id);
    }

    /** 계정 행을 지운다. 외래 키의 on delete cascade로 프로필·아이템·코디·알림·갱신 토큰도 함께 지워진다. */
    int delete(UUID id) {
        return jdbc.update("delete from public.users where id = ?", id);
    }
}
