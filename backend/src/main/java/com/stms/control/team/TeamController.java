package com.stms.control.team;

import com.stms.control.support.CurrentUser;
import com.stms.control.support.ForbiddenException;
import com.stms.control.support.NotFoundException;
import com.stms.control.support.Permissions;
import com.stms.control.support.Views;
import com.stms.model.DomainException;
import com.stms.model.competition.CompetitionData;
import com.stms.model.competition.Team;
import com.stms.model.competition.TeamInvitation;
import com.stms.model.organization.OrganizationData;
import com.stms.model.organization.Sport;
import com.stms.model.user.User;
import com.stms.model.user.UserData;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * TeamController (TeamControl component, interface TeamManagement): team creation, invitations,
 * membership, open places and disbanding.
 */
@RestController
@RequestMapping("/api")
@Transactional
public class TeamController {

    private final CompetitionData competitionData;
    private final OrganizationData organizationData;
    private final UserData userData;
    private final CurrentUser currentUser;

    public TeamController(CompetitionData competitionData, OrganizationData organizationData, UserData userData,
                          CurrentUser currentUser) {
        this.competitionData = competitionData;
        this.organizationData = organizationData;
        this.userData = userData;
        this.currentUser = currentUser;
    }

    public record CreateTeamRequest(@NotBlank @Size(max = 120) String name, @NotNull Long sportId) {
    }

    public record OpenPlacesRequest(@NotNull Integer openPlaces) {
    }

    public record InviteRequest(@NotBlank String email) {
    }

    @GetMapping("/teams/mine")
    @Transactional(readOnly = true)
    public List<Views.TeamView> myTeams() {
        return competitionData.findTeamsOf(currentUser.get()).stream().map(Views::team).toList();
    }

    /** Teams with open places that a player can join. */
    @GetMapping("/teams/open")
    @Transactional(readOnly = true)
    public List<Views.TeamView> openTeams(@RequestParam(required = false) Long sportId) {
        currentUser.get();
        return competitionData.findTeamsWithOpenPlaces(sportId).stream().map(Views::team).toList();
    }

    @GetMapping("/teams/{id}")
    @Transactional(readOnly = true)
    public Views.TeamView get(@PathVariable Long id) {
        currentUser.get();
        return Views.team(find(id));
    }

    /** Create Team: «create» Team(name, sport, captain) – the creator becomes the captain. */
    @PostMapping("/teams")
    @ResponseStatus(HttpStatus.CREATED)
    public Views.TeamView create(@Valid @RequestBody CreateTeamRequest req) {
        User captain = currentUser.require(Permissions.MANAGE_TEAMS);
        Sport sport = organizationData.findSport(req.sportId()).orElseThrow(() -> NotFoundException.of("Sport", req.sportId()));
        boolean duplicate = competitionData.findTeamsOf(captain).stream()
                .anyMatch(t -> t.getName().equalsIgnoreCase(req.name().trim()) && t.getSport().equals(sport));
        if (duplicate) {
            throw DomainException.conflict("You already belong to a " + sport.getName() + " team with this name.");
        }
        Team team = new Team(req.name(), sport, captain);
        team.setOpenPlaces(sport.getTeamSize() - 1);
        return Views.team(competitionData.saveTeam(team));
    }

    @PutMapping("/teams/{id}/open-places")
    public Views.TeamView setOpenPlaces(@PathVariable Long id, @Valid @RequestBody OpenPlacesRequest req) {
        Team team = requireCaptain(id);
        team.setOpenPlaces(req.openPlaces());
        return Views.team(team);
    }

    /** Invite Player: Team issues a TeamInvitation, which notifies the invited user. */
    @PostMapping("/teams/{id}/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    public Views.TeamView invite(@PathVariable Long id, @Valid @RequestBody InviteRequest req) {
        Team team = requireCaptain(id);
        User invited = userData.findUserByEmail(req.email())
                .orElseThrow(() -> NotFoundException.of("User with email", req.email()));
        if (!invited.isActive()) {
            throw DomainException.conflict(invited.getFullName() + "'s account is suspended.");
        }
        team.invite(invited);
        competitionData.saveTeam(team);
        return Views.team(team);
    }

