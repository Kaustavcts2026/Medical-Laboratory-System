package com.medlab.billing.client;

import com.medlab.billing.dto.NotificationRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

/**
 * Fallback when User Service is unreachable.
 * Logs a warning and returns 200 silently —
 * notification failure must NEVER block billing or payment.
 */
@Component
@Slf4j
public class UserClientFallback implements UserClient {

    @Override
    public ResponseEntity<Void> createNotification(NotificationRequest request) {
        log.warn("UserService unavailable — notification NOT sent: userId={}, type={}",
                request.getUserId(), request.getType());
        return ResponseEntity.ok().build();
    }
}