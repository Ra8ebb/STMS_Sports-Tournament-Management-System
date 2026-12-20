package com.stms.model.user;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * UserModel's implementation of {@link UserData}. It stores and loads entities through the
 * DataStore interface of STMSDatabase, realised by JPA/Hibernate on PostgreSQL.
 */
@Component
class JpaUserData implements UserData {

    @PersistenceContext
    private EntityManager em;

    @Override
    public Optional<User> findUser(Long userId) {
        return userId == null ? Optional.empty() : Optional.ofNullable(em.find(User.class, userId));
    }

    @Override
    public Optional<User> findUserByEmail(String email) {
        if (email == null) return Optional.empty();
        return em.createQuery("select u from User u where lower(u.email) = :e", User.class)
                .setParameter("e", email.trim().toLowerCase())
                .getResultStream().findFirst();
    }

    @Override
    public boolean emailExists(String email) {
        return findUserByEmail(email).isPresent();
    }

    @Override
    public User saveUser(User user) {
        if (em.contains(user)) {
            em.flush();
            return user;
        }
        if (user.getUserId() == null) {
            em.persist(user);
            em.flush();
            return user;
        }
        return em.merge(user);
    }

    @Override
    public List<User> searchUsers(String text, int limit) {
        String like = "%" + (text == null ? "" : text.trim().toLowerCase()) + "%";
        return em.createQuery("select u from User u where lower(u.fullName) like :t or lower(u.email) like :t "
                        + "order by u.fullName", User.class)
                .setParameter("t", like)
                .setMaxResults(Math.max(1, Math.min(limit, 500)))
                .getResultList();
    }

    @Override
    public List<User> findUsersWithRole(String roleName) {
        return em.createQuery("select distinct u from User u join u.roles r where r.name = :n order by u.fullName", User.class)
                .setParameter("n", roleName)
                .getResultList();
    }

    @Override
    public long countUsers() {
        return em.createQuery("select count(u) from User u", Long.class).getSingleResult();
    }

    @Override
    public Optional<Role> findRole(Long roleId) {
        return roleId == null ? Optional.empty() : Optional.ofNullable(em.find(Role.class, roleId));
    }

    @Override
    public Optional<Role> findRoleByName(String name) {
        return em.createQuery("select r from Role r where r.name = :n", Role.class)
                .setParameter("n", name).getResultStream().findFirst();
    }

    @Override
    public List<Role> findAllRoles() {
        return em.createQuery("select r from Role r order by r.roleId", Role.class).getResultList();
    }

    @Override
    public Optional<Permission> findPermission(Long permissionId) {
        return permissionId == null ? Optional.empty() : Optional.ofNullable(em.find(Permission.class, permissionId));
    }

    @Override
    public Optional<Permission> findPermissionByName(String name) {
        return em.createQuery("select p from Permission p where p.name = :n", Permission.class)
                .setParameter("n", name).getResultStream().findFirst();
    }

    @Override
    public List<Permission> findAllPermissions() {
        return em.createQuery("select p from Permission p order by p.permissionId", Permission.class).getResultList();
    }
}
