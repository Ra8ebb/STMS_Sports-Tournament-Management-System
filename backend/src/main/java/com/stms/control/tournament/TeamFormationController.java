package com.stms.control.tournament;

import com.stms.control.support.CurrentUser;
import com.stms.control.support.NotFoundException;
import com.stms.control.support.Views;
import com.stms.model.competition.CompetitionData;
import com.stms.model.competition.Team;
import com.stms.model.competition.Tournament;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * TeamFormationController (TournamentControl component): Initiate Automatic Team Formation.
 * Teams are formed RANDOMLY from approved individual registrations (no skill matching); each
 * formed team receives a pending team registration that the organizer then confirms, which
 * notifies its members.
 */
@RestController
@RequestMapping("/api/tournaments/{id}/team-formation")
@Transactional
public class TeamFormationController {

    private final CompetitionData competitionData;
    private final CurrentUser currentUser;

    public TeamFormationController(CompetitionData competitionData, CurrentUser currentUser) {
        this.competitionData = competitionData;
        this.currentUser = currentUser;
    }

    public record FormationResult(List<Views.TeamView> formedTeams, List<Views.UserSummary> unplacedPlayers) {
    }

    /** Preview: approved individual players not yet placed in a team. */
    @GetMapping
    @Transactional(readOnly = true)
    public FormationResult pool(@PathVariable Long id) {
        Tournament t = competitionData.findTournament(id).orElseThrow(() -> NotFoundException.of("Tournament", id));
        currentUser.requireTournamentManager(t);
        return new FormationResult(List.of(), t.unplacedIndividualPlayers().stream().map(Views::summary).toList());
    }

    @PostMapping
    public FormationResult form(@PathVariable Long id) {
        Tournament t = competitionData.findTournamentForUpdate(id).orElseThrow(() -> NotFoundException.of("Tournament", id));
        currentUser.requireTournamentManager(t);
        List<Team> teams = t.formTeamsRandomly();
        competitionData.saveTeams(teams);
        competitionData.saveTournament(t);
        return new FormationResult(teams.stream().map(Views::team).toList(),
                t.unplacedIndividualPlayers().stream().map(Views::summary).toList());
    }
}
