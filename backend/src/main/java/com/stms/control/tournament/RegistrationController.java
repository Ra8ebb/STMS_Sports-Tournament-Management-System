package com.stms.control.tournament;

import com.stms.control.support.CurrentUser;
import com.stms.control.support.ForbiddenException;
import com.stms.control.support.NotFoundException;
import com.stms.control.support.Permissions;
import com.stms.control.support.Views;
import com.stms.model.DomainException;
import com.stms.model.competition.CompetitionData;
import com.stms.model.competition.IndividualRegistration;
import com.stms.model.competition.Registration;
import com.stms.model.competition.RegistrationStatus;
import com.stms.model.competition.Team;
import com.stms.model.competition.TeamRegistration;
import com.stms.model.competition.Tournament;
import com.stms.model.user.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * RegistrationController (TournamentControl component): individual and team registration with
 * the eligibility, capacity and duplicate checks; approval, rejection and withdrawal.
 * The tournament row is locked while a registration is checked and created, so two requests can
 * never exceed the capacity or create a duplicate.
 */
@RestController
@RequestMapping("/api")
@Transactional
public class RegistrationController {

    private final CompetitionData competitionData;
    private final CurrentUser currentUser;

    public RegistrationController(CompetitionData competitionData, CurrentUser currentUser) {
        this.competitionData = competitionData;
        this.currentUser = currentUser;
    }

    public record TeamRegistrationRequest(@NotNull Long teamId) {
    }

    /** Register Individually (Tournament.registerUser). */
    @PostMapping("/tournaments/{id}/registrations/individual")
    @ResponseStatus(HttpStatus.CREATED)
    public Views.RegistrationView registerIndividually(@PathVariable Long id) {
        User player = currentUser.require(Permissions.REGISTER_FOR_TOURNAMENT);
        Tournament t = lock(id);
        IndividualRegistration registration = t.registerUser(player);
        competitionData.saveTournament(t);
        return Views.registration(registration);
    }

    /** Register Team (Tournament.registerTeam) – only the team captain may register the team. */
    @PostMapping("/tournaments/{id}/registrations/team")
    @ResponseStatus(HttpStatus.CREATED)
    public Views.RegistrationView registerTeam(@PathVariable Long id, @Valid @RequestBody TeamRegistrationRequest req) {
        User captain = currentUser.require(Permissions.REGISTER_FOR_TOURNAMENT);
        Tournament t = lock(id);
        Team team = competitionData.findTeam(req.teamId()).orElseThrow(() -> NotFoundException.of("Team", req.teamId()));
        if (!team.isCaptain(captain)) {
            throw new ForbiddenException("Only the captain of \"" + team.getName() + "\" can register the team.");
        }
        TeamRegistration registration = t.registerTeam(team);
        competitionData.saveTournament(t);
        return Views.registration(registration);
    }

    /** Manage Tournament Registrations: list for the organizer. */
    @GetMapping("/tournaments/{id}/registrations")
    @Transactional(readOnly = true)
    public List<Views.RegistrationView> list(@PathVariable Long id) {
        Tournament t = competitionData.findTournament(id).orElseThrow(() -> NotFoundException.of("Tournament", id));
        currentUser.requireTournamentManager(t);
        return t.getRegistrations().stream().map(Views::registration).toList();
    }

    @GetMapping("/registrations/mine")
    @Transactional(readOnly = true)
    public List<Views.RegistrationView> mine() {
        return competitionData.findRegistrationsOf(currentUser.get()).stream().map(Views::registration).toList();
    }

    @PostMapping("/registrations/{registrationId}/approve")
    public Views.RegistrationView approve(@PathVariable Long registrationId) {
        Registration r = find(registrationId);
        currentUser.requireTournamentManager(r.getTournament());
        r.approve();
        return Views.registration(r);
    }

    /** Approve every pending registration of the tournament at once. */
    @PostMapping("/tournaments/{id}/registrations/approve-all")
    public List<Views.RegistrationView> approveAll(@PathVariable Long id) {
        Tournament t = lock(id);
        currentUser.requireTournamentManager(t);
        t.getRegistrations().stream().filter(r -> r.getStatus() == RegistrationStatus.PENDING).forEach(Registration::approve);
        return t.getRegistrations().stream().map(Views::registration).toList();
    }

    @PostMapping("/registrations/{registrationId}/reject")
    public Views.RegistrationView reject(@PathVariable Long registrationId) {
        Registration r = find(registrationId);
        currentUser.requireTournamentManager(r.getTournament());
        r.reject();
        return Views.registration(r);
    }

    /** Withdraw (exception scenario 13): the registered player, or the captain for a team registration. */
    @PostMapping("/registrations/{registrationId}/withdraw")
    public Views.RegistrationView withdraw(@PathVariable Long registrationId) {
        User user = currentUser.get();
        Registration r = find(registrationId);
        boolean owner = (r instanceof IndividualRegistration ir && ir.getUser().equals(user))
                || (r instanceof TeamRegistration tr && tr.getTeam().isCaptain(user));
        if (!owner) {
            throw new ForbiddenException("Only the registered player or the team captain can withdraw this registration.");
        }
        r.withdraw();
        return Views.registration(r);
    }

    private Tournament lock(Long id) {
        return competitionData.findTournamentForUpdate(id).orElseThrow(() -> NotFoundException.of("Tournament", id));
    }

    private Registration find(Long id) {
        Registration r = competitionData.findRegistration(id).orElseThrow(() -> NotFoundException.of("Registration", id));
        if (r.getTournament() == null) {
            throw DomainException.conflict("The registration has no tournament.");
        }
        return r;
    }
}
