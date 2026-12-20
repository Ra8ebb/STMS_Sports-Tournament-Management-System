package com.stms.model.competition;

import com.stms.model.organization.Faculty;
import com.stms.model.organization.Sport;
import com.stms.model.organization.University;
import com.stms.model.organization.Venue;
import com.stms.model.user.Permission;
import com.stms.model.user.Role;
import com.stms.model.user.User;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Builds in-memory object graphs for the domain unit tests (no database involved). */
final class Fixture {

    final Role player = new Role("PLAYER", "Player");
    final Role referee = new Role("REFEREE", "Referee");
    final Permission submit = new Permission("SUBMIT_RESULTS", "Submit results");
    final University asu = new University("Ain Shams University", "Abbassia, Cairo", "Faculty of Engineering");
    final Faculty engineering = asu.getFaculties().get(0);
    final Faculty commerce = asu.addFaculty("Faculty of Commerce");
    final University cu = new University("Cairo University", "Giza", "Faculty of Medicine");
    final Sport five = new Sport("Football 5-a-side", 5, "Rules");
    final Sport singles = new Sport("Table Tennis Singles", 1, "Rules");
    final User organizer;
    final User ref;
    final Venue field = new Venue("Engineering Field A", "Abbassia Campus", "Football field");
    private int counter;

    Fixture() {
        referee.grantPermission(submit);
        organizer = new User("Abdelrahman", "org@test.io", "Passw0rd!", player);
        ref = new User("Ali", "ali@test.io", "Passw0rd!", referee);
    }

    User player(Faculty faculty) {
        counter++;
        User u = new User("Player " + counter, "p" + counter + "@test.io", "Passw0rd!", player);
        faculty.addAffiliatedUser(u);
        return u;
    }

    List<User> players(int n, Faculty faculty) {
        List<User> list = new ArrayList<>();
        for (int i = 0; i < n; i++) list.add(player(faculty));
        return list;
    }

    Team team(String name, Sport sport, List<User> members) {
        Team t = new Team(name, sport, members.get(0));
        for (int i = 1; i < members.size(); i++) t.addMember(members.get(i));
        return t;
    }

    /** A tournament whose registration period includes today. */
    <T extends Tournament> T open(T t, int max, boolean openPlaces) {
        LocalDate today = LocalDate.now();
        t.setDates(today.minusDays(1), today.plusDays(1), today.plusDays(2), today.plusDays(10));
        t.updateConfiguration("Rules", max, openPlaces);
        t.validateDetails();
        t.addVenue(field);
        return t;
    }

    KnockoutTournament knockout(Sport sport, int max) {
        return open(new KnockoutTournament("Cup", "", sport, asu, null, organizer), max, true);
    }

    LeagueTournament league(Sport sport, int max) {
        return open(new LeagueTournament("League", "", sport, asu, null, organizer), max, false);
    }

    /** Registers n complete teams, approves them and closes registration. */
    List<Team> readyTeams(Tournament t, int n) {
        List<Team> teams = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Team team = team("Team " + (char) ('A' + i), t.getSport(), players(t.getSport().getTeamSize(), engineering));
            t.registerTeam(team);
            teams.add(team);
        }
        t.getRegistrations().forEach(Registration::approve);
        t.setStatus(TournamentStatus.REGISTRATION_CLOSED);
        return teams;
    }

    /** Schedules, starts, finishes and records a result for the match. */
    void play(Match m, int a, int b) {
        if (m.getMatchDate() == null) {
            LocalDate day = LocalDate.now().plusDays(30 + counter++);
            if (!m.scheduleAt(field, day, java.time.LocalTime.of(10, 0), java.time.LocalTime.of(11, 30))) {
                throw new IllegalStateException("slot taken");
            }
        }
        if (!m.hasReferee(ref)) m.addReferee(ref);
        m.setStatus(MatchStatus.IN_PROGRESS);
        m.setStatus(MatchStatus.FINISHED);
        m.recordResult(ref, a, b);
    }
}
