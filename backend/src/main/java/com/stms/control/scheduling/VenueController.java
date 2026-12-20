package com.stms.control.scheduling;

import com.stms.control.support.CurrentUser;
import com.stms.control.support.NotFoundException;
import com.stms.control.support.Permissions;
import com.stms.control.support.Views;
import com.stms.model.DomainException;
import com.stms.model.competition.CompetitionData;
import com.stms.model.organization.OrganizationData;
import com.stms.model.organization.Venue;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * VenueController (SchedulingControl component, interface Scheduling): venues and availability.
 */
@RestController
@RequestMapping("/api/venues")
@Transactional
public class VenueController {

    private final OrganizationData organizationData;
    private final CompetitionData competitionData;
    private final CurrentUser currentUser;

    public VenueController(OrganizationData organizationData, CompetitionData competitionData, CurrentUser currentUser) {
        this.organizationData = organizationData;
        this.competitionData = competitionData;
        this.currentUser = currentUser;
    }

    public record VenueRequest(@NotBlank @Size(max = 150) String name, @NotBlank @Size(max = 150) String location,
                               @NotBlank @Size(max = 80) String venueType, Boolean available) {
    }

    public record AvailabilityRequest(@NotNull Boolean available) {
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<Views.VenueView> list() {
        currentUser.get();
        return organizationData.findAllVenues().stream().map(Views::venue).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Views.VenueView create(@Valid @RequestBody VenueRequest req) {
        currentUser.require(Permissions.MANAGE_VENUES);
        Venue venue = new Venue(req.name(), req.location(), req.venueType());
        venue.setAvailability(req.available() == null || req.available());
        return Views.venue(organizationData.saveVenue(venue));
    }

    @PutMapping("/{id}")
    public Views.VenueView update(@PathVariable Long id, @Valid @RequestBody VenueRequest req) {
        currentUser.require(Permissions.MANAGE_VENUES);
        Venue venue = find(id);
        venue.updateDetails(req.name(), req.location(), req.venueType());
        if (req.available() != null) {
            venue.setAvailability(req.available());
        }
        return Views.venue(venue);
    }

    /** Venue.setAvailability(): an unavailable venue cannot receive new matches. */
    @PutMapping("/{id}/availability")
    public Views.VenueView availability(@PathVariable Long id, @Valid @RequestBody AvailabilityRequest req) {
        currentUser.require(Permissions.MANAGE_VENUES);
        Venue venue = find(id);
        venue.setAvailability(req.available());
        return Views.venue(venue);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        currentUser.require(Permissions.MANAGE_VENUES);
        Venue venue = find(id);
        if (competitionData.venueIsUsed(venue)) {
            throw DomainException.conflict("The venue is used by tournaments or matches; mark it unavailable instead.");
        }
        organizationData.deleteVenue(venue);
    }

    private Venue find(Long id) {
        return organizationData.findVenue(id).orElseThrow(() -> NotFoundException.of("Venue", id));
    }
}
