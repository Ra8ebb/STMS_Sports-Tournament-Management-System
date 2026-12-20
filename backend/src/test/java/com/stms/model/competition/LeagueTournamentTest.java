package com.stms.model.competition;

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

/** League (round robin): matchdays, standings, points, ranking, corrections and champion. */
class LeagueTournamentTest {

    private final Fixture f = new Fixture();

    @ParameterizedTest(name = "{0} teams")
    @ValueSource(ints = {2, 3, 4, 5, 6, 9})
    @DisplayName("Every pair of teams meets exactly once")
    void roundRobin(int n) {
        LeagueTournament league = f.league(f.singles, 32);
        List<Team> teams = f.readyTeams(league, n);
        league.generateFixtures(new Random(n));

        int expectedRounds = n % 2 == 0 ? n - 1 : n;
        assertThat(league.getRounds()).hasSize(expectedRounds);
        Set<Set<Team>> pairs = new HashSet<>();
        for (Round r : league.getRounds()) {
            assertThat(r.getMatches()).isNotEmpty();
            Set<Team> playingToday = new HashSet<>();
            for (Match m : r.getMatches()) {
                assertThat(pairs.add(Set.of(m.getFirstTeam(), m.getSecondTeam()))).isTrue();
                assertThat(playingToday.add(m.getFirstTeam())).isTrue();
                assertThat(playingToday.add(m.getSecondTeam())).isTrue();
            }
        }
        assertThat(pairs).hasSize(n * (n - 1) / 2);
        assertThat(league.getStandings()).hasSize(n).extracting(Standing::getTeam).containsExactlyInAnyOrderElementsOf(teams);
    }

    @Test
    @DisplayName("Scenario 29: a 1–1 draw gives each team 1 point and the standings are re-ranked")
    void drawGivesOnePoint() {
        LeagueTournament league = f.league(f.five, 4);
        f.readyTeams(league, 4);
        league.generateFixtures(new Random(1));
        Match m = league.getRounds().get(0).getMatches().get(0);
        f.play(m, 1, 1);

        Standing a = standing(league, m.getFirstTeam());
        Standing b = standing(league, m.getSecondTeam());
        assertThat(a.getDraws()).isEqualTo(1);
        assertThat(a.getPoints()).isEqualTo(1);
        assertThat(b.getPoints()).isEqualTo(1);
        assertThat(a.getPlayed()).isEqualTo(1);
    }

    @Test
    @DisplayName("Custom points (2/1/0) and ranking by points; correction recomputes the table")
    void pointsRankingAndCorrection() {
        LeagueTournament league = f.league(f.five, 4);
        league.setPoints(2, 1, 0);
        f.readyTeams(league, 4);
        league.generateFixtures(new Random(2));
        Match m = league.getRounds().get(0).getMatches().get(0);
        f.play(m, 3, 0);
        assertThat(league.getStandings().get(0).getTeam()).isEqualTo(m.getFirstTeam());
        assertThat(league.getStandings().get(0).getPoints()).isEqualTo(2);

        m.getResult().correctScores(0, 3);
        assertThat(standing(league, m.getFirstTeam()).getLosses()).isEqualTo(1);
        assertThat(standing(league, m.getFirstTeam()).getWins()).isZero();
        assertThat(league.getStandings().get(0).getTeam()).isEqualTo(m.getSecondTeam());
    }

    @Test
    @DisplayName("When every matchday is finished the leader becomes champion")
    void leagueChampion() {
        LeagueTournament league = f.league(f.five, 3);
        List<Team> teams = f.readyTeams(league, 3);
        league.generateFixtures(new Random(3));
        Team strongest = teams.get(0);
        for (Round r : league.getRounds()) {
            for (Match m : r.getMatches()) {
                boolean firstIsStrong = m.getFirstTeam().equals(strongest);
                boolean secondIsStrong = m.getSecondTeam().equals(strongest);
                f.play(m, firstIsStrong ? 2 : (secondIsStrong ? 0 : 1), secondIsStrong ? 2 : (firstIsStrong ? 0 : 1));
            }
        }
        assertThat(league.getChampion()).isEqualTo(strongest);
        assertThat(league.getStatus()).isEqualTo(TournamentStatus.COMPLETED);
        assertThat(standing(league, strongest).getRank()).isEqualTo(1);
    }

    @Test
    @DisplayName("Points must satisfy win > draw ≥ loss and cannot change after fixtures")
    void pointsValidation() {
        LeagueTournament league = f.league(f.five, 4);
        assertThatThrownBy(() -> league.setPoints(1, 1, 0)).hasMessageContaining("win > draw");
        assertThatThrownBy(() -> league.setPoints(-1, 0, 0)).hasMessageContaining("between 0 and 10");
        f.readyTeams(league, 2);
        league.generateFixtures();
        assertThatThrownBy(() -> league.setPoints(3, 1, 0)).hasMessageContaining("cannot be changed");
    }

    @Test
    @DisplayName("A cancelled league match counts as done and adds no outcome")
    void cancelledMatch() {
        LeagueTournament league = f.league(f.five, 4);
        f.readyTeams(league, 2);
        league.generateFixtures();
        Match only = league.getRounds().get(0).getMatches().get(0);
        only.setStatus(MatchStatus.CANCELLED);
        assertThat(league.getRounds().get(0).isFinished()).isTrue();
        assertThat(league.getStandings()).allSatisfy(s -> assertThat(s.getPlayed()).isZero());
    }

    private Standing standing(LeagueTournament league, Team team) {
        return league.getStandings().stream().filter(s -> s.getTeam().equals(team)).findFirst().orElseThrow();
    }
}
