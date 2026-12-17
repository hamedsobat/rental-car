package com.hamedsobat.carrental.controller;

import com.hamedsobat.carrental.dto.response.NotificationResponse;
import com.hamedsobat.carrental.service.NotificationService;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    @Autowired
    private NotificationService notificationService;

    @GetMapping
    public List<NotificationResponse> listRecent(@AuthenticationPrincipal Jwt jwt) {
        return notificationService.listRecent(jwt.getSubject());
    }
}
