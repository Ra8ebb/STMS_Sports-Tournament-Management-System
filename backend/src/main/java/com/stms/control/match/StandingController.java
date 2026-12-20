package com.stms.control.match;

import com.stms.control.support.NotFoundException;
import com.stms.control.support.Views;
import com.stms.model.competition.CompetitionData;
import com.stms.model.competition.LeagueTournament;
import com.stms.model.competition.Tournament;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * StandingController (MatchControl component): league standings (public). Knockout brackets
 * are read through ScheduleController's rounds endpoint.
 */
@RestController
@RequestMapping("/api/tournaments/{id}/standings")
@Transactional(readOnly = true)
public class StandingController {

    private final CompetitionData competitionData;

    public StandingController(CompetitionData competitionData) {
        this.competitionData = competitionData;
    }

    @GetMapping
    public List<Views.StandingView> standings(@PathVariable Long id) {
        Tournament t = competitionData.findTournament(id).orElseThrow(() -> NotFoundException.of("Tournament", id));
        if (!(org.hibernate.Hibernate.unproxy(t) instanceof LeagueTournament league)) {
            return List.of();
        }
        return league.getStandings().stream().map(Views::standing).toList();
    }
}
