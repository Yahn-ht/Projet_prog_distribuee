package com.mlsd.notificationservice.repository;

import com.mlsd.notificationservice.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /** Les plus récentes d'abord. */
    List<Notification> findAllByOrderByIdDesc();

    List<Notification> findByEmailOrderByIdDesc(String email);
}
