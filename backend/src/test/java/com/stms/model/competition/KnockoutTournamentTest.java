package com.stms.model.competition;

import com.stms.model.DomainException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Knockout (single elimination): bracket generation, advancement, champion and corrections. */
class KnockoutTournamentTest {

    private final Fixture f = new Fixture();

    @Test
    @DisplayName("4 teams: semi-finals feed the final; the final has no next match")
    void fourTeamBracket() {
        KnockoutTournament cup = f.knockout(f.five, 4);
        f.readyTeams(cup, 4);
        cup.generateFixtures(new Random(1));

        assertThat(cup.getRounds()).extracting(Round::getName).containsExactly("Semi-final", "Final");
        assertThat(cup.getStatus()).isEqualTo(TournamentStatus.IN_PROGRESS);
        Match fin = cup.getRounds().get(1).getMatches().get(0);
        assertThat(cup.getRounds().get(0).getMatches()).allSatisfy(m -> {
            assertThat(m.getNextMatch()).isSameAs(fin);
            assertThat(m.getFirstTeam()).isNotNull();
            assertThat(m.getSecondTeam()).isNotNull();
        });
        assertThat(fin.getNextMatch()).isNull();
        assertThat(fin.getFirstTeam()).isNull();
    }

    @ParameterizedTest(name = "{0} teams")
    @ValueSource(ints = {2, 3, 5, 6, 7, 8, 11, 16})
    @DisplayName("Any number of teams: every team appears exactly once; byes go straight to round 2")
    void anyTeamCount(int n) {
        KnockoutTournament cup = f.knockout(f.singles, 32);
        List<Team> teams = f.readyTeams(cup, n);
        cup.generateFixtures(new Random(n));

        int size = Integer.highestOneBit(n) < n ? Integer.highestOneBit(n) * 2 : n;
        assertThat(cup.getRounds()).hasSize(Integer.numberOfTrailingZeros(size));
        Set<Team> seen = new HashSet<>();
        for (Round r : cup.getRounds().subList(0, Math.min(2, cup.getRounds().size()))) {
            for (Match m : r.getMatches()) {
                if (m.getFirstTeam() != null) assertThat(seen.add(m.getFirstTeam())).isTrue();
                if (m.getSecondTeam() != null) assertThat(seen.add(m.getSecondTeam())).isTrue();
            }
        }
        // round-1 matches always have two real teams
        assertThat(cup.getRounds().get(0).getMatches()).allSatisfy(m ->
                assertThat(m.getFirstTeam() != null && m.getSecondTeam() != null).isTrue());
        if (n > 2) {
            // every team is either in round 1 or got a bye into round 2
            assertThat(seen).containsExactlyInAnyOrderElementsOf(teams);
        }
    }

    @Test
    @DisplayName("Winners advance; when the final is played the champion is set and the tournament completes")
    void championIsDetermined() {
        KnockoutTournament cup = f.knockout(f.five, 4);
        f.readyTeams(cup, 4);
        cup.generateFixtures(new Random(2));
        Match sf1 = cup.getRounds().get(0).getMatches().get(0);
        Match sf2 = cup.getRounds().get(0).getMatches().get(1);
        Match fin = cup.getRounds().get(1).getMatches().get(0);

        f.play(sf1, 3, 1);
        assertThat(fin.getFirstTeam()).isEqualTo(sf1.getFirstTeam());
        f.play(sf2, 0, 2);
        assertThat(fin.getSecondTeam()).isEqualTo(sf2.getSecondTeam());
        assertThat(cup.getChampion()).isNull();

        f.play(fin, 2, 1);
        assertThat(cup.getChampion()).isEqualTo(sf1.getFirstTeam());
        assertThat(cup.getStatus()).isEqualTo(TournamentStatus.COMPLETED);
        // members of the champion received the announcement
        assertThat(sf1.getFirstTeam().getMembers().get(0).getNotifications().get(0)).contains("Champion");
    }

