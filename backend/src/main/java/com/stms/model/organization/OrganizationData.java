package com.stms.model.organization;

import java.util.List;
import java.util.Optional;

/**
 * OrganizationData – the interface provided by the OrganizationModel component (component
 * diagram, Table 4): access to University, Faculty, Sport and Venue objects.
 */
public interface OrganizationData {

    University saveUniversity(University university);

    Optional<University> findUniversity(Long universityId);

    boolean universityNameExists(String name);

    List<University> findAllUniversities();

    void deleteUniversity(University university);

    Optional<Faculty> findFaculty(Long facultyId);

    Sport saveSport(Sport sport);

    Optional<Sport> findSport(Long sportId);

    Optional<Sport> findSportByName(String name);

    List<Sport> findAllSports();

    void deleteSport(Sport sport);

    Venue saveVenue(Venue venue);

    Optional<Venue> findVenue(Long venueId);

    /** Loads the venue with a write lock so that two schedules cannot book the same slot at once. */
    Optional<Venue> findVenueForUpdate(Long venueId);

    List<Venue> findAllVenues();

    void deleteVenue(Venue venue);
}
