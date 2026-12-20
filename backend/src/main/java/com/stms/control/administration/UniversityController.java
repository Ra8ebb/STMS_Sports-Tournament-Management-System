package com.stms.control.administration;

import com.stms.control.support.CurrentUser;
import com.stms.control.support.ForbiddenException;
import com.stms.control.support.NotFoundException;
import com.stms.control.support.Permissions;
import com.stms.control.support.Views;
import com.stms.model.DomainException;
import com.stms.model.competition.CompetitionData;
import com.stms.model.organization.Faculty;
import com.stms.model.organization.OrganizationData;
import com.stms.model.organization.University;
import com.stms.model.user.Role;
import com.stms.model.user.User;
import com.stms.model.user.UserData;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

/**
 * UniversityController (AdministrationControl component, interface Administration):
 * universities, faculties, affiliated participants and university administrators.
 * A System Administrator manages every university; a University Administrator manages only the
 * university he administers.
 */
@RestController
@RequestMapping("/api/universities")
@Transactional
public class UniversityController {

    private final OrganizationData organizationData;
    private final CompetitionData competitionData;
    private final UserData userData;
    private final CurrentUser currentUser;

    public UniversityController(OrganizationData organizationData, CompetitionData competitionData,
                                UserData userData, CurrentUser currentUser) {
        this.organizationData = organizationData;
        this.competitionData = competitionData;
        this.userData = userData;
        this.currentUser = currentUser;
    }

    public record UniversityRequest(@NotBlank @Size(max = 150) String name, @NotBlank @Size(max = 150) String location,
                                    @Size(max = 150) String firstFaculty) {
    }

    public record FacultyRequest(@NotBlank @Size(max = 150) String name) {
    }

    public record AffiliationRequest(@NotNull Long facultyId, @NotBlank String email) {
    }

    public record EmailRequest(@NotBlank String email) {
    }

    public record MemberView(Long userId, String fullName, String email, Long facultyId, String facultyName) {
    }

