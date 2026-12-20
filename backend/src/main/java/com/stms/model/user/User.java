package com.stms.model.user;

import com.stms.model.DomainException;
import com.stms.model.organization.Faculty;
import com.stms.model.organization.University;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.springframework.security.crypto.bcrypt.BCrypt;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * User – every person who uses STMS (CRC card "User", class diagram iteration 2).
 * <p>
 * Instead of actor subclasses, a User holds one or more Roles. It keeps the in-app notification
 * messages it receives ({@code notifications: String[*]}, {@code unreadNotifications: Integer}).
 * The stored password is a BCrypt hash; the plain password never leaves the request.
 */
@Entity
@Table(name = "users")
public class User {

    /** Maximum number of notification messages a user keeps (oldest are dropped first). */
    public static final int MAX_NOTIFICATIONS = 200;
    public static final int MIN_PASSWORD_LENGTH = 8;
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(nullable = false, unique = true, length = 160)
    private String email;

    /** BCrypt hash of the password. */
    @Column(name = "password_hash", nullable = false, length = 100)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_status", nullable = false, length = 20)
    private AccountStatus accountStatus = AccountStatus.ACTIVE;

    /** R7 – the in-app notification messages, newest first. Date and type are part of the text. */
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "user_notifications", joinColumns = @JoinColumn(name = "user_id"))
    @OrderColumn(name = "position")
    @Column(name = "message", nullable = false, length = 1000)
    private List<String> notifications = new ArrayList<>();

    @Column(name = "unread_notifications", nullable = false)
    private Integer unreadNotifications = 0;

    /** User is assigned 1..* Role. */
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles = new LinkedHashSet<>();

    /** User affiliated with 0..1 Faculty (R4). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "affiliated_faculty_id")
    private Faculty affiliatedFaculty;

    /** User administers 0..1 University (R4). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "administered_university_id")
    private University administeredUniversity;

    @Version
    private Long version;

    protected User() {
    }

    /**
     * Creates an account. Validates the details and stores the password as a BCrypt hash.
     */
    public User(String fullName, String email, String rawPassword, Role initialRole) {
        setDetails(fullName, email);
        setRawPassword(rawPassword);
        assignRole(initialRole);
    }

    // ------------------------------------------------------------------ R2 account

    /** R2 – verify the given credentials. A suspended account can never log in. */
    public boolean logIn(String email, String password) {
        if (email == null || password == null) {
            return false;
        }
        boolean matches = this.email.equalsIgnoreCase(email.trim()) && passwordMatches(password);
        return matches && accountStatus == AccountStatus.ACTIVE;
    }

    /** Technical helper of logIn(): compares a plain password with the stored BCrypt hash. */
    public boolean passwordMatches(String rawPassword) {
        return rawPassword != null && BCrypt.checkpw(rawPassword, this.password);
    }

    /** R2 – update the profile details. */
    public void updateProfile(String fullName, String email) {
        setDetails(fullName, email);
    }

    /** R2 – change the password after verifying the old one. */
    public boolean changePassword(String oldPassword, String newPassword) {
        if (oldPassword == null || !BCrypt.checkpw(oldPassword, this.password)) {
            return false;
        }
        setRawPassword(newPassword);
        return true;
    }

    /** R2 – change its account status (ACTIVE / SUSPENDED). */
    public void setAccountStatus(AccountStatus status) {
        if (status == null) {
            throw DomainException.invalid("Account status is required.");
        }
        this.accountStatus = status;
    }

    // ------------------------------------------------------------------ R3 roles

    /** R3 – add a Role. */
    public void assignRole(Role role) {
        if (role == null) {
            throw DomainException.invalid("Role is required.");
        }
        roles.add(role);
    }

    /** R3 – remove a Role; every account keeps at least one role (multiplicity 1..*). */
    public void removeRole(Role role) {
        if (roles.contains(role) && roles.size() == 1) {
            throw DomainException.conflict("A user must keep at least one role.");
        }
        roles.remove(role);
    }

    /** R3 – ask each Role whether it grants the Permission. */
    public boolean hasPermission(Permission permission) {
        return roles.stream().anyMatch(r -> r.grants(permission));
    }

    public boolean hasRole(String roleName) {
        return roles.stream().anyMatch(r -> r.getName().equals(roleName));
    }

    // ------------------------------------------------------------------ R7 notifications

    /** R7 – receive an in-app notification message and keep it in the notification list. */
    public void receiveNotification(String message) {
        if (message == null || message.isBlank()) {
            return;
        }
        notifications.add(0, LocalDateTime.now().format(STAMP) + " · " + message.trim());
        while (notifications.size() > MAX_NOTIFICATIONS) {
            notifications.remove(notifications.size() - 1);
        }
        unreadNotifications = Math.min(unreadNotifications + 1, notifications.size());
    }

    /** R7 – return the notification messages, newest first. */
    public List<String> getNotifications() {
        return Collections.unmodifiableList(notifications);
    }

    /** R7 – mark all notifications as read (resets the unread counter). */
    public void markNotificationsRead() {
        unreadNotifications = 0;
    }

    // ------------------------------------------------------------------ R4 affiliation (set by Faculty / University)

    /** Called by {@link Faculty#addAffiliatedUser(User)} and removeAffiliatedUser. */
    public void affiliateWith(Faculty faculty) {
        this.affiliatedFaculty = faculty;
    }

    /** Called by {@link University#addAdministrator(User)} and removeAdministrator. */
    public void administer(University university) {
        this.administeredUniversity = university;
    }

    // ------------------------------------------------------------------ helpers

    private void setDetails(String fullName, String email) {
        if (fullName == null || fullName.isBlank() || fullName.trim().length() > 120) {
            throw DomainException.invalid("Full name is required (max 120 characters).");
        }
        if (email == null || !EMAIL.matcher(email.trim()).matches() || email.trim().length() > 160) {
            throw DomainException.invalid("A valid email address is required.");
        }
        this.fullName = fullName.trim();
        this.email = email.trim().toLowerCase();
    }

    private void setRawPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < MIN_PASSWORD_LENGTH || rawPassword.length() > 72
                || !rawPassword.matches(".*[A-Za-z].*") || !rawPassword.matches(".*\\d.*")) {
            throw DomainException.invalid(
                    "Password must be 8–72 characters and contain at least one letter and one digit.");
        }
        this.password = BCrypt.hashpw(rawPassword, BCrypt.gensalt(10));
    }

    public Long getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public AccountStatus getAccountStatus() {
        return accountStatus;
    }

    public boolean isActive() {
        return accountStatus == AccountStatus.ACTIVE;
    }

    public Integer getUnreadNotifications() {
        return unreadNotifications;
    }

    public Set<Role> getRoles() {
        return Collections.unmodifiableSet(roles);
    }

    public Faculty getAffiliatedFaculty() {
        return affiliatedFaculty;
    }

    public University getAdministeredUniversity() {
        return administeredUniversity;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof User other)) return false;
        return userId != null && userId.equals(other.getUserId());
    }

    @Override
    public int hashCode() {
        return User.class.hashCode();
    }
}
