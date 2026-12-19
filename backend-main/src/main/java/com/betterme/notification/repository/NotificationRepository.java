package com.betterme.notification.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.betterme.notification.model.Notification;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<Notification> findByUserIdAndReadFalseOrderByCreatedAtDesc(Long userId);

    Optional<Notification> findByIdAndUserId(Long id, Long userId);

    long countByUserIdAndReadFalse(Long userId);

    @org.springframework.data.jpa.repository.Query("select n from Notification n where n.user.id = :userId and (:type = '' or n.type = :type) and (:unread = false or n.read = false) order by n.createdAt desc, n.id desc")
    org.springframework.data.domain.Page<Notification> inbox(Long userId, String type, boolean unread,
            org.springframework.data.domain.Pageable pageable);
}
