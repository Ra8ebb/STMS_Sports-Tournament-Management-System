package com.stms.model.competition;

import com.stms.model.DomainException;
import com.stms.model.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Result – the score of a finished match (CRC card "Result").
 * Associations: belongs to exactly one Match (composition), submitted by 1 User, winner 0..1 Team
 * (no winner = draw, allowed only in a league).
 */
@Entity
@Table(name = "results")
public class Result {

    public static final int MAX_SCORE = 999;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "result_id")
    private Long resultId;

    @Column(name = "first_team_score", nullable = false)
    private Integer firstTeamScore;

    @Column(name = "second_team_score", nullable = false)
    private Integer secondTeamScore;

    @Column(name = "submitted_at", nullable = false)
    private LocalDateTime submittedAt;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false, unique = true)
    private Match match;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submitted_by_id", nullable = false)
    private User submittedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "winner_team_id")
    private Team winner;

    protected Result() {
    }

    Result(Match match, User submittedBy, Integer firstTeamScore, Integer secondTeamScore) {
        this.match = match;
        this.submittedBy = submittedBy;
        this.firstTeamScore = firstTeamScore;
        this.secondTeamScore = secondTeamScore;
        this.submittedAt = LocalDateTime.now();
    }

    /** R2 – validate the scores: whole numbers 0..999, and no draw in a knockout match. */
    public boolean validateScores() {
        validate(firstTeamScore, secondTeamScore);
        return true;
    }

    private void validate(Integer first, Integer second) {
        if (first == null || second == null) {
            throw DomainException.invalid("Both scores are required.");
        }
        if (first < 0 || second < 0) {
            throw DomainException.invalid("Scores cannot be negative.");
        }
        if (first > MAX_SCORE || second > MAX_SCORE) {
            throw DomainException.invalid("Scores cannot exceed " + MAX_SCORE + ".");
        }
        if (first.equals(second) && match.getRound().getTournament().isKnockout()) {
            throw DomainException.invalid("A knockout match needs a winner; a draw is not a valid result.");
        }
    }

    /** R3 – determine the winner (null for a draw). */
    public Team determineWinner() {
        if (firstTeamScore > secondTeamScore) {
            winner = match.getFirstTeam();
        } else if (secondTeamScore > firstTeamScore) {
            winner = match.getSecondTeam();
        } else {
            winner = null;
        }
        return winner;
    }

    /**
     * R4 – correct its scores and send message to its Match to process the change. In a knockout,
     * a correction is refused once the next match already has a result.
     */
    public void correctScores(Integer firstTeamScore, Integer secondTeamScore) {
        validate(firstTeamScore, secondTeamScore);
        Match next = match.getNextMatch();
        if (next != null && next.getResult() != null) {
            throw DomainException.conflict("The next match (" + next.label()
                    + ") already has a result, so this result can no longer be corrected.");
        }
        this.firstTeamScore = firstTeamScore;
        this.secondTeamScore = secondTeamScore;
        this.submittedAt = LocalDateTime.now();
        determineWinner();
        match.resultCorrected();
    }

    public Long getResultId() { return resultId; }
    public Integer getFirstTeamScore() { return firstTeamScore; }
    public Integer getSecondTeamScore() { return secondTeamScore; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public Match getMatch() { return match; }
    public User getSubmittedBy() { return submittedBy; }
    public Team getWinner() { return winner; }
}
