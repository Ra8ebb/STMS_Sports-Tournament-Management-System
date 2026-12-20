package com.stms.control.match;

import com.stms.control.support.CurrentUser;
import com.stms.control.support.ForbiddenException;
import com.stms.control.support.NotFoundException;
import com.stms.control.support.Permissions;
import com.stms.control.support.Views;
import com.stms.model.DomainException;
import com.stms.model.competition.CompetitionData;
import com.stms.model.competition.Match;
import com.stms.model.competition.MatchStatus;
import com.stms.model.organization.OrganizationData;
import com.stms.model.organization.Venue;
import com.stms.model.user.User;
import com.stms.model.user.UserData;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * MatchController (MatchControl component, interface MatchManagement): match details, schedule
 * changes, status and referee assignment; referees' and players' match lists.
 */
@RestController
@RequestMapping("/api/matches")
@Transactional
public class MatchController {

    private final CompetitionData competitionData;
    private final OrganizationData organizationData;
    private final UserData userData;
    private final CurrentUser currentUser;

    public MatchController(CompetitionData competitionData, OrganizationData organizationData, UserData userData,
                           CurrentUser currentUser) {
        this.competitionData = competitionData;
        this.organizationData = organizationData;
        this.userData = userData;
        this.currentUser = currentUser;
    }

    public record ScheduleRequest(@NotNull Long venueId, @NotNull LocalDate date, @NotNull LocalTime startTime,
                                  @NotNull LocalTime endTime) {
    }

    public record StatusRequest(@NotNull MatchStatus status) {
    }

    public record RefereeRequest(@NotNull Long userId) {
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public Views.MatchView get(@PathVariable Long id) {
        return Views.match(find(id));
    }

    /** View Assigned Matches (Referee). */
    @GetMapping("/assigned")
    @Transactional(readOnly = true)
    public List<Views.MatchView> assigned() {
        return competitionData.findMatchesOfficiatedBy(currentUser.get()).stream().map(Views::match).toList();
    }

    /** Matches of the teams the current user belongs to (View Match Schedule). */
    @GetMapping("/mine")
    @Transactional(readOnly = true)
    public List<Views.MatchView> mine() {
        User user = currentUser.get();
        return competitionData.findMatchesOfTeams(competitionData.findTeamsOf(user)).stream().map(Views::match).toList();
    }

    /**
     * Schedule or reschedule a match (Match.scheduleAt asks the Venue whether the slot is free).
     * A conflicting slot is rejected with 409 (exception scenario 8).
     */
    @PutMapping("/{id}/schedule")
    public Views.MatchView schedule(@PathVariable Long id, @Valid @RequestBody ScheduleRequest req) {
        Match match = find(id);
        currentUser.requireTournamentManager(match.getRound().getTournament());
        Venue venue = organizationData.findVenueForUpdate(req.venueId()).orElseThrow(() -> NotFoundException.of("Venue", req.venueId()));
        if (req.date().isBefore(LocalDate.now())) {
            throw DomainException.invalid("A match cannot be scheduled in the past.");
        }
        if (!venue.isAvailable()) {
            throw DomainException.conflict("The venue \"" + venue.getName() + "\" is currently unavailable.");
        }
        if (!match.scheduleAt(venue, req.date(), req.startTime(), req.endTime())) {
            throw DomainException.conflict("Venue conflict: \"" + venue.getName() + "\" already has a match that overlaps "
                    + req.date() + " " + req.startTime() + "–" + req.endTime() + ". Choose another time.");
        }
        return Views.match(match);
    }

    /** Update the match status: the assigned referee or the tournament manager. */
    @PutMapping("/{id}/status")
    public Views.MatchView status(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        User user = currentUser.get();
        Match match = find(id);
        boolean referee = match.hasReferee(user) && currentUser.has(user, Permissions.UPDATE_MATCH_STATUS);
        if (!referee && !currentUser.canManage(user, match.getRound().getTournament())) {
            throw new ForbiddenException("Only an assigned referee or the organizer can change this match's status.");
        }
        match.setStatus(req.status());
        return Views.match(match);
    }

    /** Assign Referee: the user must hold the Referee role. */
    @PostMapping("/{id}/referees")
    public Views.MatchView addReferee(@PathVariable Long id, @Valid @RequestBody RefereeRequest req) {
        Match match = find(id);
        currentUser.requireTournamentManager(match.getRound().getTournament());
        User referee = userData.findUser(req.userId()).orElseThrow(() -> NotFoundException.of("User", req.userId()));
        if (!referee.hasRole(Permissions.ROLE_REFEREE) || !referee.isActive()) {
            throw DomainException.invalid(referee.getFullName() + " is not an active referee.");
        }
        match.addReferee(referee);
        return Views.match(match);
    }

    @DeleteMapping("/{id}/referees/{userId}")
    public Views.MatchView removeReferee(@PathVariable Long id, @PathVariable Long userId) {
        Match match = find(id);
        currentUser.requireTournamentManager(match.getRound().getTournament());
        User referee = userData.findUser(userId).orElseThrow(() -> NotFoundException.of("User", userId));
        match.removeReferee(referee);
        return Views.match(match);
    }

    private Match find(Long id) {
        return competitionData.findMatch(id).orElseThrow(() -> NotFoundException.of("Match", id));
    }
}
