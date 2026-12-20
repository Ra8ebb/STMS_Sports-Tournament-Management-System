package com.stms.api;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end API test of the normal scenario (steps 1–31) and the main exception scenarios,
 * going through HTTP → security → controllers → entities → database and back.
 */
class TournamentWorkflowApiTest extends ApiTestSupport {

    private final LocalDate today = LocalDate.now();

    private Map<String, Object> tournamentBody(String name, String format, long sportId, long universityId, int max,
                                               boolean openPlaces) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("description", "Test tournament");
        body.put("format", format);
        body.put("sportId", sportId);
        body.put("universityId", universityId);
        body.put("registrationOpenDate", today.minusDays(1).toString());
        body.put("registrationCloseDate", today.plusDays(3).toString());
        body.put("startDate", today.plusDays(4).toString());
        body.put("endDate", today.plusDays(10).toString());
        body.put("rules", "Standard rules");
        body.put("maxParticipants", max);
        body.put("allowsOpenPlaces", openPlaces);
        return body;
    }

    private long sportId(String name) throws Exception {
        for (JsonNode s : call("GET", "/api/sports", null, null).body()) {
            if (s.get("name").asText().equals(name)) return s.get("id").asLong();
        }
        throw new AssertionError(name);
    }

    @Test
    @DisplayName("Normal scenario: setup → teams → registration → formation → fixtures → schedule → results → champion → report")
    void normalScenario() throws Exception {
        String admin = admin();

        // 1 Sally adds a sport (5-a-side exists already as reference data; add a custom one to test the endpoint)
        Res sport = call("POST", "/api/sports", admin, Map.of("name", "Futsal Mini", "teamSize", 3, "rules", "Short games"));
        assertThat(sport.status()).isEqualTo(201);
        long five = sportId("Football 5-a-side");

        // 2 roles: organizer and referee
        Object[] org = register("Abdelrahman", "abdelrahman@test.io");
        Object[] ali = register("Ali", "ali@test.io");
        assertThat(call("POST", "/api/users/" + org[0] + "/roles/" + roleId(admin, "TOURNAMENT_ORGANIZER"), admin, null).status()).isEqualTo(200);
        assertThat(call("POST", "/api/users/" + ali[0] + "/roles/" + roleId(admin, "REFEREE"), admin, null).status()).isEqualTo(200);
        String organizer = login("abdelrahman@test.io", PASSWORD);
        String referee = login("ali@test.io", PASSWORD);

        // 3 university with faculties
        Res uni = call("POST", "/api/universities", admin, Map.of("name", "Ain Shams University", "location", "Abbassia, Cairo", "firstFaculty", "Faculty of Engineering"));
        assertThat(uni.status()).isEqualTo(201);
        long uniId = uni.id();
        long engineering = uni.body().get("faculties").get(0).get("id").asLong();
        call("POST", "/api/universities/" + uniId + "/faculties", admin, Map.of("name", "Faculty of Commerce"));

        // 4–5 tournament creation (validated and saved)
        Res cup = call("POST", "/api/tournaments", organizer, tournamentBody("Ain Shams 5-a-side Cup", "KNOCKOUT", five, uniId, 4, true));
        assertThat(cup.status()).as(cup.body().toString()).isEqualTo(201);
        long cupId = cup.body().get("summary").get("id").asLong();
        assertThat(cup.body().get("summary").get("registrationOpen").asBoolean()).isTrue();

        // 6 venue
        Res venue = call("POST", "/api/venues", organizer, Map.of("name", "Engineering Field A", "location", "Abbassia Campus", "venueType", "Football field"));
        long venueId = venue.id();
        assertThat(call("POST", "/api/tournaments/" + cupId + "/venues/" + venueId, organizer, null).status()).isEqualTo(200);

        // 7 discovery: filter by sport and university
        Res found = call("GET", "/api/tournaments?sport=5-a-side&university=Ain Shams&status=OPEN", null, null);
        assertThat(found.body().get("total").asInt()).isEqualTo(1);

        // 8 accounts + affiliation; 9–11 team with invitations; 12 team registration
        List<String> tokens = new ArrayList<>();
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            Object[] p = register("Player " + i, "player" + i + "@test.io");
            ids.add((Long) p[0]);
            tokens.add((String) p[1]);
            assertThat(call("POST", "/api/universities/" + uniId + "/affiliations", admin,
                    Map.of("facultyId", engineering, "email", "player" + i + "@test.io")).status()).isEqualTo(200);
        }
        String shahid = tokens.get(0);
        Res team = call("POST", "/api/teams", shahid, Map.of("name", "Engineering Eagles", "sportId", five));
        assertThat(team.status()).isEqualTo(201);
        long eagles = team.id();
        assertThat(team.body().get("openPlaces").asInt()).isEqualTo(4);
        for (int i = 1; i <= 3; i++) {
            assertThat(call("POST", "/api/teams/" + eagles + "/invitations", shahid, Map.of("email", "player" + i + "@test.io")).status()).isEqualTo(201);
            JsonNode inv = call("GET", "/api/invitations/mine", tokens.get(i), null).body().get(0);
            assertThat(call("POST", "/api/invitations/" + inv.get("id").asLong() + "/accept", tokens.get(i), null).status()).isEqualTo(200);
        }
        assertThat(call("PUT", "/api/teams/" + eagles + "/open-places", shahid, Map.of("openPlaces", 1)).status()).isEqualTo(200);
        Res teamReg = call("POST", "/api/tournaments/" + cupId + "/registrations/team", shahid, Map.of("teamId", eagles));
        assertThat(teamReg.status()).as(teamReg.body().toString()).isEqualTo(201);
        // 13 another player joins through the open place
        assertThat(call("POST", "/api/teams/" + eagles + "/join", tokens.get(4), null).status()).isEqualTo(200);
        // exception: no open place left
        assertThat(call("POST", "/api/teams/" + eagles + "/join", tokens.get(5), null).status()).isEqualTo(409);

        // 14 Commerce Lions (complete team)
        String lionsCaptain = tokens.get(5);
        long lions = call("POST", "/api/teams", lionsCaptain, Map.of("name", "Commerce Lions", "sportId", five)).id();
        for (int i = 6; i <= 9; i++) {
            call("POST", "/api/teams/" + lions + "/invitations", lionsCaptain, Map.of("email", "player" + i + "@test.io"));
            long invId = call("GET", "/api/invitations/mine", tokens.get(i), null).body().get(0).get("id").asLong();
            call("POST", "/api/invitations/" + invId + "/accept", tokens.get(i), null);
        }
        assertThat(call("POST", "/api/tournaments/" + cupId + "/registrations/team", lionsCaptain, Map.of("teamId", lions)).status()).isEqualTo(201);

        // 15 ten individual registrations; exception 3 duplicate
        for (int i = 10; i < 20; i++) {
            Res r = call("POST", "/api/tournaments/" + cupId + "/registrations/individual", tokens.get(i), null);
            assertThat(r.status()).as(r.body().toString()).isEqualTo(201);
            if (i == 12) { // exception 3 while places are still available
                Res dup = call("POST", "/api/tournaments/" + cupId + "/registrations/individual", tokens.get(10), null);
                assertThat(dup.status()).isEqualTo(409);
                assertThat(dup.body().get("message").asText()).contains("already registered");
            }
        }
        // exception 4: the tournament is now full (2 teams + 10 individuals = 4 places)
        Object[] late = register("Late player", "late@test.io");
        call("POST", "/api/universities/" + uniId + "/affiliations", admin, Map.of("facultyId", engineering, "email", "late@test.io"));
        Res full = call("POST", "/api/tournaments/" + cupId + "/registrations/individual", (String) late[1], null);
        assertThat(full.status()).isEqualTo(409);
        assertThat(full.body().get("message").asText()).contains("full");

        // 16 close and approve; 17 formation; 18 confirm formed teams
        assertThat(call("POST", "/api/tournaments/" + cupId + "/close-registration", organizer, null).status()).isEqualTo(200);
        assertThat(call("POST", "/api/tournaments/" + cupId + "/registrations/approve-all", organizer, null).status()).isEqualTo(200);
        Res formation = call("POST", "/api/tournaments/" + cupId + "/team-formation", organizer, null);
        assertThat(formation.status()).as(formation.body().toString()).isEqualTo(200);
        assertThat(formation.body().get("formedTeams")).hasSize(2);
        assertThat(formation.body().get("unplacedPlayers")).isEmpty();
        call("POST", "/api/tournaments/" + cupId + "/registrations/approve-all", organizer, null);
        assertThat(call("GET", "/api/tournaments/" + cupId + "/participants", null, null).body()).hasSize(4);

        // 19 fixtures, 20 schedule
        Res rounds = call("POST", "/api/tournaments/" + cupId + "/fixtures", organizer, null);
        assertThat(rounds.status()).as(rounds.body().toString()).isEqualTo(200);
        assertThat(rounds.body()).hasSize(2);
        Res schedule = call("POST", "/api/tournaments/" + cupId + "/schedule", organizer, Map.of("venueId", venueId, "startDate", today.plusDays(1).toString()));
        assertThat(schedule.status()).as(schedule.body().toString()).isEqualTo(200);
        JsonNode sf1 = schedule.body().get(0).get("matches").get(0);
        JsonNode sf2 = schedule.body().get(0).get("matches").get(1);
        JsonNode fin = schedule.body().get(1).get("matches").get(0);
        assertThat(sf1.get("matchDate").asText()).isEqualTo(today.plusDays(1).toString());

        // 21 referee assignment; 22 referee views assigned matches
        for (JsonNode m : List.of(sf1, sf2, fin)) {
            assertThat(call("POST", "/api/matches/" + m.get("id").asLong() + "/referees", organizer, Map.of("userId", ali[0])).status()).isEqualTo(200);
        }
        assertThat(call("GET", "/api/matches/assigned", referee, null).body()).hasSize(3);

        // exception 8: venue conflict when rescheduling the final onto the semi-final slot
        Res conflict = call("PUT", "/api/matches/" + fin.get("id").asLong() + "/schedule", organizer,
                Map.of("venueId", venueId, "date", sf1.get("matchDate").asText(), "startTime", "10:30", "endTime", "12:00"));
        assertThat(conflict.status()).isEqualTo(409);
        assertThat(conflict.body().get("message").asText()).contains("Venue conflict");

        // 23–24 match status and result; exception 9 negative score
        long sf1Id = sf1.get("id").asLong();
        assertThat(call("POST", "/api/matches/" + sf1Id + "/result", referee, Map.of("firstTeamScore", 1, "secondTeamScore", 0)).status()).isEqualTo(409);
        assertThat(call("PUT", "/api/matches/" + sf1Id + "/status", referee, Map.of("status", "IN_PROGRESS")).status()).isEqualTo(200);
        assertThat(call("PUT", "/api/matches/" + sf1Id + "/status", referee, Map.of("status", "FINISHED")).status()).isEqualTo(200);
        Res negative = call("POST", "/api/matches/" + sf1Id + "/result", referee, Map.of("firstTeamScore", -1, "secondTeamScore", 2));
        assertThat(negative.status()).isEqualTo(422);
        Res result = call("POST", "/api/matches/" + sf1Id + "/result", referee, Map.of("firstTeamScore", 3, "secondTeamScore", 1));
        assertThat(result.status()).as(result.body().toString()).isEqualTo(200);
        String sf1Winner = result.body().get("firstTeam").get("name").asText();

        // 25 winner advanced into the final
        JsonNode finNow = call("GET", "/api/matches/" + fin.get("id").asLong(), null, null).body();
        assertThat(finNow.get("firstTeam").get("name").asText()).isEqualTo(sf1Winner);

        // exception 10: correction swaps the finalist
        Res corrected = call("PUT", "/api/matches/" + sf1Id + "/result", referee, Map.of("firstTeamScore", 1, "secondTeamScore", 3));
        assertThat(corrected.status()).isEqualTo(200);
        String newWinner = corrected.body().get("secondTeam").get("name").asText();
        assertThat(call("GET", "/api/matches/" + fin.get("id").asLong(), null, null).body().get("firstTeam").get("name").asText()).isEqualTo(newWinner);

        // 26 second semi-final
        long sf2Id = sf2.get("id").asLong();
        // regression: the tournament is reached through match → round (a lazy proxy) in a fresh request;
        // knockout rules must still apply: correct label, no cancellation, no draw
        JsonNode finView = call("GET", "/api/matches/" + fin.get("id").asLong(), null, null).body();
        assertThat(finView.get("label").asText()).isEqualTo("Final");
        assertThat(finView.get("format").asText()).isEqualTo("KNOCKOUT");
        assertThat(call("PUT", "/api/matches/" + sf2Id + "/status", organizer, Map.of("status", "CANCELLED")).status()).isEqualTo(409);
        call("PUT", "/api/matches/" + sf2Id + "/status", referee, Map.of("status", "IN_PROGRESS"));
        call("PUT", "/api/matches/" + sf2Id + "/status", referee, Map.of("status", "FINISHED"));
        Res draw = call("POST", "/api/matches/" + sf2Id + "/result", referee, Map.of("firstTeamScore", 1, "secondTeamScore", 1));
        assertThat(draw.status()).isEqualTo(422);
        assertThat(draw.body().get("message").asText()).contains("draw");
        assertThat(call("POST", "/api/matches/" + sf2Id + "/result", referee, Map.of("firstTeamScore", 0, "secondTeamScore", 2)).status()).isEqualTo(200);

        // 27 reschedule the final later the same day
        Res resched = call("PUT", "/api/matches/" + fin.get("id").asLong() + "/schedule", organizer,
                Map.of("venueId", venueId, "date", fin.get("matchDate").asText(), "startTime", "16:00", "endTime", "17:30"));
        assertThat(resched.status()).as(resched.body().toString()).isEqualTo(200);

        // 28 the final → champion, tournament completed
        long finId = fin.get("id").asLong();
        call("PUT", "/api/matches/" + finId + "/status", referee, Map.of("status", "IN_PROGRESS"));
        call("PUT", "/api/matches/" + finId + "/status", referee, Map.of("status", "FINISHED"));
        assertThat(call("POST", "/api/matches/" + finId + "/result", referee, Map.of("firstTeamScore", 2, "secondTeamScore", 1)).status()).isEqualTo(200);
        JsonNode detail = call("GET", "/api/tournaments/" + cupId, null, null).body().get("summary");
        assertThat(detail.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(detail.get("champion").get("name").asText()).isEqualTo(newWinner);

        // 30 notifications are delivered in-app and can be marked read
        JsonNode inbox = call("GET", "/api/notifications", shahid, null).body();
        assertThat(inbox.get("unread").asInt()).isGreaterThan(0);
        assertThat(inbox.get("notifications").toString()).contains("Registration");
        assertThat(call("POST", "/api/notifications/read", shahid, null).body().get("unread").asInt()).isZero();

        // 31 statistics and PDF report
        JsonNode stats = call("GET", "/api/admin/statistics", admin, null).body();
        assertThat(stats.get("tournamentsByStatus").get("COMPLETED").asInt()).isEqualTo(1);
        Res report = call("POST", "/api/reports", admin, Map.of("title", "Participation report", "tournamentIds", List.of(cupId)));
        assertThat(report.status()).isEqualTo(201);
        assertThat(report.body().get("content").asText()).contains("Ain Shams 5-a-side Cup").contains("Champion: " + newWinner);
        Res pdf = call("GET", "/api/reports/" + report.id() + "/pdf", admin, null);
        assertThat(pdf.status()).isEqualTo(200);
        assertThat(new String(pdf.raw(), 0, 4)).isEqualTo("%PDF");
    }

    @Test
    @DisplayName("Scenario 29: league fixtures, a draw gives 1 point each, standings re-ranked")
    void leagueScenario() throws Exception {
        String admin = admin();
        long single = sportId("Table Tennis Singles");
        Object[] org = register("Organizer", "org@test.io");
        Object[] ref = register("Referee", "ref@test.io");
        call("POST", "/api/users/" + org[0] + "/roles/" + roleId(admin, "TOURNAMENT_ORGANIZER"), admin, null);
        call("POST", "/api/users/" + ref[0] + "/roles/" + roleId(admin, "REFEREE"), admin, null);
        String organizer = login("org@test.io", PASSWORD);
        String referee = login("ref@test.io", PASSWORD);
        Res uni = call("POST", "/api/universities", admin, Map.of("name", "ASU", "location", "Cairo", "firstFaculty", "Engineering"));
        long faculty = uni.body().get("faculties").get(0).get("id").asLong();
        Map<String, Object> body = tournamentBody("Faculty League", "LEAGUE", single, uni.id(), 4, false);
        body.put("pointsForWin", 3);
        body.put("pointsForDraw", 1);
        body.put("pointsForLoss", 0);
        long leagueId = call("POST", "/api/tournaments", organizer, body).body().get("summary").get("id").asLong();
        long venue = call("POST", "/api/venues", organizer, Map.of("name", "Hall", "location", "Campus", "venueType", "Indoor")).id();
        call("POST", "/api/tournaments/" + leagueId + "/venues/" + venue, organizer, null);
        for (int i = 0; i < 4; i++) {
            String token = (String) register("P" + i, "p" + i + "@test.io")[1];
            call("POST", "/api/universities/" + uni.id() + "/affiliations", admin, Map.of("facultyId", faculty, "email", "p" + i + "@test.io"));
            assertThat(call("POST", "/api/tournaments/" + leagueId + "/registrations/individual", token, null).status()).isEqualTo(201);
        }
        call("POST", "/api/tournaments/" + leagueId + "/close-registration", organizer, null);
        call("POST", "/api/tournaments/" + leagueId + "/registrations/approve-all", organizer, null);
        assertThat(call("POST", "/api/tournaments/" + leagueId + "/team-formation", organizer, null).body().get("formedTeams")).hasSize(4);
        call("POST", "/api/tournaments/" + leagueId + "/registrations/approve-all", organizer, null);
        Res rounds = call("POST", "/api/tournaments/" + leagueId + "/fixtures", organizer, null);
        assertThat(rounds.body()).hasSize(3);
        call("POST", "/api/tournaments/" + leagueId + "/schedule", organizer, Map.of("venueId", venue, "startDate", today.toString()));
        long matchId = rounds.body().get(1).get("matches").get(0).get("id").asLong();
        call("POST", "/api/matches/" + matchId + "/referees", organizer, Map.of("userId", ref[0]));
        call("PUT", "/api/matches/" + matchId + "/status", referee, Map.of("status", "IN_PROGRESS"));
        call("PUT", "/api/matches/" + matchId + "/status", referee, Map.of("status", "FINISHED"));
        assertThat(call("POST", "/api/matches/" + matchId + "/result", referee, Map.of("firstTeamScore", 1, "secondTeamScore", 1)).status()).isEqualTo(200);

        JsonNode standings = call("GET", "/api/tournaments/" + leagueId + "/standings", null, null).body();
        assertThat(standings).hasSize(4);
        int drawPoints = 0;
        for (JsonNode s : standings) drawPoints += s.get("draws").asInt();
        assertThat(drawPoints).isEqualTo(2);
        assertThat(standings.get(0).get("points").asInt()).isEqualTo(1);
        assertThat(standings.get(0).get("rank").asInt()).isEqualTo(1);
    }

    @Test
    @DisplayName("Exceptions 1, 2, 4, 11, 13: closed period, ineligible player, full tournament, cancellation, withdrawal")
    void registrationExceptions() throws Exception {
        String admin = admin();
        long five = sportId("Football 5-a-side");
        Object[] org = register("Organizer", "org@test.io");
        call("POST", "/api/users/" + org[0] + "/roles/" + roleId(admin, "TOURNAMENT_ORGANIZER"), admin, null);
        String organizer = login("org@test.io", PASSWORD);
        Res asu = call("POST", "/api/universities", admin, Map.of("name", "ASU", "location", "Cairo", "firstFaculty", "Engineering"));
        Res cu = call("POST", "/api/universities", admin, Map.of("name", "CU", "location", "Giza", "firstFaculty", "Medicine"));

        String insider = (String) register("Insider", "in@test.io")[1];
        String outsider = (String) register("Outsider", "out@test.io")[1];
        call("POST", "/api/universities/" + asu.id() + "/affiliations", admin, Map.of("facultyId", asu.body().get("faculties").get(0).get("id").asLong(), "email", "in@test.io"));
        call("POST", "/api/universities/" + cu.id() + "/affiliations", admin, Map.of("facultyId", cu.body().get("faculties").get(0).get("id").asLong(), "email", "out@test.io"));

        long t = call("POST", "/api/tournaments", organizer, tournamentBody("League", "LEAGUE", five, asu.id(), 2, false)).body().get("summary").get("id").asLong();
        // exception 2
        Res ineligible = call("POST", "/api/tournaments/" + t + "/registrations/individual", outsider, null);
        assertThat(ineligible.status()).isEqualTo(409);
        assertThat(ineligible.body().get("message").asText()).contains("not eligible");
        // exception 13 withdraw then re-register
        Res reg = call("POST", "/api/tournaments/" + t + "/registrations/individual", insider, null);
        assertThat(reg.status()).as(reg.body().toString()).isEqualTo(201);
        assertThat(call("POST", "/api/registrations/" + reg.id() + "/withdraw", outsider, null).status()).isEqualTo(403);
        assertThat(call("POST", "/api/registrations/" + reg.id() + "/withdraw", insider, null).body().get("status").asText()).isEqualTo("WITHDRAWN");
        assertThat(call("POST", "/api/tournaments/" + t + "/registrations/individual", insider, null).status()).isEqualTo(201);
        assertThat(call("GET", "/api/registrations/mine", insider, null).body()).hasSize(2);
        // exception 1 closed period
        call("POST", "/api/tournaments/" + t + "/close-registration", organizer, null);
        Res closed = call("POST", "/api/tournaments/" + t + "/registrations/individual", (String) register("Late", "late@test.io")[1], null);
        assertThat(closed.status()).isEqualTo(409);
        assertThat(closed.body().get("message").asText()).contains("not open");

        // exception 11 cancel: hidden from the default list, visible with status=ALL
        long empty = call("POST", "/api/tournaments", organizer, tournamentBody("Empty cup", "KNOCKOUT", five, asu.id(), 4, false)).body().get("summary").get("id").asLong();
        assertThat(call("POST", "/api/tournaments/" + empty + "/cancel", organizer, null).body().get("summary").get("status").asText()).isEqualTo("CANCELLED");
        assertThat(call("GET", "/api/tournaments", null, null).body().get("items").toString()).doesNotContain("Empty cup");
        assertThat(call("GET", "/api/tournaments?status=ALL", null, null).body().get("items").toString()).contains("Empty cup");
        assertThat(call("POST", "/api/tournaments/" + empty + "/cancel", organizer, null).status()).isEqualTo(409);
    }
}
