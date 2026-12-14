package com.mlsd.notificationservice.web;

import com.mlsd.notificationservice.entity.Notification;
import com.mlsd.notificationservice.exception.NotificationNotFoundException;
import com.mlsd.notificationservice.repository.NotificationRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationRepository repository;

    public NotificationController(NotificationRepository repository) {
        this.repository = repository;
    }

    /** GET /api/notifications : toutes ; GET /api/notifications?email=x : celles d'un client. Plus récentes d'abord. */
    @GetMapping
    public List<Notification> getNotifications(@RequestParam(required = false) String email) {
        return email == null || email.isBlank()
                ? repository.findAllByOrderByIdDesc()
                : repository.findByEmailOrderByIdDesc(email);
    }

    @GetMapping("/{id}")
    public Notification getById(@PathVariable Long id) {
        return repository.findById(id).orElseThrow(() -> new NotificationNotFoundException(id));
    }
}
