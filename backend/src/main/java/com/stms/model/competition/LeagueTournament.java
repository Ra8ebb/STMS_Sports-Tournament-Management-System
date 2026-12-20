package com.stms.model.competition;

import com.stms.model.DomainException;
import com.stms.model.organization.Faculty;
import com.stms.model.organization.Sport;
import com.stms.model.organization.University;
import com.stms.model.user.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * LeagueTournament – round robin (CRC card "LeagueTournament").
 * Teams play each other once; points and standings determine the ranking and the winner.
 */
@Entity
@DiscriminatorValue("LEAGUE")
public class LeagueTournament extends Tournament {

    @Column(name = "points_for_win")
    private Integer pointsForWin = 3;

    @Column(name = "points_for_draw")
    private Integer pointsForDraw = 1;

    @Column(name = "points_for_loss")
    private Integer pointsForLoss = 0;

    /** LeagueTournament ranks 0..* Standing (composition). */
    @OneToMany(mappedBy = "league", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("rank ASC")
    private List<Standing> standings = new ArrayList<>();

    protected LeagueTournament() {
    }

    public LeagueTournament(String name, String description, Sport sport, University hostUniversity,
                            Faculty limitedToFaculty, User organizer) {
        super(name, description, sport, hostUniversity, limitedToFaculty, organizer);
    }

    /** R1 – know (and configure) points for win, draw and loss. */
    public void setPoints(Integer win, Integer draw, Integer loss) {
        if (hasFixtures()) {
            throw DomainException.conflict("Points cannot be changed after fixtures are generated.");
        }
        if (win == null || draw == null || loss == null || win < 0 || draw < 0 || loss < 0 || win > 10 || draw > 10 || loss > 10) {
            throw DomainException.invalid("Points must be whole numbers between 0 and 10.");
        }
        if (!(win > draw && draw >= loss)) {
            throw DomainException.invalid("Points must satisfy win > draw ≥ loss.");
        }
        this.pointsForWin = win;
        this.pointsForDraw = draw;
        this.pointsForLoss = loss;
    }

    /**
     * R2 – generate rounds (matchdays) of round-robin matches with the circle method: every team
     * meets every other team exactly once. With an odd number of teams, one team rests each matchday.
     */
    @Override
    public void generateFixtures() {
        generateFixtures(new Random());
    }

    public void generateFixtures(Random random) {
        List<Team> teams = new ArrayList<>(prepareFixtureGeneration());
        Collections.shuffle(teams, random);
        if (teams.size() % 2 == 1) {
            teams.add(null); // bye
        }
        int n = teams.size();
        for (int day = 0; day < n - 1; day++) {
            Round round = addRound(day + 1, "Matchday " + (day + 1));
            for (int i = 0; i < n / 2; i++) {
                Team home = teams.get(i);
                Team away = teams.get(n - 1 - i);
                if (home == null || away == null) {
                    continue;
                }
                if (day % 2 == 1 && i == 0) {
                    round.addMatch(away, home);
                } else {
                    round.addMatch(home, away);
                }
            }
            // rotate all but the first team
            Team last = teams.remove(n - 1);
            teams.add(1, last);
        }
        for (Team team : participatingTeams()) {
            standings.add(new Standing(this, team));
        }
        rerankStandings();
        setStatus(TournamentStatus.IN_PROGRESS);
        announce("Fixtures generated: " + participatingTeams().size() + " teams, " + (n - 1) + " matchday(s).");
    }

    /**
     * R3 – process a result: send message to each Standing to add the outcome. All results are
     * re-applied so that corrections and cancellations are reflected exactly, then the standings
     * are re-ranked. When every matchday is finished, the leader becomes champion.
     */
    @Override
    public void processResult(Match match) {
        standings.forEach(Standing::reset);
        for (Round round : getRounds()) {
            for (Match m : round.getMatches()) {
                if (m.getStatus() != MatchStatus.FINISHED || m.getResult() == null) {
                    continue;
                }
                Team winner = m.getResult().getWinner();
                Standing first = standingOf(m.getFirstTeam());
                Standing second = standingOf(m.getSecondTeam());
                if (winner == null) {
                    first.addOutcome(MatchOutcome.DRAW);
                    second.addOutcome(MatchOutcome.DRAW);
                } else if (winner.equals(m.getFirstTeam())) {
                    first.addOutcome(MatchOutcome.WIN);
                    second.addOutcome(MatchOutcome.LOSS);
                } else {
                    first.addOutcome(MatchOutcome.LOSS);
                    second.addOutcome(MatchOutcome.WIN);
                }
            }
        }
        rerankStandings();
        boolean allDone = getRounds().stream().allMatch(Round::isFinished);
        if (allDone && !standings.isEmpty()) {
            Team leader = standings.get(0).getTeam();
            boolean correction = getChampion() != null;
            if (!leader.equals(getChampion())) {
                setChampion(leader);
                if (getStatus() == TournamentStatus.IN_PROGRESS) {
                    setStatus(TournamentStatus.COMPLETED);
                }
                announce((correction ? "Champion corrected: " : "League winner: ") + leader.getName() + "!");
            }
        }
    }

    /** R4 – re-rank its standings: points, then wins, then fewer losses, then team name. */
    public void rerankStandings() {
        standings.sort(Comparator.comparingInt(Standing::getPoints).reversed()
                .thenComparing(Comparator.comparingInt(Standing::getWins).reversed())
                .thenComparingInt(Standing::getLosses)
                .thenComparing(s -> s.getTeam().getName()));
        for (int i = 0; i < standings.size(); i++) {
            standings.get(i).setRank(i + 1);
        }
    }

    private Standing standingOf(Team team) {
        return standings.stream().filter(s -> s.getTeam().equals(team)).findFirst()
                .orElseThrow(() -> DomainException.conflict("No standing exists for " + team.getName() + "."));
    }

    @Override
    public String formatName() {
        return "League";
    }

    @Override
    public boolean isKnockout() {
        return false;
    }

    public Integer getPointsForWin() { return pointsForWin; }
    public Integer getPointsForDraw() { return pointsForDraw; }
    public Integer getPointsForLoss() { return pointsForLoss; }
    public List<Standing> getStandings() { return Collections.unmodifiableList(standings); }
}
