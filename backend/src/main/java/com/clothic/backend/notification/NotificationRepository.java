package com.clothic.backend.notification;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationRepository {
    private final JdbcTemplate jdbc;

    public NotificationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<NotificationResponse> findOwned(UUID userId) {
        return jdbc.query("""
                select id, type, icon, title, body, read, created_at
                from public.notifications where user_id = ? order by created_at desc, id asc
                """, (row, index) -> new NotificationResponse(row.getObject("id", UUID.class),
                row.getString("type"), row.getString("icon"), row.getString("title"), row.getString("body"),
                row.getBoolean("read"), row.getObject("created_at", OffsetDateTime.class)), userId);
    }
}
