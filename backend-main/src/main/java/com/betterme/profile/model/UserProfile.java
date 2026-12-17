package com.betterme.profile.model;

import com.betterme.user.User;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "user_profiles")
public class UserProfile {
    @Id
    private Long userId;
    @OneToOne(fetch = FetchType.LAZY, optional = false) @MapsId @JoinColumn(name = "user_id")
    private User user;
    @Column(length = 160)
    private String bio;
    @Column(columnDefinition = "bytea")
    private byte[] photo;
    private Instant photoUpdatedAt;

    public UserProfile() {}
    public UserProfile(User user) { this.user = user; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
    public byte[] getPhoto() { return photo; }
    public Instant getPhotoUpdatedAt() { return photoUpdatedAt; }
    public void setPhoto(byte[] photo) { this.photo = photo; this.photoUpdatedAt = Instant.now(); }
}