    @GetMapping("/invitations/mine")
    @Transactional(readOnly = true)
    public List<Views.InvitationView> myInvitations() {
        return competitionData.findInvitationsFor(currentUser.get()).stream().map(Views::invitation).toList();
    }

    @PostMapping("/invitations/{invitationId}/accept")
    public Views.InvitationView accept(@PathVariable Long invitationId) {
        TeamInvitation invitation = requireInvitee(invitationId);
        invitation.accept();
        return Views.invitation(invitation);
    }

    /** Decline (exception scenario 6): the team keeps its open place. */
    @PostMapping("/invitations/{invitationId}/decline")
    public Views.InvitationView decline(@PathVariable Long invitationId) {
        TeamInvitation invitation = requireInvitee(invitationId);
        invitation.decline();
        return Views.invitation(invitation);
    }

    /** Join Team through one of its open places (normal scenario step 13). */
    @PostMapping("/teams/{id}/join")
    public Views.TeamView join(@PathVariable Long id) {
        User user = currentUser.require(Permissions.MANAGE_TEAMS);
        Team team = find(id);
        if (team.getOpenPlaces() <= 0) {
            throw DomainException.conflict("The team \"" + team.getName() + "\" has no open place.");
        }
        if (!team.addMember(user)) {
            throw DomainException.conflict("You are already a member of this team.");
        }
        team.notifyMembers("Team update · " + user.getFullName() + " joined \"" + team.getName() + "\" through an open place.");
        return Views.team(team);
    }

    /** Remove a member (captain) or leave the team (the member himself). */
    @DeleteMapping("/teams/{id}/members/{userId}")
    public Views.TeamView removeMember(@PathVariable Long id, @PathVariable Long userId) {
        User actor = currentUser.get();
        Team team = find(id);
        User member = userData.findUser(userId).orElseThrow(() -> NotFoundException.of("User", userId));
        boolean leaving = actor.equals(member);
        if (!leaving && !team.isCaptain(actor) && !currentUser.has(actor, Permissions.MANAGE_ALL_TOURNAMENTS)) {
            throw new ForbiddenException("Only the captain can remove team members.");
        }
        team.removeMember(member);
        member.receiveNotification("Team update · " + (leaving ? "You left" : "You were removed from")
                + " \"" + team.getName() + "\".");
        team.notifyMembers("Team update · " + member.getFullName() + (leaving ? " left" : " was removed from")
                + " \"" + team.getName() + "\".");
        return Views.team(team);
    }

    /** Disband: allowed only while the team has never been registered or played. */
    @DeleteMapping("/teams/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disband(@PathVariable Long id) {
        Team team = requireCaptain(id);
        if (competitionData.teamHasHistory(team)) {
            throw DomainException.conflict("The team has tournament registrations or matches and cannot be disbanded.");
        }
        team.disband();
        competitionData.deleteTeam(team);
    }

    private Team find(Long id) {
        return competitionData.findTeam(id).orElseThrow(() -> NotFoundException.of("Team", id));
    }

    private Team requireCaptain(Long id) {
        User user = currentUser.require(Permissions.MANAGE_TEAMS);
        Team team = find(id);
        if (!team.isCaptain(user)) {
            throw new ForbiddenException("Only the captain of \"" + team.getName() + "\" can do this.");
        }
        return team;
    }

    private TeamInvitation requireInvitee(Long id) {
        User user = currentUser.get();
        TeamInvitation invitation = competitionData.findInvitation(id).orElseThrow(() -> NotFoundException.of("Invitation", id));
        if (!invitation.getInvitedUser().equals(user)) {
            throw new ForbiddenException("This invitation was sent to another user.");
        }
        return invitation;
    }
}
