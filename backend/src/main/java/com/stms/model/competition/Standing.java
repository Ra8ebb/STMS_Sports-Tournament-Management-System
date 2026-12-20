package com.stms.model.competition;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Standing – one team's row in a league table (CRC card "Standing").
 * {@code played} and {@code points} are derived attributes (/played, /points).
 * Composition: LeagueTournament ranks 0..* Standing; Standing belongs to 1 Team.
 */
@Entity
@Table(name = "standings")
public class Standing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "standing_id")
    private Long standingId;

    @Column(nullable = false)
    private Integer wins = 0;

    @Column(nullable = false)
    private Integer draws = 0;

    @Column(nullable = false)
    private Integer losses = 0;

    @Column(name = "standing_rank", nullable = false)
    private Integer rank = 0;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "league_id", nullable = false)
    private LeagueTournament league;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    protected Standing() {
    }

    Standing(LeagueTournament league, Team team) {
        this.league = league;
        this.team = team;
    }

    /** R2 – add a match outcome. */
    public void addOutcome(MatchOutcome outcome) {
        switch (outcome) {
            case WIN -> wins++;
            case DRAW -> draws++;
            case LOSS -> losses++;
        }
    }

    /** R3 – set its rank. */
    public void setRank(Integer rank) {
        this.rank = rank;
    }

    /**
     * Implementation-level helper (documented in UML_IMPLEMENTATION_MAPPING.md): clears the
     * outcomes so that the league can re-apply all results after a correction.
     */
    void reset() {
        wins = 0;
        draws = 0;
        losses = 0;
    }

    /** Derived attribute /played. */
    public int getPlayed() {
        return wins + draws + losses;
    }

    /** Derived attribute /points, using the league's points for win, draw and loss. */
    public int getPoints() {
        return wins * league.getPointsForWin() + draws * league.getPointsForDraw() + losses * league.getPointsForLoss();
    }

    public Long getStandingId() { return standingId; }
    public Integer getWins() { return wins; }
    public Integer getDraws() { return draws; }
    public Integer getLosses() { return losses; }
    public Integer getRank() { return rank; }
    public LeagueTournament getLeague() { return league; }
    public Team getTeam() { return team; }
}
