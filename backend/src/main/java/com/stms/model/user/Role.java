package com.stms.model.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Role – a named role such as Player, Referee or Tournament Organizer (CRC card "Role").
 * Association: Role grants 1..* Permission.
 */
@Entity
@Table(name = "roles")
public class Role {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "role_id")
    private Long roleId;

    @Column(nullable = false, unique = true, length = 60)
    private String name;

    @Column(nullable = false, length = 255)
    private String description;

    @ManyToMany
    @JoinTable(name = "role_permissions",
            joinColumns = @JoinColumn(name = "role_id"),
            inverseJoinColumns = @JoinColumn(name = "permission_id"))
    private Set<Permission> permissions = new LinkedHashSet<>();

    protected Role() {
    }

    public Role(String name, String description) {
        this.name = name;
        this.description = description;
    }

    /** R2 – grant a Permission. */
    public void grantPermission(Permission permission) {
        permissions.add(permission);
    }

    /** R2 – revoke a Permission (a role keeps at least one permission: multiplicity 1..*). */
    public void revokePermission(Permission permission) {
        if (permissions.contains(permission) && permissions.size() == 1) {
            throw com.stms.model.DomainException.conflict("A role must grant at least one permission.");
        }
        permissions.remove(permission);
    }

    /** R3 – report whether it grants a given Permission. */
    public boolean grants(Permission permission) {
        return permission != null && permissions.stream()
                .anyMatch(p -> p.getName().equals(permission.getName()));
    }

    public Long getRoleId() {
        return roleId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public Set<Permission> getPermissions() {
        return Collections.unmodifiableSet(permissions);
    }
}
