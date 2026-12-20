package com.stms.control.tournament;

import com.stms.control.support.CurrentUser;
import com.stms.control.support.ForbiddenException;
import com.stms.control.support.NotFoundException;
import com.stms.control.support.Permissions;
import com.stms.control.support.Views;
import com.stms.model.DomainException;
import com.stms.model.competition.CompetitionData;
import com.stms.model.competition.KnockoutTournament;
import com.stms.model.competition.LeagueTournament;
import com.stms.model.competition.RegistrationStatus;
import com.stms.model.competition.TeamRegistration;
import com.stms.model.competition.Tournament;
import com.stms.model.competition.TournamentStatus;
import com.stms.model.organization.Faculty;
import com.stms.model.organization.OrganizationData;
import com.stms.model.organization.Sport;
import com.stms.model.organization.University;
import com.stms.model.organization.Venue;
import com.stms.model.user.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/**
 * TournamentController (TournamentControl component, interface TournamentManagement):
 * tournament creation, configuration, discovery (search and filter), cancellation, venues and
 * announcements.
 */
@RestController
@RequestMapping("/api/tournaments")
@Transactional
public class TournamentController {

    private final CompetitionData competitionData;
    private final OrganizationData organizationData;
    private final CurrentUser currentUser;

    public TournamentController(CompetitionData competitionData, OrganizationData organizationData, CurrentUser currentUser) {
        this.competitionData = competitionData;
        this.organizationData = organizationData;
        this.currentUser = currentUser;
    }

    public record TournamentRequest(
            @NotBlank @Size(max = 150) String name,
            @Size(max = 2000) String description,
            @NotNull @Pattern(regexp = "KNOCKOUT|LEAGUE", message = "Format must be KNOCKOUT or LEAGUE.") String format,
            @NotNull Long sportId,
            @NotNull Long universityId,
            Long facultyId,
            @NotNull LocalDate registrationOpenDate,
            @NotNull LocalDate registrationCloseDate,
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate,
            @NotBlank @Size(max = 4000) String rules,
            @NotNull @Min(2) @Max(128) Integer maxParticipants,
            Boolean allowsOpenPlaces,
            Integer pointsForWin,
            Integer pointsForDraw,
            Integer pointsForLoss) {
    }

    public record AnnouncementRequest(@NotBlank @Size(max = 500) String message) {
    }

    public record Page<T>(List<T> items, int total, int page, int size) {
    }

    // ================================================================ discovery (Guest, Player)

