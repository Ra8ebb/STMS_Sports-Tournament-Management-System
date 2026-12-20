package com.stms.model.organization;

import com.stms.model.DomainException;
import com.stms.model.user.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * University – a participating university (CRC card "University").
 * Composition: University has 1..* Faculty. Association: User administers 0..1 University.
 */
@Entity
@Table(name = "universities")
public class University {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "university_id")
    private Long universityId;

    @Column(nullable = false, unique = true, length = 150)
    private String name;

    @Column(nullable = false, length = 150)
    private String location;

    @OneToMany(mappedBy = "university", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("name ASC")
    private List<Faculty> faculties = new ArrayList<>();

    @OneToMany(mappedBy = "administeredUniversity")
    private List<User> administrators = new ArrayList<>();

    protected University() {
    }

    /** Creates a university with its first faculty (composition 1..*). */
    public University(String name, String location, String firstFacultyName) {
        this.name = name == null ? null : name.trim();
        this.location = location == null ? null : location.trim();
        validateDetails();
        addFaculty(firstFacultyName);
    }

    /** R1 – validate its details (name, location). */
    public boolean validateDetails() {
        if (name == null || name.isBlank() || name.length() > 150) {
            throw DomainException.invalid("University name is required (max 150 characters).");
        }
        if (location == null || location.isBlank() || location.length() > 150) {
            throw DomainException.invalid("University location is required (max 150 characters).");
        }
        return true;
    }

    public void updateDetails(String name, String location) {
        String oldName = this.name;
        String oldLocation = this.location;
        this.name = name == null ? null : name.trim();
        this.location = location == null ? null : location.trim();
        try {
            validateDetails();
        } catch (DomainException e) {
            this.name = oldName;
            this.location = oldLocation;
            throw e;
        }
    }

    /** R2 – add a faculty (names are unique inside the university). */
    public Faculty addFaculty(String name) {
        String clean = Faculty.cleanName(name);
        if (faculties.stream().anyMatch(f -> f.getName().equalsIgnoreCase(clean))) {
            throw DomainException.conflict("The faculty \"" + clean + "\" already exists in this university.");
        }
        Faculty faculty = new Faculty(this, clean);
        faculties.add(faculty);
        return faculty;
    }

    /** R2 – rename a faculty. */
    public void updateFaculty(Faculty faculty, String name) {
        requireOwnFaculty(faculty);
        String clean = Faculty.cleanName(name);
        if (faculties.stream().anyMatch(f -> f != faculty && f.getName().equalsIgnoreCase(clean))) {
            throw DomainException.conflict("The faculty \"" + clean + "\" already exists in this university.");
        }
        faculty.rename(clean);
    }

    /** R2 – remove a faculty; its affiliated users lose their affiliation. */
    public void removeFaculty(Faculty faculty) {
        requireOwnFaculty(faculty);
        if (faculties.size() == 1) {
            throw DomainException.conflict("A university must have at least one faculty.");
        }
        for (User user : new ArrayList<>(faculty.getAffiliatedUsers())) {
            faculty.removeAffiliatedUser(user);
        }
        faculties.remove(faculty);
    }

    /** R3 – send message to Faculty to add an affiliated User. */
    public void affiliateUser(Faculty faculty, User user) {
        requireOwnFaculty(faculty);
        faculty.addAffiliatedUser(user);
    }

    /** R3 – send message to Faculty to remove an affiliated User. */
    public void removeAffiliation(Faculty faculty, User user) {
        requireOwnFaculty(faculty);
        faculty.removeAffiliatedUser(user);
    }

    /** R4 – add an administrator. */
    public void addAdministrator(User user) {
        if (user.getAdministeredUniversity() != null && user.getAdministeredUniversity() != this) {
            throw DomainException.conflict(user.getFullName() + " already administers another university.");
        }
        user.administer(this);
        if (!administrators.contains(user)) {
            administrators.add(user);
        }
    }

    /** R4 – remove an administrator. */
    public void removeAdministrator(User user) {
        if (user.getAdministeredUniversity() == this) {
            user.administer(null);
        }
        administrators.remove(user);
    }

    private void requireOwnFaculty(Faculty faculty) {
        if (faculty == null || !faculties.contains(faculty)) {
            throw DomainException.invalid("The faculty does not belong to this university.");
        }
    }

    public Faculty findFaculty(Long facultyId) {
        return faculties.stream().filter(f -> f.getFacultyId().equals(facultyId)).findFirst()
                .orElseThrow(() -> DomainException.invalid("The faculty does not belong to this university."));
    }

    public Long getUniversityId() {
        return universityId;
    }

    public String getName() {
        return name;
    }

    public String getLocation() {
        return location;
    }

    public List<Faculty> getFaculties() {
        return Collections.unmodifiableList(faculties);
    }

    public List<User> getAdministrators() {
        return Collections.unmodifiableList(administrators);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof University other)) return false;
        return universityId != null && universityId.equals(other.getUniversityId());
    }

    @Override
    public int hashCode() {
        return University.class.hashCode();
    }
}
