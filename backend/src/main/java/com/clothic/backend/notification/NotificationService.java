package com.clothic.backend.notification;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NotificationService {
    private final NotificationRepository repository;
    private final NotificationWriter writer;

    public NotificationService(NotificationRepository repository, NotificationWriter writer) {
        this.repository = repository;
        this.writer = writer;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> findOwned(UUID authenticatedUserId) {
        return repository.findOwned(Objects.requireNonNull(authenticatedUserId, "authenticatedUserId"));
    }

    /** 이미 읽은 본인 알림도 성공이다. 타인/없는 알림은 같은 404다. */
    @Transactional
    public void markRead(UUID authenticatedUserId, UUID notificationId) {
        if (writer.markRead(Objects.requireNonNull(authenticatedUserId, "authenticatedUserId"),
                Objects.requireNonNull(notificationId, "notificationId")) != 1) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "notification not found");
        }
    }

    @Transactional
    public void markAllRead(UUID authenticatedUserId) {
        writer.markAllRead(Objects.requireNonNull(authenticatedUserId, "authenticatedUserId"));
    }
}
