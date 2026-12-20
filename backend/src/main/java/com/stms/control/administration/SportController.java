package com.stms.control.administration;

import com.stms.control.support.CurrentUser;
import com.stms.control.support.NotFoundException;
import com.stms.control.support.Permissions;
import com.stms.control.support.Views;
import com.stms.model.DomainException;
import com.stms.model.competition.CompetitionData;
import com.stms.model.organization.OrganizationData;
import com.stms.model.organization.Sport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * SportController (AdministrationControl component): supported sports, rules and team sizes.
 */
@RestController
@RequestMapping("/api/sports")
@Transactional
public class SportController {

    private final OrganizationData organizationData;
    private final CompetitionData competitionData;
    private final CurrentUser currentUser;

    public SportController(OrganizationData organizationData, CompetitionData competitionData, CurrentUser currentUser) {
        this.organizationData = organizationData;
        this.competitionData = competitionData;
        this.currentUser = currentUser;
    }

    public record SportRequest(@NotBlank @Size(max = 80) String name,
                               @NotNull @Min(1) @Max(30) Integer teamSize,
                               @NotBlank @Size(max = 4000) String rules) {
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<Views.SportView> list() {
        return organizationData.findAllSports().stream().map(Views::sport).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Views.SportView create(@Valid @RequestBody SportRequest req) {
        currentUser.require(Permissions.MANAGE_SPORTS);
        if (organizationData.findSportByName(req.name()).isPresent()) {
            throw DomainException.conflict("A sport with this name already exists.");
        }
        return Views.sport(organizationData.saveSport(new Sport(req.name(), req.teamSize(), req.rules())));
    }

    /** Sport.updateRules(); the team size is locked once teams or tournaments use the sport. */
    @PutMapping("/{id}")
    public Views.SportView update(@PathVariable Long id, @Valid @RequestBody SportRequest req) {
        currentUser.require(Permissions.MANAGE_SPORTS);
        Sport sport = organizationData.findSport(id).orElseThrow(() -> NotFoundException.of("Sport", id));
        organizationData.findSportByName(req.name()).filter(s -> !s.equals(sport)).ifPresent(s -> {
            throw DomainException.conflict("A sport with this name already exists.");
        });
        if (!sport.getTeamSize().equals(req.teamSize()) && competitionData.sportIsUsed(sport)) {
            throw DomainException.conflict("The team size cannot change: teams or tournaments already use this sport.");
        }
        sport.rename(req.name());
        sport.updateRules(req.teamSize(), req.rules());
        return Views.sport(sport);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        currentUser.require(Permissions.MANAGE_SPORTS);
        Sport sport = organizationData.findSport(id).orElseThrow(() -> NotFoundException.of("Sport", id));
        if (competitionData.sportIsUsed(sport)) {
            throw DomainException.conflict("The sport is used by teams or tournaments and cannot be removed.");
        }
        organizationData.deleteSport(sport);
    }
}
