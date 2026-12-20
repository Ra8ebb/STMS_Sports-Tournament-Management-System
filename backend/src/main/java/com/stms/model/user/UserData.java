package com.stms.model.user;

import java.util.List;
import java.util.Optional;

/**
 * UserData – the interface provided by the UserModel component (component diagram, Table 4):
 * access to User, Role and Permission objects. Required by every control component.
 */
public interface UserData {

    Optional<User> findUser(Long userId);

    Optional<User> findUserByEmail(String email);

    boolean emailExists(String email);

    User saveUser(User user);

    /** Users whose name or email contains the text (case-insensitive), ordered by name. */
    List<User> searchUsers(String text, int limit);

    List<User> findUsersWithRole(String roleName);

    long countUsers();

    Optional<Role> findRole(Long roleId);

    Optional<Role> findRoleByName(String name);

    List<Role> findAllRoles();

    Optional<Permission> findPermission(Long permissionId);

    Optional<Permission> findPermissionByName(String name);

    List<Permission> findAllPermissions();
}
