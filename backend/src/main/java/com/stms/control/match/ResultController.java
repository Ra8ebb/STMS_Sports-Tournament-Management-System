package com.stms.control.match;

import com.stms.control.support.CurrentUser;
import com.stms.control.support.ForbiddenException;
import com.stms.control.support.NotFoundException;
import com.stms.control.support.Permissions;
import com.stms.control.support.Views;
import com.stms.model.DomainException;
import com.stms.model.competition.CompetitionData;
import com.stms.model.competition.Match;
import com.stms.model.user.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * ResultController (MatchControl component): Submit Match Result and Update Match Result.
 * Match.recordResult() → Result validates itself and determines the winner → Round →
 * Tournament.processResult() (knockout advancement or league standings) → teams notified.
 */
@RestController
@RequestMapping("/api/matches/{id}/result")
@Transactional
public class ResultController {

    private final CompetitionData competitionData;
    private final CurrentUser currentUser;

    public ResultController(CompetitionData competitionData, CurrentUser currentUser) {
        this.competitionData = competitionData;
        this.currentUser = currentUser;
    }

    public record ScoreRequest(@NotNull Integer firstTeamScore, @NotNull Integer secondTeamScore) {
    }

    @PostMapping
    public Views.MatchView submit(@PathVariable Long id, @Valid @RequestBody ScoreRequest req) {
        User referee = currentUser.require(Permissions.SUBMIT_RESULTS);
        Match match = find(id);
        match.recordResult(referee, req.firstTeamScore(), req.secondTeamScore());
        competitionData.saveTournament(match.getRound().getTournament());
        return Views.match(match);
    }

    /** Correct an existing result: the assigned referee or the tournament's organizer (CORRECT_RESULTS). */
    @PutMapping
    public Views.MatchView correct(@PathVariable Long id, @Valid @RequestBody ScoreRequest req) {
        User user = currentUser.require(Permissions.CORRECT_RESULTS);
        Match match = find(id);
        boolean authorized = match.hasReferee(user) || currentUser.canManage(user, match.getRound().getTournament());
        if (!authorized) {
            throw new ForbiddenException("Only the match's referee or the tournament organizer can correct this result.");
        }
        if (match.getResult() == null) {
            throw DomainException.conflict("The match has no result to correct.");
        }
        match.getResult().correctScores(req.firstTeamScore(), req.secondTeamScore());
        competitionData.saveTournament(match.getRound().getTournament());
        return Views.match(match);
    }

    private Match find(Long id) {
        return competitionData.findMatch(id).orElseThrow(() -> NotFoundException.of("Match", id));
    }
}
