package com.learningenglish.account;

import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "learner_account")
public class Account {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @ElementCollection(fetch=jakarta.persistence.FetchType.EAGER)
    @CollectionTable(name="account_role",joinColumns=@JoinColumn(name="account_id"))
    @Enumerated(EnumType.STRING)
    @Column(name="role",nullable=false,length=20)
    private java.util.Set<AccountRole> roles=java.util.EnumSet.of(AccountRole.LEARNER);

    @Enumerated(EnumType.STRING)
    @Column(name = "default_level", length = 2)
    private EnglishLevel defaultLevel;

    @ElementCollection
    @CollectionTable(name = "account_study_level", joinColumns = @JoinColumn(name = "account_id"))
    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyColumn(name = "study_area", length = 20)
    @Enumerated(EnumType.STRING)
    @Column(name = "english_level", nullable = false, length = 2)
    private Map<StudyArea, EnglishLevel> areaLevels = new EnumMap<>(StudyArea.class);

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private AvatarKey avatar;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    @Column(nullable = false)
    private Long version;

    protected Account() {
    }

    public Account(String email, String passwordHash) {
        this.id = UUID.randomUUID();
        this.email = EmailAddress.normalize(email);
        this.passwordHash = passwordHash;
        this.createdAt = Instant.now();
    }

    public void replaceLearningPreferences(EnglishLevel level, Map<StudyArea, EnglishLevel> overrides) {
        defaultLevel = level;
        areaLevels.clear();
        areaLevels.putAll(overrides);
    }

    public void chooseAvatar(AvatarKey value) {
        avatar = value;
    }

    public AvatarKey getAvatar() {
        return avatar;
    }

    public UUID getId() {
        return id;
    }
    public java.util.Set<AccountRole> getRoles() { return java.util.Set.copyOf(roles); }
    void grantAdmin() { roles.add(AccountRole.LEARNER); roles.add(AccountRole.ADMIN); }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public EnglishLevel getDefaultLevel() {
        return defaultLevel;
    }

    public Map<StudyArea, EnglishLevel> getAreaLevels() {
        return Map.copyOf(areaLevels);
    }
}
