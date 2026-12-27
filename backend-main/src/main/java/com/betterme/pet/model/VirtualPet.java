package com.betterme.pet.model;

import com.betterme.user.User;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "virtual_pets",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_virtual_pet_user",
                columnNames = "user_id"
        )
)
public class VirtualPet {

    public static final String DEFAULT_NAME = "Ember";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(nullable = false, length = 30)
    private String name = DEFAULT_NAME;

    @Enumerated(EnumType.STRING)
    @Column(name = "highest_stage", nullable = false, length = 20)
    private PetStage highestStage = PetStage.EGG;

    @Column(name = "health")
    private Integer health = 100;

    @Column(name = "total_interactions", nullable = false)
    private Integer totalInteractions = 0;

    @Column(name = "last_interacted_date")
    private LocalDate lastInteractedDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "last_interaction_type", length = 20)
    private PetInteractionType lastInteractionType;

    @Column(name = "last_interacted_at")
    private LocalDateTime lastInteractedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public PetStage getHighestStage() {
        return highestStage;
    }

    public void setHighestStage(PetStage highestStage) {
        this.highestStage = highestStage;
    }

    public Integer getHealth() {
        return health;
    }

    public void setHealth(Integer health) {
        this.health = health;
    }

    public Integer getTotalInteractions() {
        return totalInteractions;
    }

    public void setTotalInteractions(Integer totalInteractions) {
        this.totalInteractions = totalInteractions;
    }

    public LocalDate getLastInteractedDate() {
        return lastInteractedDate;
    }

    public void setLastInteractedDate(LocalDate lastInteractedDate) {
        this.lastInteractedDate = lastInteractedDate;
    }

    public PetInteractionType getLastInteractionType() {
        return lastInteractionType;
    }

    public void setLastInteractionType(PetInteractionType lastInteractionType) {
        this.lastInteractionType = lastInteractionType;
    }

    public LocalDateTime getLastInteractedAt() {
        return lastInteractedAt;
    }

    public void setLastInteractedAt(LocalDateTime lastInteractedAt) {
        this.lastInteractedAt = lastInteractedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
