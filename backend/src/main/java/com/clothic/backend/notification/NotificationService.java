package com.clothic.backend.notification;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {
    private final NotificationRepository repository;

    public NotificationService(NotificationRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> findOwned(UUID authenticatedUserId) {
        return repository.findOwned(Objects.requireNonNull(authenticatedUserId, "authenticatedUserId"));
    }
}
