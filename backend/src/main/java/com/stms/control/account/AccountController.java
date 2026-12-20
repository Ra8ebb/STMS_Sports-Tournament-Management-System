package com.stms.control.account;

import com.stms.config.TokenIssuer;
import com.stms.control.support.CurrentUser;
import com.stms.control.support.ForbiddenException;
import com.stms.control.support.NotFoundException;
import com.stms.control.support.Permissions;
import com.stms.control.support.Views;
import com.stms.model.DomainException;
import com.stms.model.user.AccountStatus;
import com.stms.model.user.Permission;
import com.stms.model.user.Role;
import com.stms.model.user.User;
import com.stms.model.user.UserData;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * AccountController (AccountControl component, provided interface AccountManagement):
 * accounts, login, profile and password, account status, roles and permission management.
 */
@RestController
@RequestMapping("/api")
@Transactional
public class AccountController {

    private final UserData userData;
    private final CurrentUser currentUser;
    private final TokenIssuer tokens;

    public AccountController(UserData userData, CurrentUser currentUser, TokenIssuer tokens) {
        this.userData = userData;
        this.currentUser = currentUser;
        this.tokens = tokens;
    }

    public record RegisterRequest(@NotBlank @Size(max = 120) String fullName,
                                  @NotBlank @Email(message = "A valid email address is required.") @Size(max = 160) String email,
                                  @NotBlank @Size(min = 8, max = 72, message = "Password must be 8–72 characters.") String password) {
    }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    public record ProfileRequest(@NotBlank @Size(max = 120) String fullName,
                                 @NotBlank @Email(message = "A valid email address is required.") String email) {
    }

    public record PasswordRequest(@NotBlank String oldPassword,
                                  @NotBlank @Size(min = 8, max = 72, message = "Password must be 8–72 characters.") String newPassword) {
    }

    public record StatusRequest(@NotNull AccountStatus status) {
    }

    // ================================================================ account (guest → player)