    @Test
    @DisplayName("Exception 10: correcting a semi-final result replaces the finalist")
    void correctionUpdatesBracket() {
        KnockoutTournament cup = f.knockout(f.five, 4);
        f.readyTeams(cup, 4);
        cup.generateFixtures(new Random(3));
        Match sf1 = cup.getRounds().get(0).getMatches().get(0);
        Match fin = cup.getRounds().get(1).getMatches().get(0);
        f.play(sf1, 3, 1);
        assertThat(fin.involves(sf1.getFirstTeam())).isTrue();

        sf1.getResult().correctScores(1, 3);

        assertThat(sf1.getResult().getWinner()).isEqualTo(sf1.getSecondTeam());
        assertThat(fin.involves(sf1.getSecondTeam())).isTrue();
        assertThat(fin.involves(sf1.getFirstTeam())).isFalse();
    }

    @Test
    @DisplayName("A correction is refused once the next match has a result")
    void correctionAfterNextMatchIsRefused() {
        KnockoutTournament cup = f.knockout(f.five, 4);
        f.readyTeams(cup, 4);
        cup.generateFixtures(new Random(4));
        Match sf1 = cup.getRounds().get(0).getMatches().get(0);
        Match sf2 = cup.getRounds().get(0).getMatches().get(1);
        f.play(sf1, 1, 0);
        f.play(sf2, 1, 0);
        f.play(cup.getRounds().get(1).getMatches().get(0), 1, 0);

        assertThatThrownBy(() -> sf1.getResult().correctScores(0, 1))
                .isInstanceOf(DomainException.class).hasMessageContaining("already has a result");
    }

    @Test
    @DisplayName("Exception 9: negative scores and knockout draws are invalid")
    void invalidScores() {
        KnockoutTournament cup = f.knockout(f.five, 4);
        f.readyTeams(cup, 4);
        cup.generateFixtures(new Random(5));
        Match sf1 = cup.getRounds().get(0).getMatches().get(0);
        sf1.scheduleAt(f.field, java.time.LocalDate.now().plusDays(3), java.time.LocalTime.of(10, 0), java.time.LocalTime.of(11, 0));
        sf1.addReferee(f.ref);
        sf1.setStatus(MatchStatus.IN_PROGRESS);
        sf1.setStatus(MatchStatus.FINISHED);

        assertThatThrownBy(() -> sf1.recordResult(f.ref, -1, 2)).hasMessageContaining("negative");
        assertThatThrownBy(() -> sf1.recordResult(f.ref, 2, 2)).hasMessageContaining("draw");
        assertThat(sf1.getResult()).isNull();
        sf1.recordResult(f.ref, 2, 1);
        assertThat(sf1.getResult().getWinner()).isEqualTo(sf1.getFirstTeam());
    }

    @Test
    @DisplayName("A result needs a finished match and an assigned referee; knockout matches cannot be cancelled")
    void resultPreconditions() {
        KnockoutTournament cup = f.knockout(f.five, 4);
        f.readyTeams(cup, 4);
        cup.generateFixtures(new Random(6));
        Match sf1 = cup.getRounds().get(0).getMatches().get(0);
        assertThatThrownBy(() -> sf1.recordResult(f.ref, 1, 0)).hasMessageContaining("finished");
        assertThatThrownBy(() -> sf1.setStatus(MatchStatus.IN_PROGRESS)).hasMessageContaining("scheduled");
        assertThatThrownBy(() -> sf1.setStatus(MatchStatus.CANCELLED)).hasMessageContaining("cannot be cancelled");
        sf1.scheduleAt(f.field, java.time.LocalDate.now().plusDays(3), java.time.LocalTime.of(10, 0), java.time.LocalTime.of(11, 0));
        sf1.setStatus(MatchStatus.IN_PROGRESS);
        sf1.setStatus(MatchStatus.FINISHED);
        assertThatThrownBy(() -> sf1.recordResult(f.ref, 1, 0)).hasMessageContaining("referee");
    }

    @Test
    @DisplayName("Fixtures need closed registration, two approved teams, and can be generated only once")
    void fixturePreconditions() {
        KnockoutTournament cup = f.knockout(f.five, 4);
        assertThatThrownBy(cup::generateFixtures).hasMessageContaining("Close the registration");
        cup.setStatus(TournamentStatus.REGISTRATION_CLOSED);
        assertThatThrownBy(cup::generateFixtures).hasMessageContaining("At least two");
        cup.setStatus(TournamentStatus.REGISTRATION_OPEN);
        f.readyTeams(cup, 2);
        cup.generateFixtures();
        assertThatThrownBy(cup::generateFixtures).hasMessageContaining("already been generated");
    }
}
