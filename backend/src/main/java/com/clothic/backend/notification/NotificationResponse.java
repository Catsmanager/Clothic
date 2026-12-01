package com.clothic.backend.notification;

import java.time.OffsetDateTime;
import java.util.UUID;

/** 앱 알림 계약. 사용자 ID는 응답에 넣지 않는다(토큰 사용자 것만 반환). */
public record NotificationResponse(UUID id, String type, String icon, String title, String body,
        boolean read, OffsetDateTime createdAt) {
}