    /** Create Account: a guest becomes a registered user with the Player role. */
    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Views.AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        if (userData.emailExists(req.email())) {
            throw DomainException.conflict("An account with this email already exists.");
        }
        Role player = userData.findRoleByName(Permissions.ROLE_PLAYER).orElseThrow();
        User user = userData.saveUser(new User(req.fullName(), req.email(), req.password(), player));
        user.receiveNotification("Welcome · Your STMS account has been created. Browse the tournaments to get started.");
        return new Views.AuthResponse(tokens.issue(user), tokens.lifetimeSeconds(), Views.user(user));
    }

    /** Log In: verifies the credentials with User.logIn(); a suspended account is rejected. */
    @PostMapping("/auth/login")
    @Transactional(readOnly = true)
    public Views.AuthResponse login(@Valid @RequestBody LoginRequest req) {
        User user = userData.findUserByEmail(req.email())
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password."));
        if (!user.logIn(req.email(), req.password())) {
            if (!user.isActive() && user.passwordMatches(req.password())) {
                throw new ForbiddenException("Your account is suspended. Contact the system administrator.");
            }
            throw new BadCredentialsException("Invalid email or password.");
        }
        return new Views.AuthResponse(tokens.issue(user), tokens.lifetimeSeconds(), Views.user(user));
    }

    @GetMapping("/account/me")
    @Transactional(readOnly = true)
    public Views.UserView me() {
        return Views.user(currentUser.get());
    }

    @PutMapping("/account/profile")
    public Views.UserView updateProfile(@Valid @RequestBody ProfileRequest req) {
        User user = currentUser.get();
        userData.findUserByEmail(req.email()).filter(other -> !other.equals(user)).ifPresent(other -> {
            throw DomainException.conflict("Another account already uses this email.");
        });
        user.updateProfile(req.fullName(), req.email());
        return Views.user(user);
    }

    @PutMapping("/account/password")
    public void changePassword(@Valid @RequestBody PasswordRequest req) {
        User user = currentUser.get();
        if (!user.changePassword(req.oldPassword(), req.newPassword())) {
            throw DomainException.invalid("The current password is incorrect.");
        }
    }

    // ================================================================ user administration

    @GetMapping("/users")
    @Transactional(readOnly = true)
    public List<Views.UserSummary> searchUsers(@RequestParam(defaultValue = "") String q,
                                               @RequestParam(defaultValue = "200") int limit) {
        currentUser.require(Permissions.MANAGE_USERS);
        return userData.searchUsers(q, limit).stream().map(Views::summary).toList();
    }

    /** Minimal lookup used to invite a player by email or affiliate a participant. */
    @GetMapping("/users/lookup")
    @Transactional(readOnly = true)
    public Views.UserSummary lookup(@RequestParam String email) {
        currentUser.get();
        return userData.findUserByEmail(email).map(Views::summary)
                .orElseThrow(() -> NotFoundException.of("User with email", email));
    }

    /** Users holding the Referee role (for referee assignment). */
    @GetMapping("/users/referees")
    @Transactional(readOnly = true)
    public List<Views.UserSummary> referees() {
        User user = currentUser.get();
        if (!currentUser.has(user, Permissions.MANAGE_TOURNAMENTS) && !currentUser.has(user, Permissions.MANAGE_ALL_TOURNAMENTS)) {
            throw new ForbiddenException("Only tournament organizers can list referees.");
        }
        return userData.findUsersWithRole(Permissions.ROLE_REFEREE).stream().filter(User::isActive).map(Views::summary).toList();
    }

    /** Suspend or re-activate an account (exception scenario 12). */
    @PutMapping("/users/{userId}/status")
    public Views.UserSummary setStatus(@PathVariable Long userId, @Valid @RequestBody StatusRequest req) {
        User admin = currentUser.require(Permissions.MANAGE_USERS);
        User user = findUser(userId);
        if (user.equals(admin) && req.status() == AccountStatus.SUSPENDED) {
            throw DomainException.conflict("You cannot suspend your own account.");
        }
        user.setAccountStatus(req.status());
        return Views.summary(user);
    }

    @PostMapping("/users/{userId}/roles/{roleId}")
    public Views.UserSummary assignRole(@PathVariable Long userId, @PathVariable Long roleId) {
        currentUser.require(Permissions.MANAGE_USERS);
        User user = findUser(userId);
        Role role = userData.findRole(roleId).orElseThrow(() -> NotFoundException.of("Role", roleId));
        user.assignRole(role);
        user.receiveNotification("Account · You have been given the role " + role.getName().replace('_', ' ') + ".");
        return Views.summary(user);
    }

    @DeleteMapping("/users/{userId}/roles/{roleId}")
    public Views.UserSummary removeRole(@PathVariable Long userId, @PathVariable Long roleId) {
        User admin = currentUser.require(Permissions.MANAGE_USERS);
        User user = findUser(userId);
        Role role = userData.findRole(roleId).orElseThrow(() -> NotFoundException.of("Role", roleId));
        if (user.equals(admin) && role.getName().equals(Permissions.ROLE_SYSTEM_ADMIN)) {
            throw DomainException.conflict("You cannot remove your own System Administrator role.");
        }
        user.removeRole(role);
        return Views.summary(user);
    }

    // ================================================================ roles and permissions

    @GetMapping("/roles")
    @Transactional(readOnly = true)
    public List<Views.RoleView> roles() {
        currentUser.get();
        return userData.findAllRoles().stream().map(Views::role).toList();
    }

    @GetMapping("/permissions")
    @Transactional(readOnly = true)
    public List<Views.PermissionView> permissions() {
        currentUser.require(Permissions.MANAGE_ROLES);
        return userData.findAllPermissions().stream().map(Views::permission).toList();
    }

    @PostMapping("/roles/{roleId}/permissions/{permissionId}")
    public Views.RoleView grant(@PathVariable Long roleId, @PathVariable Long permissionId) {
        currentUser.require(Permissions.MANAGE_ROLES);
        Role role = userData.findRole(roleId).orElseThrow(() -> NotFoundException.of("Role", roleId));
        Permission p = userData.findPermission(permissionId).orElseThrow(() -> NotFoundException.of("Permission", permissionId));
        role.grantPermission(p);
        return Views.role(role);
    }

    @DeleteMapping("/roles/{roleId}/permissions/{permissionId}")
    public Views.RoleView revoke(@PathVariable Long roleId, @PathVariable Long permissionId) {
        currentUser.require(Permissions.MANAGE_ROLES);
        Role role = userData.findRole(roleId).orElseThrow(() -> NotFoundException.of("Role", roleId));
        Permission p = userData.findPermission(permissionId).orElseThrow(() -> NotFoundException.of("Permission", permissionId));
        if (role.getName().equals(Permissions.ROLE_SYSTEM_ADMIN)
                && (p.getName().equals(Permissions.MANAGE_ROLES) || p.getName().equals(Permissions.MANAGE_USERS))) {
            throw DomainException.conflict("The System Administrator role must keep MANAGE_ROLES and MANAGE_USERS.");
        }
        role.revokePermission(p);
        return Views.role(role);
    }

    private User findUser(Long id) {
        return userData.findUser(id).orElseThrow(() -> NotFoundException.of("User", id));
    }
}
