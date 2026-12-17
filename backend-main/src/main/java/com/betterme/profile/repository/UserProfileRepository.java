package com.betterme.profile.repository;

import com.betterme.profile.model.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.Instant;
import java.util.Optional;

public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {
    interface Info {
        String getBio();
        Instant getPhotoUpdatedAt();
    }

    @Query("select p.bio as bio, p.photoUpdatedAt as photoUpdatedAt from UserProfile p where p.userId = :id")
    Optional<Info> info(Long id);
}
