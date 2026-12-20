package com.stms.model.organization;

import com.stms.model.DomainException;
import com.stms.model.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Faculty – a faculty of a university with its affiliated users (CRC card "Faculty").
 * Association: User affiliated with 0..1 Faculty.
 */
@Entity
@Table(name = "faculties")
public class Faculty {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "faculty_id")
    private Long facultyId;

    @Column(nullable = false, length = 150)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "university_id", nullable = false)
    private University university;

    @OneToMany(mappedBy = "affiliatedFaculty")
    private List<User> affiliatedUsers = new ArrayList<>();

    protected Faculty() {
    }

    Faculty(University university, String name) {
        this.university = university;
        this.name = name;
    }

    static String cleanName(String name) {
        if (name == null || name.isBlank() || name.trim().length() > 150) {
            throw DomainException.invalid("Faculty name is required (max 150 characters).");
        }
        return name.trim();
    }

    void rename(String name) {
        this.name = name;
    }

    /** R2 – add an affiliated User (a user is affiliated with at most one faculty). */
    public void addAffiliatedUser(User user) {
        Faculty current = user.getAffiliatedFaculty();
        if (current == this) {
            return;
        }
        if (current != null) {
            current.removeAffiliatedUser(user);
        }
        user.affiliateWith(this);
        affiliatedUsers.add(user);
    }

    /** R2 – remove an affiliated User. */
    public void removeAffiliatedUser(User user) {
        if (user.getAffiliatedFaculty() == this) {
            user.affiliateWith(null);
        }
        affiliatedUsers.remove(user);
    }

    public Long getFacultyId() {
        return facultyId;
    }

    public String getName() {
        return name;
    }

    public University getUniversity() {
        return university;
    }

    public List<User> getAffiliatedUsers() {
        return Collections.unmodifiableList(affiliatedUsers);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Faculty other)) return false;
        return facultyId != null && facultyId.equals(other.getFacultyId());
    }

    @Override
    public int hashCode() {
        return Faculty.class.hashCode();
    }
}
