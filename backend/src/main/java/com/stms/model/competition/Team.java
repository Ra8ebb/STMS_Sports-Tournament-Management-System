package com.stms.model.competition;

import com.stms.model.DomainException;
import com.stms.model.organization.Sport;
import com.stms.model.user.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Team – a team of users with one captain (CRC card "Team").
 * Associations: plays 1 Sport, captained by 0..1 User (formed teams have no captain),
 * User member of Team (1..* members), issues 0..* TeamInvitation.
 */
@Entity
@Table(name = "teams")
public class Team {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "team_id")
    private Long teamId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "open_places", nullable = false)
    private Integer openPlaces = 0;

    @Column(name = "formed_automatically", nullable = false)
    private Boolean formedAutomatically = false;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sport_id", nullable = false)
    private Sport sport;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "captain_id")
    private User captain;

    @ManyToMany
    @JoinTable(name = "team_members",
            joinColumns = @JoinColumn(name = "team_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id"))
    @OrderBy("fullName ASC")
    private List<User> members = new ArrayList<>();

    @OneToMany(mappedBy = "team", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<TeamInvitation> invitations = new ArrayList<>();

    @Version
    private Long version;

    protected Team() {
    }

    /**
     * R1 – «create» Team(name, sport, captain): the creating user becomes captain and first member.
     * A null captain is used only by automatic team formation.
     */
    public Team(String name, Sport sport, User captain) {
        rename(name);
        if (sport == null) {
            throw DomainException.invalid("A team must play a sport.");
        }
        this.sport = sport;
        this.captain = captain;
        if (captain != null) {
            members.add(captain);
        }
    }

    static Team formAutomatically(String name, Sport sport, List<User> players) {
        Team team = new Team(name, sport, null);
        team.formedAutomatically = true;
        team.members.addAll(players);
        return team;
    }

    public void rename(String name) {
        if (name == null || name.isBlank() || name.trim().length() > 120) {
            throw DomainException.invalid("Team name is required (max 120 characters).");
        }
        this.name = name.trim();
    }

    /**
     * R3 – send message to Sport to get the team size and check its own size:
     * at least one member, no more members than the team size, and members + open places
     * equal to the team size.
     */
    public boolean checkSize() {
        int teamSize = sport.getTeamSize();
        return !members.isEmpty() && members.size() <= teamSize && members.size() + openPlaces == teamSize;
    }

    /** R4 – add a member. Returns false when the user is already a member. Fills an open place. */
    public boolean addMember(User user) {
        if (isMember(user)) {
            return false;
        }
        if (members.size() >= sport.getTeamSize()) {
            throw DomainException.conflict("The team \"" + name + "\" is already full.");
        }
        members.add(user);
        if (openPlaces > 0) {
            openPlaces--;
        }
        return true;
    }

    /** R4 – remove a member. The captain cannot be removed (the captain disbands the team instead). */
    public void removeMember(User user) {
        if (!isMember(user)) {
            throw DomainException.invalid(user.getFullName() + " is not a member of this team.");
        }
        if (isCaptain(user)) {
            throw DomainException.conflict("The captain cannot leave the team; disband it instead.");
        }
        members.remove(user);
    }

    /** R4 – set the number of open places (0 .. team size − members). */
    public void setOpenPlaces(Integer count) {
        int max = sport.getTeamSize() - members.size();
        if (count == null || count < 0 || count > max) {
            throw DomainException.invalid("Open places must be between 0 and " + Math.max(max, 0) + ".");
        }
        this.openPlaces = count;
    }

    /** R4 – disband: notify the members, then release them and the pending invitations. */
    public void disband() {
        notifyMembers("Team disbanded · The team \"" + name + "\" has been disbanded.");
        members.clear();
        invitations.clear();
        captain = null;
    }

    /** R5 – send message to each member User to receive a notification. */
    public void notifyMembers(String message) {
        for (User member : members) {
            member.receiveNotification(message);
        }
    }

    /** Team issues TeamInvitation – creates and sends an invitation to a user. */
    public TeamInvitation invite(User user) {
        if (isMember(user)) {
            throw DomainException.conflict(user.getFullName() + " is already a member of this team.");
        }
        if (members.size() >= sport.getTeamSize()) {
            throw DomainException.conflict("The team is full; there is no place for another player.");
        }
        boolean pending = invitations.stream()
                .anyMatch(i -> i.getInvitedUser().equals(user) && i.getStatus() == InvitationStatus.PENDING);
        if (pending) {
            throw DomainException.conflict(user.getFullName() + " already has a pending invitation to this team.");
        }
        TeamInvitation invitation = new TeamInvitation(this, user);
        invitations.add(invitation);
        invitation.send();
        return invitation;
    }

    public boolean isMember(User user) {
        return user != null && members.contains(user);
    }

    public boolean isCaptain(User user) {
        return captain != null && captain.equals(user);
    }

    public Long getTeamId() {
        return teamId;
    }

    public String getName() {
        return name;
    }

    public Integer getOpenPlaces() {
        return openPlaces;
    }

    public boolean isFormedAutomatically() {
        return Boolean.TRUE.equals(formedAutomatically);
    }

    public Sport getSport() {
        return sport;
    }

    public User getCaptain() {
        return captain;
    }

    public List<User> getMembers() {
        return Collections.unmodifiableList(members);
    }

    public List<TeamInvitation> getInvitations() {
        return Collections.unmodifiableList(invitations);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Team other)) return false;
        return teamId != null && teamId.equals(other.getTeamId());
    }

    @Override
    public int hashCode() {
        return Team.class.hashCode();
    }
}
