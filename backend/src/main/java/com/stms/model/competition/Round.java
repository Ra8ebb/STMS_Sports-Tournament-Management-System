package com.stms.model.competition;

import com.stms.model.organization.Venue;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Round – a round of a tournament, e.g. "Semi-final" or "Matchday 2" (CRC card "Round").
 * Composition: Tournament consists of Round; Round contains 1..* Match.
 */
@Entity
@Table(name = "rounds")
public class Round {

    /** Scheduling grid used by {@link #scheduleMatches(Venue, LocalDate)}. */
    public static final LocalTime FIRST_KICK_OFF = LocalTime.of(10, 0);
    public static final LocalTime LAST_KICK_OFF = LocalTime.of(20, 0);
    public static final int MATCH_MINUTES = 90;
    public static final int SLOT_MINUTES = 120;
    private static final int MAX_DAYS_SEARCHED = 60;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "round_id")
    private Long roundId;

    @Column(name = "round_number", nullable = false)
    private Integer roundNumber;

    @Column(nullable = false, length = 60)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tournament_id", nullable = false)
    private Tournament tournament;

    @OneToMany(mappedBy = "round", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<Match> matches = new ArrayList<>();

    protected Round() {
    }

    Round(Tournament tournament, int roundNumber, String name) {
        this.tournament = tournament;
        this.roundNumber = roundNumber;
        this.name = name;
    }

    Match addMatch(Team firstTeam, Team secondTeam) {
        Match match = new Match(this, matches.size() + 1, firstTeam, secondTeam);
        matches.add(match);
        return match;
    }

    /**
     * R2 – send message to each unscheduled Match to schedule itself at the venue, from
     * {@code date} on: two-hour slots between 10:00 and 20:00, moving to the next day when the
     * venue is fully booked. Returns the day of the last match scheduled (null if none).
     */
    public LocalDate scheduleMatches(Venue venue, LocalDate date) {
        LocalDate day = date;
        LocalTime slot = FIRST_KICK_OFF;
        LocalDate last = null;
        for (Match match : matches) {
            if (match.getMatchDate() != null || match.getStatus() != MatchStatus.SCHEDULED) {
                continue;
            }
            int searched = 0;
            while (!match.scheduleAt(venue, day, slot, slot.plusMinutes(MATCH_MINUTES))) {
                slot = slot.plusMinutes(SLOT_MINUTES);
                if (slot.isAfter(LAST_KICK_OFF)) {
                    slot = FIRST_KICK_OFF;
                    day = day.plusDays(1);
                    if (++searched > MAX_DAYS_SEARCHED) {
                        throw com.stms.model.DomainException.conflict("No free slot found at \"" + venue.getName()
                                + "\" in the next " + MAX_DAYS_SEARCHED + " days.");
                    }
                }
            }
            last = day;
            slot = slot.plusMinutes(SLOT_MINUTES);
            if (slot.isAfter(LAST_KICK_OFF)) {
                slot = FIRST_KICK_OFF;
                day = day.plusDays(1);
            }
        }
        return last;
    }

    /** R3 – report whether all its matches are finished (cancelled matches count as done). */
    public boolean isFinished() {
        return !matches.isEmpty() && matches.stream()
                .allMatch(m -> m.getStatus() == MatchStatus.FINISHED || m.getStatus() == MatchStatus.CANCELLED);
    }

    /** R4 – send message to its Tournament to process a finished match's result. */
    public void reportFinishedMatch(Match match) {
        tournament.processResult(match);
    }

    /** R5 – send message to a finished Match to pass its winner to the next Match (Knockout). */
    public void advanceWinner(Match match) {
        match.passWinnerToNext();
    }

    public Long getRoundId() {
        return roundId;
    }

    public Integer getRoundNumber() {
        return roundNumber;
    }

    public String getName() {
        return name;
    }

    public Tournament getTournament() {
        return tournament;
    }

    public List<Match> getMatches() {
        return Collections.unmodifiableList(matches);
    }
}
