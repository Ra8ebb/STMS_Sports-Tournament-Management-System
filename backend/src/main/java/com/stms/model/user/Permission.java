package com.stms.model.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Permission – a single right in the system, granted by Roles (CRC card "Permission").
 * R1: know its name and description.
 */
@Entity
@Table(name = "permissions")
public class Permission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "permission_id")
    private Long permissionId;

    @Column(nullable = false, unique = true, length = 60)
    private String name;

    @Column(nullable = false, length = 255)
    private String description;

    protected Permission() {
    }

    public Permission(String name, String description) {
        this.name = name;
        this.description = description;
    }

    /** R1 – know its name. */
    public String getName() {
        return name;
    }

    public Long getPermissionId() {
        return permissionId;
    }

    public String getDescription() {
        return description;
    }
}
