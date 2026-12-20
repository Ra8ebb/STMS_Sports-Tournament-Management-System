package com.stms.model.user;

import com.stms.model.DomainException;
import com.stms.model.organization.University;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** User, Role, Permission, University and Faculty rules. */
class UserTest {

    private final Role player = new Role("PLAYER", "Player");

    @Test
    @DisplayName("Passwords are stored as BCrypt hashes and verified by logIn")
    void passwordHashing() {
        User u = new User("Shahid", "Shahid@Example.com", "Secret123", player);
        assertThat(u.getEmail()).isEqualTo("shahid@example.com");
        assertThat(u.logIn("shahid@example.com", "Secret123")).isTrue();
        assertThat(u.logIn("shahid@example.com", "wrong123")).isFalse();
        assertThat(u.changePassword("wrong", "NewSecret1")).isFalse();
        assertThat(u.changePassword("Secret123", "NewSecret1")).isTrue();
        assertThat(u.logIn("shahid@example.com", "NewSecret1")).isTrue();
    }

    @Test
    @DisplayName("Exception 12: a suspended user cannot log in")
    void suspended() {
        User u = new User("Omar", "omar@example.com", "Secret123", player);
        u.setAccountStatus(AccountStatus.SUSPENDED);
        assertThat(u.logIn("omar@example.com", "Secret123")).isFalse();
        assertThat(u.passwordMatches("Secret123")).isTrue();
    }

    @Test
    @DisplayName("Invalid account details are rejected")
    void validation() {
        assertThatThrownBy(() -> new User("", "a@b.co", "Secret123", player)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> new User("A", "not-an-email", "Secret123", player)).hasMessageContaining("email");
        assertThatThrownBy(() -> new User("A", "a@b.co", "short1", player)).hasMessageContaining("8–72");
        assertThatThrownBy(() -> new User("A", "a@b.co", "lettersonly", player)).hasMessageContaining("digit");
    }

    @Test
    @DisplayName("hasPermission asks each Role; a user keeps at least one role")
    void permissions() {
        Permission submit = new Permission("SUBMIT_RESULTS", "");
        Role referee = new Role("REFEREE", "");
        referee.grantPermission(submit);
        User u = new User("Ali", "ali@example.com", "Secret123", player);
        assertThat(u.hasPermission(submit)).isFalse();
        u.assignRole(referee);
        assertThat(u.hasPermission(submit)).isTrue();
        u.removeRole(referee);
        assertThat(u.hasPermission(submit)).isFalse();
        assertThatThrownBy(() -> u.removeRole(player)).hasMessageContaining("at least one role");
        assertThatThrownBy(() -> referee.revokePermission(submit)).hasMessageContaining("at least one permission");
    }

    @Test
    @DisplayName("Notifications are kept newest first, counted as unread and marked read")
    void notifications() {
        User u = new User("Shahid", "s@example.com", "Secret123", player);
        u.receiveNotification("Team invitation · first");
        u.receiveNotification("Result · second");
        u.receiveNotification("  ");
        assertThat(u.getNotifications()).hasSize(2);
        assertThat(u.getNotifications().get(0)).endsWith("Result · second");
        assertThat(u.getUnreadNotifications()).isEqualTo(2);
        u.markNotificationsRead();
        assertThat(u.getUnreadNotifications()).isZero();
        for (int i = 0; i < User.MAX_NOTIFICATIONS + 10; i++) u.receiveNotification("Info · " + i);
        assertThat(u.getNotifications()).hasSize(User.MAX_NOTIFICATIONS);
        assertThat(u.getUnreadNotifications()).isEqualTo(User.MAX_NOTIFICATIONS);
    }

    @Test
    @DisplayName("University: faculties are unique, affiliation moves a user, administrators")
    void universityAndFaculties() {
        University asu = new University("Ain Shams University", "Cairo", "Engineering");
        var eng = asu.getFaculties().get(0);
        var com = asu.addFaculty("Commerce");
        assertThatThrownBy(() -> asu.addFaculty("engineering")).hasMessageContaining("already exists");
        User u = new User("Shahid", "s@example.com", "Secret123", player);
        asu.affiliateUser(eng, u);
        assertThat(u.getAffiliatedFaculty()).isSameAs(eng);
        asu.affiliateUser(com, u);
        assertThat(u.getAffiliatedFaculty()).isSameAs(com);
        assertThat(eng.getAffiliatedUsers()).doesNotContain(u);
        asu.removeFaculty(com);
        assertThat(u.getAffiliatedFaculty()).isNull();
        assertThatThrownBy(() -> asu.removeFaculty(eng)).hasMessageContaining("at least one faculty");
        asu.addAdministrator(u);
        assertThat(u.getAdministeredUniversity()).isSameAs(asu);
        University other = new University("Cairo University", "Giza", "Medicine");
        assertThatThrownBy(() -> other.addAdministrator(u)).hasMessageContaining("another university");
    }
}