    /** Public list (used by tournament filters and the registration form). */
    @GetMapping
    @Transactional(readOnly = true)
    public List<Views.UniversityView> list() {
        return organizationData.findAllUniversities().stream().map(Views::university).toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public Views.UniversityView get(@PathVariable Long id) {
        return Views.university(find(id));
    }

    /** Register University (System Administrator). */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Views.UniversityView create(@Valid @RequestBody UniversityRequest req) {
        currentUser.require(Permissions.MANAGE_UNIVERSITIES);
        if (organizationData.universityNameExists(req.name())) {
            throw DomainException.conflict("A university with this name already exists.");
        }
        String faculty = req.firstFaculty() == null || req.firstFaculty().isBlank() ? "General" : req.firstFaculty();
        University university = organizationData.saveUniversity(new University(req.name(), req.location(), faculty));
        return Views.university(university);
    }

    @PutMapping("/{id}")
    public Views.UniversityView update(@PathVariable Long id, @Valid @RequestBody UniversityRequest req) {
        University university = requireManageable(id);
        if (!university.getName().equalsIgnoreCase(req.name().trim()) && organizationData.universityNameExists(req.name())) {
            throw DomainException.conflict("A university with this name already exists.");
        }
        university.updateDetails(req.name(), req.location());
        return Views.university(university);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        currentUser.require(Permissions.MANAGE_UNIVERSITIES);
        University university = find(id);
        if (competitionData.universityHostsTournaments(university)) {
            throw DomainException.conflict("The university hosts tournaments and cannot be removed.");
        }
        for (Faculty f : new ArrayList<>(university.getFaculties())) {
            for (User u : new ArrayList<>(f.getAffiliatedUsers())) {
                f.removeAffiliatedUser(u);
            }
        }
        for (User admin : new ArrayList<>(university.getAdministrators())) {
            university.removeAdministrator(admin);
        }
        organizationData.deleteUniversity(university);
    }

    // ================================================================ faculties

    @PostMapping("/{id}/faculties")
    @ResponseStatus(HttpStatus.CREATED)
    public Views.UniversityView addFaculty(@PathVariable Long id, @Valid @RequestBody FacultyRequest req) {
        University university = requireManageable(id);
        university.addFaculty(req.name());
        organizationData.saveUniversity(university);
        return Views.university(university);
    }

    @PutMapping("/{id}/faculties/{facultyId}")
    public Views.UniversityView updateFaculty(@PathVariable Long id, @PathVariable Long facultyId,
                                              @Valid @RequestBody FacultyRequest req) {
        University university = requireManageable(id);
        university.updateFaculty(university.findFaculty(facultyId), req.name());
        return Views.university(university);
    }

    @DeleteMapping("/{id}/faculties/{facultyId}")
    public Views.UniversityView removeFaculty(@PathVariable Long id, @PathVariable Long facultyId) {
        University university = requireManageable(id);
        Faculty faculty = university.findFaculty(facultyId);
        if (competitionData.facultyLimitsTournaments(faculty)) {
            throw DomainException.conflict("Tournaments are limited to this faculty; it cannot be removed.");
        }
        university.removeFaculty(faculty);
        return Views.university(university);
    }

    // ================================================================ affiliated participants

    @GetMapping("/{id}/members")
    @Transactional(readOnly = true)
    public List<MemberView> members(@PathVariable Long id) {
        University university = requireManageable(id);
        List<MemberView> list = new ArrayList<>();
        for (Faculty f : university.getFaculties()) {
            for (User u : f.getAffiliatedUsers()) {
                list.add(new MemberView(u.getUserId(), u.getFullName(), u.getEmail(), f.getFacultyId(), f.getName()));
            }
        }
        list.sort((a, b) -> a.fullName().compareToIgnoreCase(b.fullName()));
        return list;
    }

    /** Affiliate a participant (University.affiliateUser → Faculty.addAffiliatedUser). */
    @PostMapping("/{id}/affiliations")
    public MemberView affiliate(@PathVariable Long id, @Valid @RequestBody AffiliationRequest req) {
        University university = requireManageable(id);
        Faculty faculty = university.findFaculty(req.facultyId());
        User user = userData.findUserByEmail(req.email())
                .orElseThrow(() -> NotFoundException.of("User with email", req.email()));
        university.affiliateUser(faculty, user);
        user.receiveNotification("Affiliation · You are now affiliated with the " + faculty.getName() + " of "
                + university.getName() + ".");
        return new MemberView(user.getUserId(), user.getFullName(), user.getEmail(), faculty.getFacultyId(), faculty.getName());
    }

    @DeleteMapping("/{id}/affiliations/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeAffiliation(@PathVariable Long id, @PathVariable Long userId) {
        University university = requireManageable(id);
        User user = userData.findUser(userId).orElseThrow(() -> NotFoundException.of("User", userId));
        Faculty faculty = user.getAffiliatedFaculty();
        if (faculty == null || !faculty.getUniversity().equals(university)) {
            throw DomainException.invalid(user.getFullName() + " is not affiliated with this university.");
        }
        university.removeAffiliation(faculty, user);
    }

    // ================================================================ administrators

    @PostMapping("/{id}/administrators")
    public Views.UniversityView addAdministrator(@PathVariable Long id, @Valid @RequestBody EmailRequest req) {
        University university = requireManageable(id);
        User user = userData.findUserByEmail(req.email())
                .orElseThrow(() -> NotFoundException.of("User with email", req.email()));
        Role role = userData.findRoleByName(Permissions.ROLE_UNIVERSITY_ADMIN).orElseThrow();
        university.addAdministrator(user);
        user.assignRole(role);
        organizationData.saveUniversity(university);
        user.receiveNotification("Account · You are now an administrator of " + university.getName() + ".");
        return Views.university(university);
    }

    @DeleteMapping("/{id}/administrators/{userId}")
    public Views.UniversityView removeAdministrator(@PathVariable Long id, @PathVariable Long userId) {
        University university = requireManageable(id);
        User user = userData.findUser(userId).orElseThrow(() -> NotFoundException.of("User", userId));
        if (user.equals(currentUser.get()) && !currentUser.has(user, Permissions.MANAGE_UNIVERSITIES)) {
            throw DomainException.conflict("You cannot remove yourself as administrator.");
        }
        university.removeAdministrator(user);
        return Views.university(university);
    }

    // ================================================================ helpers

    private University find(Long id) {
        return organizationData.findUniversity(id).orElseThrow(() -> NotFoundException.of("University", id));
    }

    private University requireManageable(Long id) {
        User user = currentUser.get();
        University university = find(id);
        boolean global = currentUser.has(user, Permissions.MANAGE_UNIVERSITIES);
        boolean own = currentUser.has(user, Permissions.MANAGE_UNIVERSITY) && university.equals(user.getAdministeredUniversity());
        if (!global && !own) {
            throw new ForbiddenException("You can only manage the university you administer.");
        }
        return university;
    }
}
