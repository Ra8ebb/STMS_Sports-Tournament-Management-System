package com.stms.model.competition;

import com.stms.model.organization.Faculty;
import com.stms.model.organization.Sport;
import com.stms.model.organization.University;
import com.stms.model.user.User;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * KnockoutTournament – single elimination (CRC card "KnockoutTournament").
 * The loser of a match is eliminated; the winner advances until a champion is determined.
 */
@Entity
@DiscriminatorValue("KNOCKOUT")
public class KnockoutTournament extends Tournament {

    protected KnockoutTournament() {
    }

    public KnockoutTournament(String name, String description, Sport sport, University hostUniversity,
                              Faculty limitedToFaculty, User organizer) {
        super(name, description, sport, hostUniversity, limitedToFaculty, organizer);
    }

    /**
     * R1 – generate rounds of knockout matches, linking each match to the match its winner feeds
     * into. The draw is random. When the number of teams is not a power of two, the bracket is
     * padded to the next power of two and the first teams drawn receive a bye: they enter the
     * second round directly, so every first-round match has two real teams.
     */
    @Override
    public void generateFixtures() {
        generateFixtures(new Random());
    }

    public void generateFixtures(Random random) {
        List<Team> teams = new ArrayList<>(prepareFixtureGeneration());
        Collections.shuffle(teams, random);
        int n = teams.size();
        int size = Integer.highestOneBit(n);
        if (size < n) {
            size <<= 1;
        }
        int roundCount = Integer.numberOfTrailingZeros(size);
        int byes = size - n;

        // Build rounds from the final backwards so that every match knows its next match.
        List<List<Match>> matchesPerRound = new ArrayList<>();
        List<Round> roundObjects = new ArrayList<>();
        for (int r = 1; r <= roundCount; r++) {
            int matchesInRound = size >> r;
            roundObjects.add(addRound(r, roundName(matchesInRound)));
            matchesPerRound.add(new ArrayList<>());
        }
        // Rounds 2..k: create all matches with empty slots.
        for (int r = roundCount; r >= 2; r--) {
            int matchesInRound = size >> r;
            Round round = roundObjects.get(r - 1);
            for (int j = 0; j < matchesInRound; j++) {
                Match m = round.addMatch(null, null);
                matchesPerRound.get(r - 1).add(m);
            }
        }
        for (int r = 2; r < roundCount; r++) {
            List<Match> current = matchesPerRound.get(r - 1);
            List<Match> next = matchesPerRound.get(r);
            for (int j = 0; j < current.size(); j++) {
                current.get(j).feedWinnerInto(next.get(j / 2));
            }
        }
        // Round 1: slot j either is a bye (team goes directly to round 2) or a real match.
        Round first = roundObjects.get(0);
        int t = 0;
        for (int j = 0; j < size / 2; j++) {
            Match target = roundCount >= 2 ? matchesPerRound.get(1).get(j / 2) : null;
            if (j < byes) {
                target.acceptTeam(teams.get(t++));
            } else {
                Match m = first.addMatch(teams.get(t++), teams.get(t++));
                if (target != null) {
                    m.feedWinnerInto(target);
                }
            }
        }
        setStatus(TournamentStatus.IN_PROGRESS);
        announce("Fixtures generated: " + n + " teams, " + roundCount + " round(s). Check the bracket for your matches.");
    }

    static String roundName(int matchesInRound) {
        return switch (matchesInRound) {
            case 1 -> "Final";
            case 2 -> "Semi-final";
            case 4 -> "Quarter-final";
            default -> "Round of " + (matchesInRound * 2);
        };
    }

    /** R2 – process a result: send message to the Round of the finished match to advance its winner. */
    @Override
    public void processResult(Match match) {
        match.getRound().advanceWinner(match);
        checkFinalAndSetChampion();
    }

    /** R3 – send message to the final Round to check it is finished, then set the champion. */
    public void checkFinalAndSetChampion() {
        Round fin = finalRound();
        if (fin == null || !fin.isFinished()) {
            return;
        }
        Match finalMatch = fin.getMatches().get(0);
        if (finalMatch.getResult() == null) {
            return;
        }
        Team winner = finalMatch.getResult().getWinner();
        boolean correction = getChampion() != null;
        if (winner == null || winner.equals(getChampion())) {
            return;
        }
        setChampion(winner);
        if (getStatus() == TournamentStatus.IN_PROGRESS) {
            setStatus(TournamentStatus.COMPLETED);
        }
        announce((correction ? "Champion corrected: " : "Champion: ") + winner.getName() + " wins \"" + getName() + "\"!");
    }

    @Override
    public String formatName() {
        return "Knockout";
    }

    @Override
    public boolean isKnockout() {
        return true;
    }
}
