package com.stms.model.competition;

import com.stms.model.organization.Faculty;
import com.stms.model.organization.Sport;
import com.stms.model.organization.University;
import com.stms.model.organization.Venue;
import com.stms.model.user.User;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * CompetitionData – the interface provided by the CompetitionModel component (component
 * diagram, Table 4): access to Tournament, Round, Match, Result, Standing, Registration, Team,
 * TeamInvitation and Report objects.
 */
public interface CompetitionData {

    // tournaments
    Tournament saveTournament(Tournament tournament);

    Optional<Tournament> findTournament(Long tournamentId);

    /** Loads the tournament with a write lock: registrations are checked and created one at a time. */
    Optional<Tournament> findTournamentForUpdate(Long tournamentId);

    List<Tournament> findAllTournaments();

    List<Tournament> findTournamentsOrganizedBy(User organizer);

    Map<TournamentStatus, Long> countTournamentsByStatus();

    boolean sportIsUsed(Sport sport);

    boolean universityHostsTournaments(University university);

    boolean facultyLimitsTournaments(Faculty faculty);

    boolean venueIsUsed(Venue venue);

    // registrations
    Optional<Registration> findRegistration(Long registrationId);

    /** Individual registrations of the user and registrations of the teams the user belongs to. */
    List<Registration> findRegistrationsOf(User user);

    long countRegistrations();

    // teams and invitations
    Team saveTeam(Team team);

    /** Saves several new teams together (used after automatic team formation). */
    void saveTeams(List<Team> teams);

    Optional<Team> findTeam(Long teamId);

    List<Team> findTeamsOf(User user);

    List<Team> findTeamsWithOpenPlaces(Long sportId);

    boolean teamHasHistory(Team team);

    void deleteTeam(Team team);

    long countTeams();

    Optional<TeamInvitation> findInvitation(Long invitationId);

    List<TeamInvitation> findInvitationsFor(User user);

    // matches
    Optional<Match> findMatch(Long matchId);

    List<Match> findMatchesOfficiatedBy(User referee);

    List<Match> findMatchesOfTeams(List<Team> teams);

    Map<MatchStatus, Long> countMatchesByStatus();

    // reports
    Report saveReport(Report report);

    Optional<Report> findReport(Long reportId);

    List<Report> findAllReports();
}
