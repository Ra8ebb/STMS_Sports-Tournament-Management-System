package com.stms.control.scheduling;

import com.stms.control.support.CurrentUser;
import com.stms.control.support.NotFoundException;
import com.stms.control.support.Views;
import com.stms.model.competition.CompetitionData;
import com.stms.model.competition.Tournament;
import com.stms.model.organization.OrganizationData;
import com.stms.model.organization.Venue;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * ScheduleController (SchedulingControl component): Generate Fixtures and Generate Match
 * Schedule. Fixture generation is polymorphic (Knockout / League); scheduling never assigns two
 * overlapping matches to the same venue. Team availability is deliberately not considered.
 */
@RestController
@RequestMapping("/api/tournaments/{id}")
@Transactional
public class ScheduleController {

    private final CompetitionData competitionData;
    private final OrganizationData organizationData;
    private final CurrentUser currentUser;

    public ScheduleController(CompetitionData competitionData, OrganizationData organizationData, CurrentUser currentUser) {
        this.competitionData = competitionData;
        this.organizationData = organizationData;
        this.currentUser = currentUser;
    }

    public record ScheduleRequest(@NotNull Long venueId, @NotNull LocalDate startDate) {
    }

    /** Public fixtures / bracket: rounds with their matches. */
    @GetMapping("/rounds")
    @Transactional(readOnly = true)
    public List<Views.RoundView> rounds(@PathVariable Long id) {
        return find(id).getRounds().stream().map(Views::round).toList();
    }

    /** Generate Fixtures – Tournament.generateFixtures() (abstract, Knockout or League). */
    @PostMapping("/fixtures")
    public List<Views.RoundView> generateFixtures(@PathVariable Long id) {
        Tournament t = competitionData.findTournamentForUpdate(id).orElseThrow(() -> NotFoundException.of("Tournament", id));
        currentUser.requireTournamentManager(t);
        t.generateFixtures();
        competitionData.saveTournament(t);
        return t.getRounds().stream().map(Views::round).toList();
    }

    /** Generate Match Schedule – Tournament.generateSchedule(venue, startDate). The venue row is locked. */
    @PostMapping("/schedule")
    public List<Views.RoundView> generateSchedule(@PathVariable Long id, @Valid @RequestBody ScheduleRequest req) {
        Tournament t = competitionData.findTournamentForUpdate(id).orElseThrow(() -> NotFoundException.of("Tournament", id));
        currentUser.requireTournamentManager(t);
        Venue venue = organizationData.findVenueForUpdate(req.venueId())
                .orElseThrow(() -> NotFoundException.of("Venue", req.venueId()));
        t.generateSchedule(venue, req.startDate());
        competitionData.saveTournament(t);
        return t.getRounds().stream().map(Views::round).toList();
    }

    private Tournament find(Long id) {
        return competitionData.findTournament(id).orElseThrow(() -> NotFoundException.of("Tournament", id));
    }
}
