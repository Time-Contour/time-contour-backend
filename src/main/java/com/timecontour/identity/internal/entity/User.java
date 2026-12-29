package com.timecontour.identity.internal.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Getter
@Entity
@Table(
    name = "users",
    uniqueConstraints = @UniqueConstraint(name = "users_email_uq", columnNames = "email"),
    check = @CheckConstraint(name = "users_email_normalized_check", constraint = "email = lower(trim(email))")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String email;

    @Column(length = 100)
    private String firstName;

    @Column(length = 100)
    private String lastName;

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY, optional = false)
    private UserCredentials credentials;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private Set<UserRole> roles = new HashSet<>();

    @Version
    private long version;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    @Builder
    private User(String email, String firstName, String lastName, String passwordHash) {
        this.email = email;
        this.firstName = firstName;
        this.lastName = lastName;
        this.credentials = new UserCredentials(this, passwordHash);
        addRole(RoleName.USER);
    }

    /**
     * Returns the system role names assigned to the account.
     */
    public Set<String> getRoleNames() {
        return roles.stream()
            .map(UserRole::getName)
            .map(RoleName::name)
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Returns the roles.
     */
    public Set<UserRole> getRoles() {
        return Collections.unmodifiableSet(roles);
    }

    /**
     * Validates account credentials and changes the normalized email.
     */
    public void changeEmail(String normalizedEmail) {
        if (normalizedEmail == null || normalizedEmail.isBlank()) {
            throw new IllegalArgumentException("Email не может быть пустым.");
        }
        this.email = normalizedEmail;
    }

    /**
     * Updates the editable fields of the current user profile.
     */
    public void updateProfile(String firstName, String lastName) {
        if (firstName == null || firstName.isBlank() || lastName == null || lastName.isBlank()) {
            throw new IllegalArgumentException("Имя и фамилия обязательны.");
        }
        this.firstName = firstName.strip();
        this.lastName = lastName.strip();
    }

    /**
     * Adds the specified system role to the account.
     */
    public void addRole(RoleName name) {
        if (roles.stream().noneMatch(role -> role.getName() == name)) {
            roles.add(new UserRole(this, name));
        }
    }
}