    /**
     * Browse / search / filter tournaments. Uses Tournament.matchesCriteria(sport, location, date,
     * university) plus text, format, status and faculty filters. Cancelled tournaments are hidden
     * unless explicitly requested.
     */
    @GetMapping
    @Transactional(readOnly = true)
    public Page<Views.TournamentSummary> browse(@RequestParam(required = false) String q,
                                                @RequestParam(required = false) String sport,
                                                @RequestParam(required = false) String location,
                                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                                @RequestParam(required = false) String university,
                                                @RequestParam(required = false) Long facultyId,
                                                @RequestParam(required = false) String format,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "12") int size) {
        int pageSize = Math.max(1, Math.min(size, 100));
        String text = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<Tournament> filtered = competitionData.findAllTournaments().stream()
                .filter(t -> t.matchesCriteria(sport, location, date, university))
                .filter(t -> text.isEmpty() || t.getName().toLowerCase(Locale.ROOT).contains(text)
                        || t.getDescription().toLowerCase(Locale.ROOT).contains(text))
                .filter(t -> facultyId == null || (t.getLimitedToFaculty() != null && t.getLimitedToFaculty().getFacultyId().equals(facultyId)))
                .filter(t -> format == null || format.isBlank() || Views.format(t).equalsIgnoreCase(format))
                .filter(t -> matchesStatus(t, status))
                .toList();
        int from = Math.min(Math.max(page, 0) * pageSize, filtered.size());
        int to = Math.min(from + pageSize, filtered.size());
        return new Page<>(filtered.subList(from, to).stream().map(Views::tournamentSummary).toList(),
                filtered.size(), Math.max(page, 0), pageSize);
    }

    private boolean matchesStatus(Tournament t, String status) {
        if (status == null || status.isBlank()) {
            return t.getStatus() != TournamentStatus.CANCELLED;
        }
        if (status.equalsIgnoreCase("OPEN")) {
            return t.isRegistrationOpen();
        }
        if (status.equalsIgnoreCase("ALL")) {
            return true;
        }
        return t.getStatus().name().equalsIgnoreCase(status);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public Views.TournamentDetail details(@PathVariable Long id) {
        Tournament t = find(id);
        User viewer = currentUser.optional().orElse(null);
        Views.ViewerState state = viewer == null ? new Views.ViewerState(false, false)
                : new Views.ViewerState(t.isAlreadyRegistered(viewer), currentUser.canManage(viewer, t));
        return Views.tournamentDetail(t, state);
    }

    public record ParticipantView(Views.Ref team, int members, boolean formedAutomatically, Views.Ref captain) {
    }

    /** Public list of the participating (approved) teams. */
    @GetMapping("/{id}/participants")
    @Transactional(readOnly = true)
    public List<ParticipantView> participants(@PathVariable Long id) {
        Tournament t = find(id);
        return t.getRegistrations().stream()
                .filter(r -> r instanceof TeamRegistration && r.getStatus() == RegistrationStatus.APPROVED)
                .map(r -> ((TeamRegistration) r).getTeam())
                .map(team -> new ParticipantView(Views.ref(team), team.getMembers().size(), team.isFormedAutomatically(),
                        Views.ref(team.getCaptain())))
                .toList();
    }

    /** Tournaments organized by the current user (all tournaments for MANAGE_ALL_TOURNAMENTS). */
    @GetMapping("/managed")
    @Transactional(readOnly = true)
    public List<Views.TournamentSummary> managed() {
        User user = currentUser.get();
        if (currentUser.has(user, Permissions.MANAGE_ALL_TOURNAMENTS)) {
            return competitionData.findAllTournaments().stream().map(Views::tournamentSummary).toList();
        }
        if (!currentUser.has(user, Permissions.MANAGE_TOURNAMENTS)) {
            throw new ForbiddenException("Only tournament organizers manage tournaments.");
        }
        return competitionData.findTournamentsOrganizedBy(user).stream().map(Views::tournamentSummary).toList();
    }

    // ================================================================ creation & configuration (Organizer)

    /** Create Tournament: the system validates the information (Tournament.validateDetails) and saves it. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Views.TournamentDetail create(@Valid @RequestBody TournamentRequest req) {
        User organizer = currentUser.require(Permissions.CREATE_TOURNAMENT);
        Sport sport = organizationData.findSport(req.sportId()).orElseThrow(() -> NotFoundException.of("Sport", req.sportId()));
        University university = organizationData.findUniversity(req.universityId())
                .orElseThrow(() -> NotFoundException.of("University", req.universityId()));
        Faculty faculty = req.facultyId() == null ? null : university.findFaculty(req.facultyId());
        if (req.registrationCloseDate().isBefore(LocalDate.now())) {
            throw DomainException.invalid("The registration closing date cannot be in the past.");
        }
        Tournament t = "KNOCKOUT".equals(req.format())
                ? new KnockoutTournament(req.name(), req.description(), sport, university, faculty, organizer)
                : new LeagueTournament(req.name(), req.description(), sport, university, faculty, organizer);
        applyConfiguration(t, req);
        t.validateDetails();
        competitionData.saveTournament(t);
        return Views.tournamentDetail(t, new Views.ViewerState(false, true));
    }

    @PutMapping("/{id}")
    public Views.TournamentDetail update(@PathVariable Long id, @Valid @RequestBody TournamentRequest req) {
        Tournament t = competitionData.findTournamentForUpdate(id).orElseThrow(() -> NotFoundException.of("Tournament", id));
        currentUser.requireTournamentManager(t);
        if (!Views.format(t).equals(req.format()) || !t.getSport().getSportId().equals(req.sportId())
                || !t.getHostUniversity().getUniversityId().equals(req.universityId())
                || !java.util.Objects.equals(t.getLimitedToFaculty() == null ? null : t.getLimitedToFaculty().getFacultyId(), req.facultyId())) {
            throw DomainException.conflict("Format, sport, host university and faculty cannot be changed after creation.");
        }
        t.updateDetails(req.name(), req.description());
        applyConfiguration(t, req);
        t.validateDetails();
        return Views.tournamentDetail(t, new Views.ViewerState(t.isAlreadyRegistered(currentUser.get()), true));
    }

    private void applyConfiguration(Tournament t, TournamentRequest req) {
        t.setDates(req.registrationOpenDate(), req.registrationCloseDate(), req.startDate(), req.endDate());
        t.updateConfiguration(req.rules(), req.maxParticipants(), Boolean.TRUE.equals(req.allowsOpenPlaces()));
        if (org.hibernate.Hibernate.unproxy(t) instanceof LeagueTournament league && req.pointsForWin() != null) {
            league.setPoints(req.pointsForWin(), req.pointsForDraw(), req.pointsForLoss());
        }
    }

    @PostMapping("/{id}/close-registration")
    public Views.TournamentDetail closeRegistration(@PathVariable Long id) {
        Tournament t = findForUpdate(id);
        currentUser.requireTournamentManager(t);
        t.setStatus(TournamentStatus.REGISTRATION_CLOSED);
        t.announce("Registration is now closed.");
        return Views.tournamentDetail(t, new Views.ViewerState(false, true));
    }

    @PostMapping("/{id}/reopen-registration")
    public Views.TournamentDetail reopenRegistration(@PathVariable Long id) {
        Tournament t = findForUpdate(id);
        currentUser.requireTournamentManager(t);
        t.setStatus(TournamentStatus.REGISTRATION_OPEN);
        return Views.tournamentDetail(t, new Views.ViewerState(false, true));
    }

    /** Cancel Tournament (exception scenario 11). */
    @PostMapping("/{id}/cancel")
    public Views.TournamentDetail cancel(@PathVariable Long id) {
        Tournament t = findForUpdate(id);
        currentUser.requireTournamentManager(t);
        t.cancel();
        return Views.tournamentDetail(t, new Views.ViewerState(false, true));
    }

    /** Tournament.announce(): every registered team member and individual registrant is notified. */
    @PostMapping("/{id}/announce")
    public void announce(@PathVariable Long id, @Valid @RequestBody AnnouncementRequest req) {
        Tournament t = find(id);
        currentUser.requireTournamentManager(t);
        t.announce(req.message());
    }

    // ================================================================ venues used by the tournament

    @PostMapping("/{id}/venues/{venueId}")
    public Views.TournamentDetail addVenue(@PathVariable Long id, @PathVariable Long venueId) {
        Tournament t = findForUpdate(id);
        currentUser.requireTournamentManager(t);
        Venue venue = organizationData.findVenue(venueId).orElseThrow(() -> NotFoundException.of("Venue", venueId));
        if (t.getStatus() == TournamentStatus.COMPLETED || t.getStatus() == TournamentStatus.CANCELLED) {
            throw DomainException.conflict("Venues cannot be changed for a finished or cancelled tournament.");
        }
        t.addVenue(venue);
        return Views.tournamentDetail(t, new Views.ViewerState(false, true));
    }

    @DeleteMapping("/{id}/venues/{venueId}")
    public Views.TournamentDetail removeVenue(@PathVariable Long id, @PathVariable Long venueId) {
        Tournament t = findForUpdate(id);
        currentUser.requireTournamentManager(t);
        Venue venue = organizationData.findVenue(venueId).orElseThrow(() -> NotFoundException.of("Venue", venueId));
        t.removeVenue(venue);
        return Views.tournamentDetail(t, new Views.ViewerState(false, true));
    }

    private Tournament find(Long id) {
        return competitionData.findTournament(id).orElseThrow(() -> NotFoundException.of("Tournament", id));
    }

    private Tournament findForUpdate(Long id) {
        return competitionData.findTournamentForUpdate(id).orElseThrow(() -> NotFoundException.of("Tournament", id));
    }
}
