package com.stms.control.support;

import com.stms.model.competition.Tournament;
import com.stms.model.user.Permission;
import com.stms.model.user.User;
import com.stms.model.user.UserData;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Resolves the authenticated User of the current request and performs permission checks the
 * way the design prescribes: {@code User.hasPermission(Permission)}, which asks each Role.
 * Because the User is loaded from the database on every request, role changes and account
 * suspensions take effect immediately, even for tokens issued earlier.
 */
@Component
public class CurrentUser {

    private final UserData userData;

    public CurrentUser(UserData userData) {
        this.userData = userData;
    }

    /** The authenticated, active user; 401 when not logged in, 403 when suspended. */
    public User get() {
        User user = optional().orElseThrow(() ->
                new AuthenticationCredentialsNotFoundException("Please log in to continue."));
        if (!user.isActive()) {
            throw new ForbiddenException("Your account is suspended.");
        }
        return user;
    }

    /** The authenticated user, if any (public endpoints use this). */
    public Optional<User> optional() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            return Optional.empty();
        }
        try {
            return userData.findUser(Long.valueOf(jwt.getSubject()));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    public boolean has(User user, String permissionName) {
        Permission permission = userData.findPermissionByName(permissionName).orElse(null);
        return permission != null && user.hasPermission(permission);
    }

    /** Returns the current user when it holds the permission, otherwise 403. */
    public User require(String permissionName) {
        User user = get();
        if (!has(user, permissionName)) {
            throw new ForbiddenException("You do not have permission to perform this action (" + permissionName + ").");
        }
        return user;
    }

    /**
     * The organizer of the tournament (with MANAGE_TOURNAMENTS) or a user holding
     * MANAGE_ALL_TOURNAMENTS may manage it.
     */
    public User requireTournamentManager(Tournament tournament) {
        User user = get();
        boolean owner = tournament.isOrganizedBy(user) && has(user, Permissions.MANAGE_TOURNAMENTS);
        if (!owner && !has(user, Permissions.MANAGE_ALL_TOURNAMENTS)) {
            throw new ForbiddenException("Only the organizer of \"" + tournament.getName() + "\" can manage it.");
        }
        return user;
    }

    public boolean canManage(User user, Tournament tournament) {
        return (tournament.isOrganizedBy(user) && has(user, Permissions.MANAGE_TOURNAMENTS))
                || has(user, Permissions.MANAGE_ALL_TOURNAMENTS);
    }
}
