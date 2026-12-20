package com.stms.model.competition;

import jakarta.persistence.CascadeType;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * TeamRegistration – a registration of a team (CRC card "TeamRegistration").
 * Association: TeamRegistration registers 1 Team.
 */
@Entity
@DiscriminatorValue("TEAM")
public class TeamRegistration extends Registration {

    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.PERSIST)
    @JoinColumn(name = "team_id")
    private Team team;

    protected TeamRegistration() {
    }

    TeamRegistration(Tournament tournament, Team team) {
        super(tournament);
        this.team = team;
    }

    /** R2 – send message to the Team to notify its members of the confirmation. */
    @Override
    public void sendConfirmation() {
        team.notifyMembers(confirmationText().replace("Registration · ", "Registration · Team \"" + team.getName() + "\": "));
    }

    public Team getTeam() {
        return team;
    }
}
