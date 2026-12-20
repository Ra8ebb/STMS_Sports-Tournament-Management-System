package com.stms.model.competition;

import com.stms.model.DomainException;
import com.stms.model.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * TeamInvitation – an invitation from a team to a user (CRC card "TeamInvitation").
 */
@Entity
@Table(name = "team_invitations")
public class TeamInvitation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "invitation_id")
    private Long invitationId;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InvitationStatus status = InvitationStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invited_user_id", nullable = false)
    private User invitedUser;

    protected TeamInvitation() {
    }

    TeamInvitation(Team team, User invitedUser) {
        this.team = team;
        this.invitedUser = invitedUser;
    }

    /** R2 – send message to the invited User to receive a team-invitation notification. */
    public void send() {
        this.sentAt = LocalDateTime.now();
        this.status = InvitationStatus.PENDING;
        String from = team.getCaptain() != null ? team.getCaptain().getFullName() : "A team";
        invitedUser.receiveNotification("Team invitation · " + from + " invited you to join \""
                + team.getName() + "\" (" + team.getSport().getName() + ").");
    }

    /** R3 – accept: send message to Team to add the User. */
    public void accept() {
        requirePending();
        team.addMember(invitedUser);
        status = InvitationStatus.ACCEPTED;
        team.notifyMembers("Team update · " + invitedUser.getFullName() + " joined \"" + team.getName() + "\".");
    }

    /** R3 – decline: the team keeps its open place. */
    public void decline() {
        requirePending();
        status = InvitationStatus.DECLINED;
        if (team.getCaptain() != null) {
            team.getCaptain().receiveNotification("Team update · " + invitedUser.getFullName()
                    + " declined the invitation to \"" + team.getName() + "\".");
        }
    }

    private void requirePending() {
        if (status != InvitationStatus.PENDING) {
            throw DomainException.conflict("This invitation has already been answered.");
        }
    }

    public Long getInvitationId() {
        return invitationId;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public InvitationStatus getStatus() {
        return status;
    }

    public Team getTeam() {
        return team;
    }

    public User getInvitedUser() {
        return invitedUser;
    }
}
