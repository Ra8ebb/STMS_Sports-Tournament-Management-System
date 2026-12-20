package com.stms.model.competition;

import com.stms.model.DomainException;
import com.stms.model.organization.Venue;
import com.stms.model.user.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Match – one game between two teams (CRC card "Match", 8 responsibilities).
 * <p>
 * Associations: played between 0..2 Team (a knockout match may wait for winners of earlier
 * matches), played at 0..1 Venue, officiated by 0..* User, has 0..1 Result (composition),
 * feeds winner into 0..1 Match (self-association).
 */
@Entity
@Table(name = "matches")
public class Match {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "match_id")
    private Long matchId;

    /** Order of the match inside its round (technical, used for labels such as "Semi-final 2"). */
    @Column(nullable = false)
    private Integer position;

    @Column(name = "match_date")
    private LocalDate matchDate;

    @Column(name = "start_time")
    private LocalTime startTime;

    @Column(name = "end_time")
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MatchStatus status = MatchStatus.SCHEDULED;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "round_id", nullable = false)
    private Round round;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "first_team_id")
    private Team firstTeam;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "second_team_id")
    private Team secondTeam;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venue_id")
    private Venue venue;

    @ManyToMany
    @JoinTable(name = "match_referees",
            joinColumns = @JoinColumn(name = "match_id"),
            inverseJoinColumns = @JoinColumn(name = "referee_id"))
    @OrderBy("fullName ASC")
    private List<User> referees = new ArrayList<>();

    @OneToOne(mappedBy = "match", cascade = CascadeType.ALL, orphanRemoval = true)
    private Result result;

    /** Match feeds winner into 0..1 Match. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "next_match_id")
    private Match nextMatch;

    @Version
    private Long version;

    protected Match() {
    }

    Match(Round round, int position, Team firstTeam, Team secondTeam) {
        this.round = round;
        this.position = position;
        this.firstTeam = firstTeam;
        this.secondTeam = secondTeam;
    }

    // ================================================================ R2 schedule

    /**
     * R2 – send message to Venue to check that the slot is free, then set the schedule.
     * Returns false (and keeps the old schedule) when the slot is taken.
     */
    public boolean scheduleAt(Venue venue, LocalDate date, LocalTime startTime, LocalTime endTime) {
        requireSchedulable();
        if (venue == null || date == null || startTime == null || endTime == null) {
            throw DomainException.invalid("Venue, date, start time and end time are required.");
        }
        if (!endTime.isAfter(startTime)) {
            throw DomainException.invalid("The end time must be after the start time.");
        }
        if (!round.getTournament().getVenues().contains(venue)) {
            throw DomainException.invalid("The venue \"" + venue.getName() + "\" is not assigned to this tournament.");
        }
        Venue oldVenue = this.venue;
        LocalDate oldDate = this.matchDate;
        LocalTime oldStart = this.startTime;
        LocalTime oldEnd = this.endTime;
        // Clear our own slot so that the venue does not report a conflict with this match itself.
        this.matchDate = null;
        boolean free = venue.isSlotFree(date, startTime, endTime);
        if (!free) {
            this.matchDate = oldDate;
            return false;
        }
        if (oldVenue != null && !oldVenue.equals(venue)) {
            oldVenue.detachMatch(this);
        }
        this.venue = venue;
        this.matchDate = date;
        this.startTime = startTime;
        this.endTime = endTime;
        venue.attachMatch(this);
        boolean changed = oldDate != null && (!oldDate.equals(date) || !Objects.equals(oldStart, startTime)
                || !Objects.equals(oldEnd, endTime) || !Objects.equals(oldVenue, venue));
        notifyTeams((changed ? "Schedule change · " : "Match scheduled · ") + label() + " ("
                + teamsText() + ") on " + date + " at " + startTime + " – " + venue.getName() + ".");
        return true;
    }

    /** R2 – change its schedule at the current venue. */
    public boolean reschedule(LocalDate date, LocalTime startTime, LocalTime endTime) {
        if (venue == null) {
            throw DomainException.conflict("The match has no venue yet; schedule it first.");
        }
        return scheduleAt(venue, date, startTime, endTime);
    }

    private void requireSchedulable() {
        if (status != MatchStatus.SCHEDULED) {
            throw DomainException.conflict("Only a match that has not started can be scheduled or rescheduled.");
        }
    }

    // ================================================================ R3 status and referees

    /** R3 – change its status following SCHEDULED → IN_PROGRESS → FINISHED (or CANCELLED). */
    public void setStatus(MatchStatus newStatus) {
        if (newStatus == null) {
            throw DomainException.invalid("Status is required.");
        }
        switch (newStatus) {
            case IN_PROGRESS -> {
                if (status != MatchStatus.SCHEDULED) {
                    throw DomainException.conflict("Only a scheduled match can start.");
                }
                if (firstTeam == null || secondTeam == null) {
                    throw DomainException.conflict("Both teams must be known before the match can start.");
                }
                if (matchDate == null) {
                    throw DomainException.conflict("The match must be scheduled before it can start.");
                }
            }
            case FINISHED -> {
                if (status != MatchStatus.IN_PROGRESS) {
                    throw DomainException.conflict("Only a match in progress can be finished.");
                }
            }
            case CANCELLED -> {
                if (status == MatchStatus.FINISHED || status == MatchStatus.CANCELLED) {
                    throw DomainException.conflict("A finished or cancelled match cannot be cancelled.");
                }
                if (round.getTournament().isKnockout()) {
                    throw DomainException.conflict("Knockout matches cannot be cancelled: the winner is needed for the next round. Reschedule the match instead.");
                }
            }
            case SCHEDULED -> throw DomainException.conflict("A match cannot return to the scheduled state.");
        }
        this.status = newStatus;
        if (newStatus == MatchStatus.CANCELLED) {
            notifyTeams("Match cancelled · " + label() + " (" + teamsText() + ") has been cancelled.");
            round.reportFinishedMatch(this);
        }
    }

    /** R3 – add a referee. */
    public void addReferee(User referee) {
        if (hasReferee(referee)) {
            throw DomainException.conflict(referee.getFullName() + " is already a referee of this match.");
        }
        if (status == MatchStatus.FINISHED || status == MatchStatus.CANCELLED) {
            throw DomainException.conflict("Referees cannot be changed after the match has ended.");
        }
        referees.add(referee);
        referee.receiveNotification("Referee assignment · You officiate " + label() + " (" + teamsText()
                + ") in \"" + round.getTournament().getName() + "\".");
    }

    public void removeReferee(User referee) {
        if (!hasReferee(referee)) {
            throw DomainException.invalid(referee.getFullName() + " is not a referee of this match.");
        }
        if (result != null) {
            throw DomainException.conflict("The referee submitted a result and cannot be removed.");
        }
        referees.remove(referee);
    }

    /** R3 – report whether a referee is assigned. */
    public boolean hasReferee(User referee) {
        return referee != null && referees.contains(referee);
    }

    // ================================================================ R4 overlap

    /** R4 – report whether it overlaps a given time slot (cancelled or unscheduled matches never do). */
    public boolean overlaps(LocalDate date, LocalTime startTime, LocalTime endTime) {
        if (status == MatchStatus.CANCELLED || matchDate == null || !matchDate.equals(date)) {
            return false;
        }
        return this.startTime.isBefore(endTime) && startTime.isBefore(this.endTime);
    }

    // ================================================================ R5/R6 results

    /**
     * R5 – record a submitted result: the match must be finished and the referee assigned; the
     * Result validates itself and determines the winner. R6 – the match then reports itself to
     * its Round, which sends the result to the Tournament for processing.
     */
    public Result recordResult(User referee, Integer firstTeamScore, Integer secondTeamScore) {
        if (status != MatchStatus.FINISHED) {
            throw DomainException.conflict("A result can only be submitted for a finished match.");
        }
        if (!hasReferee(referee)) {
            throw DomainException.conflict("Only a referee assigned to this match can submit its result.");
        }
        if (result != null) {
            throw DomainException.conflict("A result was already submitted; correct it instead.");
        }
        Result newResult = new Result(this, referee, firstTeamScore, secondTeamScore);
        newResult.validateScores();
        newResult.determineWinner();
        this.result = newResult;
        notifyTeams("Result · " + label() + ": " + scoreText() + ".");
        round.reportFinishedMatch(this);
        return newResult;
    }

    /** R6 – after a result correction, report the match to its Round again. */
    public void resultCorrected() {
        notifyTeams("Result corrected · " + label() + ": " + scoreText() + ".");
        round.reportFinishedMatch(this);
    }

    // ================================================================ R7 knockout advancement

    /**
     * R7 – pass the winner to the next match. If the match was corrected, the previous winner
     * (the other team of this match) is replaced in the next match.
     */
    public void passWinnerToNext() {
        if (nextMatch == null || result == null || result.getWinner() == null) {
            return;
        }
        Team winner = result.getWinner();
        Team loser = winner.equals(firstTeam) ? secondTeam : firstTeam;
        nextMatch.replaceTeam(loser, winner);
    }

    /** R7 – accept a winner into an empty team slot. */
    public void acceptTeam(Team team) {
        if (team == null || team.equals(firstTeam) || team.equals(secondTeam)) {
            return;
        }
        if (firstTeam == null) {
            firstTeam = team;
        } else if (secondTeam == null) {
            secondTeam = team;
        } else {
            throw DomainException.conflict("Both team slots of " + label() + " are already filled.");
        }
        notifyTeams("Bracket update · " + team.getName() + " advances to " + label() + ".");
    }

    /**
     * Replaces a team in a slot (used when a corrected result changes the winner). Public on
     * purpose: the next match may be a lazy Hibernate proxy, which only intercepts public calls.
     */
    public void replaceTeam(Team oldTeam, Team newTeam) {
        if (oldTeam != null && oldTeam.equals(firstTeam)) {
            firstTeam = null;
        } else if (oldTeam != null && oldTeam.equals(secondTeam)) {
            secondTeam = null;
        }
        acceptTeam(newTeam);
    }

    // ================================================================ R8 notifications

    /** R8 – send message to each of its Teams to notify their members. */
    public void notifyTeams(String message) {
        if (firstTeam != null) firstTeam.notifyMembers(message);
        if (secondTeam != null) secondTeam.notifyMembers(message);
    }

    // ================================================================ helpers

    void feedWinnerInto(Match next) {
        this.nextMatch = next;
    }

    /** Human-readable label, e.g. "Semi-final 2", "Final" or "Matchday 3 · Match 1". */
    public String label() {
        int count = round.getMatches().size();
        if (round.getTournament().isKnockout()) {
            return count <= 1 ? round.getName() : round.getName() + " " + position;
        }
        return round.getName() + " · Match " + position;
    }

    public String teamsText() {
        return (firstTeam != null ? firstTeam.getName() : "TBD") + " vs " + (secondTeam != null ? secondTeam.getName() : "TBD");
    }

    private String scoreText() {
        return firstTeam.getName() + " " + result.getFirstTeamScore() + " – " + result.getSecondTeamScore()
                + " " + secondTeam.getName();
    }

    public boolean involves(Team team) {
        return team != null && (team.equals(firstTeam) || team.equals(secondTeam));
    }

    public Long getMatchId() { return matchId; }
    public Integer getPosition() { return position; }
    public LocalDate getMatchDate() { return matchDate; }
    public LocalTime getStartTime() { return startTime; }
    public LocalTime getEndTime() { return endTime; }
    public MatchStatus getStatus() { return status; }
    public Round getRound() { return round; }
    public Team getFirstTeam() { return firstTeam; }
    public Team getSecondTeam() { return secondTeam; }
    public Venue getVenue() { return venue; }
    public List<User> getReferees() { return Collections.unmodifiableList(referees); }
    public Result getResult() { return result; }
    public Match getNextMatch() { return nextMatch; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Match other)) return false;
        return matchId != null && matchId.equals(other.getMatchId());
    }

    @Override
    public int hashCode() {
        return Match.class.hashCode();
    }
}
