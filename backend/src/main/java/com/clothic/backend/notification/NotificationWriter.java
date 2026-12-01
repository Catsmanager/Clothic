package com.clothic.backend.notification;

import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationWriter {
    private final JdbcTemplate jdbc;

    public NotificationWriter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    int markRead(UUID userId, UUID notificationId) {
        return jdbc.update("update public.notifications set read = true where user_id = ? and id = ?",
                userId, notificationId);
    }

    int markAllRead(UUID userId) {
        return jdbc.update("update public.notifications set read = true where user_id = ? and read = false", userId);
    }

    int deleteOwned(UUID userId, UUID notificationId) {
        return jdbc.update("delete from public.notifications where user_id = ? and id = ?", userId, notificationId);
    }
}
