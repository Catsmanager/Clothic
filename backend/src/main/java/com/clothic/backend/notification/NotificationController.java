package com.clothic.backend.notification;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;

@RestController
public class NotificationController {
    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping(value = "/api/notifications", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<NotificationResponse> listOwned(@AuthenticationPrincipal Jwt jwt, HttpServletRequest request) {
        rejectUserParameters(request);
        return service.findOwned(parseUuid(jwt.getSubject(), HttpStatus.UNAUTHORIZED));
    }

    @PostMapping("/api/notifications/{notificationId}/read")
    public ResponseEntity<Void> markRead(@AuthenticationPrincipal Jwt jwt, @PathVariable String notificationId,
            HttpServletRequest request) {
        rejectUserParameters(request);
        UUID userId = parseUuid(jwt.getSubject(), HttpStatus.UNAUTHORIZED);
        service.markRead(userId, parseUuid(notificationId, HttpStatus.BAD_REQUEST));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/notifications/read-all")
    public ResponseEntity<Void> markAllRead(@AuthenticationPrincipal Jwt jwt, HttpServletRequest request) {
        rejectUserParameters(request);
        service.markAllRead(parseUuid(jwt.getSubject(), HttpStatus.UNAUTHORIZED));
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/api/notifications/{notificationId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable String notificationId,
            HttpServletRequest request) {
        rejectUserParameters(request);
        UUID userId = parseUuid(jwt.getSubject(), HttpStatus.UNAUTHORIZED);
        service.delete(userId, parseUuid(notificationId, HttpStatus.BAD_REQUEST));
        return ResponseEntity.noContent().build();
    }

    private static void rejectUserParameters(HttpServletRequest request) {
        for (String parameter : List.of("userId", "user_id")) {
            if (request.getParameterMap().containsKey(parameter)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "the target user comes from the token");
            }
        }
    }

    private static UUID parseUuid(String value, HttpStatus failureStatus) {
        try {
            UUID parsed = UUID.fromString(value);
            if (!parsed.toString().equalsIgnoreCase(value)) throw new IllegalArgumentException("non-canonical UUID");
            return parsed;
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(failureStatus, "invalid identifier");
        }
    }
}
