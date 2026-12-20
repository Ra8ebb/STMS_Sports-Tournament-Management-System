package com.stms.api;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Authentication, authorization, validation, error format and administration endpoints. */
class SecurityAndAdministrationApiTest extends ApiTestSupport {

    @Test
    @DisplayName("Register → login → me; wrong password 401; duplicate email 409; weak password 422")
    void accounts() throws Exception {
        Object[] p = register("Shahid Karim", "shahid@test.io");
        JsonNode me = call("GET", "/api/account/me", (String) p[1], null).body();
        assertThat(me.get("roles").toString()).contains("PLAYER");
        assertThat(me.get("permissions").toString()).contains("REGISTER_FOR_TOURNAMENT");
        assertThat(me.toString()).doesNotContain("password");

        assertThat(call("POST", "/api/auth/login", null, Map.of("email", "shahid@test.io", "password", "Wrong1234")).status()).isEqualTo(401);
        assertThat(call("POST", "/api/auth/login", null, Map.of("email", "nobody@test.io", "password", "Wrong1234")).status()).isEqualTo(401);
        assertThat(call("POST", "/api/auth/register", null, Map.of("fullName", "X", "email", "SHAHID@test.io", "password", PASSWORD)).status()).isEqualTo(409);
        Res weak = call("POST", "/api/auth/register", null, Map.of("fullName", "X", "email", "x@test.io", "password", "abcdefgh"));
        assertThat(weak.status()).isEqualTo(422);
        Res invalid = call("POST", "/api/auth/register", null, Map.of("fullName", "", "email", "bad", "password", "x"));
        assertThat(invalid.status()).isEqualTo(422);
        assertThat(invalid.body().get("fieldErrors").size()).isGreaterThanOrEqualTo(2);
    }

    @Test
    @DisplayName("Profile update and password change")
    void profile() throws Exception {
        String token = (String) register("Omar", "omar@test.io")[1];
        register("Other", "other@test.io");
        assertThat(call("PUT", "/api/account/profile", token, Map.of("fullName", "Omar Farouk", "email", "omar.f@test.io")).body().get("fullName").asText()).isEqualTo("Omar Farouk");
        assertThat(call("PUT", "/api/account/profile", token, Map.of("fullName", "Omar", "email", "other@test.io")).status()).isEqualTo(409);
        assertThat(call("PUT", "/api/account/password", token, Map.of("oldPassword", "bad", "newPassword", "NewPass123")).status()).isEqualTo(422);
        assertThat(call("PUT", "/api/account/password", token, Map.of("oldPassword", PASSWORD, "newPassword", "NewPass123")).status()).isEqualTo(200);
        assertThat(login("omar.f@test.io", "NewPass123")).isNotBlank();
    }

    @Test
    @DisplayName("Unauthenticated 401, missing permission 403, unknown id 404, malformed body 400")
    void errorCodes() throws Exception {
        String player = (String) register("Player", "player@test.io")[1];
        assertThat(call("GET", "/api/teams/mine", null, null).status()).isEqualTo(401);
        assertThat(call("GET", "/api/teams/mine", "not-a-jwt", null).status()).isEqualTo(401);
        Res forbidden = call("POST", "/api/sports", player, Map.of("name", "X", "teamSize", 2, "rules", "r"));
        assertThat(forbidden.status()).isEqualTo(403);
        assertThat(forbidden.body().get("message").asText()).contains("MANAGE_SPORTS");
        assertThat(call("POST", "/api/tournaments", player, Map.of()).status()).isIn(403, 422);
        assertThat(call("GET", "/api/admin/statistics", player, null).status()).isEqualTo(403);
        Res missing = call("GET", "/api/tournaments/999999", null, null);
        assertThat(missing.status()).isEqualTo(404);
        assertThat(missing.body().get("path").asText()).isEqualTo("/api/tournaments/999999");
        assertThat(call("GET", "/api/tournaments/abc", null, null).status()).isEqualTo(400);
        assertThat(call("GET", "/api/tournaments", null, null).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("Exception 12: a suspended account cannot log in and its token stops working")
    void suspension() throws Exception {
        String admin = admin();
        Object[] p = register("Suspect", "s@test.io");
        String token = (String) p[1];
        assertThat(call("PUT", "/api/users/" + p[0] + "/status", admin, Map.of("status", "SUSPENDED")).status()).isEqualTo(200);
        Res login = call("POST", "/api/auth/login", null, Map.of("email", "s@test.io", "password", PASSWORD));
        assertThat(login.status()).isEqualTo(403);
        assertThat(login.body().get("message").asText()).contains("suspended");
        assertThat(call("GET", "/api/account/me", token, null).status()).isEqualTo(403);
        call("PUT", "/api/users/" + p[0] + "/status", admin, Map.of("status", "ACTIVE"));
        assertThat(call("GET", "/api/account/me", token, null).status()).isEqualTo(200);
        // an administrator cannot suspend himself
        long adminId = call("GET", "/api/account/me", admin, null).body().get("id").asLong();
        assertThat(call("PUT", "/api/users/" + adminId + "/status", admin, Map.of("status", "SUSPENDED")).status()).isEqualTo(409);
    }

    @Test
    @DisplayName("Roles and permissions: assign role, grant/revoke permission; role changes apply immediately")
    void rolesAndPermissions() throws Exception {
        String admin = admin();
        Object[] p = register("Future organizer", "fo@test.io");
        String token = (String) p[1];
        assertThat(call("GET", "/api/tournaments/managed", token, null).status()).isEqualTo(403);
        long organizerRole = roleId(admin, "TOURNAMENT_ORGANIZER");
        call("POST", "/api/users/" + p[0] + "/roles/" + organizerRole, admin, null);
        assertThat(call("GET", "/api/tournaments/managed", token, null).status()).isEqualTo(200);

        JsonNode perms = call("GET", "/api/permissions", admin, null).body();
        long statsPermission = 0;
        for (JsonNode perm : perms) if (perm.get("name").asText().equals("VIEW_STATISTICS")) statsPermission = perm.get("id").asLong();
        assertThat(call("GET", "/api/admin/statistics", token, null).status()).isEqualTo(403);
        call("POST", "/api/roles/" + organizerRole + "/permissions/" + statsPermission, admin, null);
        assertThat(call("GET", "/api/admin/statistics", token, null).status()).isEqualTo(200);
        call("DELETE", "/api/roles/" + organizerRole + "/permissions/" + statsPermission, admin, null);
        assertThat(call("GET", "/api/admin/statistics", token, null).status()).isEqualTo(403);
        assertThat(call("GET", "/api/permissions", token, null).status()).isEqualTo(403);
        assertThat(call("DELETE", "/api/users/" + p[0] + "/roles/" + organizerRole, admin, null).status()).isEqualTo(200);
        long playerRole = roleId(admin, "PLAYER");
        assertThat(call("DELETE", "/api/users/" + p[0] + "/roles/" + playerRole, admin, null).status()).isEqualTo(409);
    }

    @Test
    @DisplayName("University administrator manages only his university: faculties, affiliations, administrators")
    void universityAdministration() throws Exception {
        String admin = admin();
        Res asu = call("POST", "/api/universities", admin, Map.of("name", "Ain Shams University", "location", "Cairo", "firstFaculty", "Engineering"));
        Res cu = call("POST", "/api/universities", admin, Map.of("name", "Cairo University", "location", "Giza"));
        assertThat(cu.body().get("faculties").get(0).get("name").asText()).isEqualTo("General");
        assertThat(call("POST", "/api/universities", admin, Map.of("name", "ain shams university", "location", "x")).status()).isEqualTo(409);

        register("Abdelraouf", "abdelraouf@test.io");
        assertThat(call("POST", "/api/universities/" + asu.id() + "/administrators", admin, Map.of("email", "abdelraouf@test.io")).status()).isEqualTo(200);
        String uniAdmin = login("abdelraouf@test.io", PASSWORD);
        Res faculty = call("POST", "/api/universities/" + asu.id() + "/faculties", uniAdmin, Map.of("name", "Commerce"));
        assertThat(faculty.status()).isEqualTo(201);
        assertThat(call("POST", "/api/universities/" + asu.id() + "/faculties", uniAdmin, Map.of("name", "commerce")).status()).isEqualTo(409);
        assertThat(call("POST", "/api/universities/" + cu.id() + "/faculties", uniAdmin, Map.of("name", "Law")).status()).isEqualTo(403);
        assertThat(call("POST", "/api/universities", uniAdmin, Map.of("name", "New", "location", "x")).status()).isEqualTo(403);

        register("Student", "student@test.io");
        long commerceId = 0;
        for (JsonNode f : faculty.body().get("faculties")) if (f.get("name").asText().equals("Commerce")) commerceId = f.get("id").asLong();
        assertThat(call("POST", "/api/universities/" + asu.id() + "/affiliations", uniAdmin, Map.of("facultyId", commerceId, "email", "student@test.io")).status()).isEqualTo(200);
        assertThat(call("GET", "/api/universities/" + asu.id() + "/members", uniAdmin, null).body()).hasSize(1);
        assertThat(call("POST", "/api/universities/" + asu.id() + "/affiliations", uniAdmin, Map.of("facultyId", commerceId, "email", "ghost@test.io")).status()).isEqualTo(404);
        assertThat(call("DELETE", "/api/universities/" + asu.id() + "/faculties/" + commerceId, uniAdmin, null).status()).isEqualTo(200);
        assertThat(call("GET", "/api/universities/" + asu.id() + "/members", uniAdmin, null).body()).isEmpty();
        assertThat(call("DELETE", "/api/universities/" + cu.id(), admin, null).status()).isEqualTo(204);
    }

    @Test
    @DisplayName("Sports: update rules; the team size is locked once a team uses the sport; venues CRUD")
    void sportsAndVenues() throws Exception {
        String admin = admin();
        Res s = call("POST", "/api/sports", admin, Map.of("name", "Handball", "teamSize", 7, "rules", "Two halves"));
        assertThat(call("PUT", "/api/sports/" + s.id(), admin, Map.of("name", "Handball", "teamSize", 7, "rules", "Two halves of 30 minutes")).status()).isEqualTo(200);
        assertThat(call("POST", "/api/sports", admin, Map.of("name", "Handball", "teamSize", 7, "rules", "x")).status()).isEqualTo(409);
        assertThat(call("POST", "/api/sports", admin, Map.of("name", "Big", "teamSize", 99, "rules", "x")).status()).isEqualTo(422);
        String player = (String) register("Player", "pl@test.io")[1];
        assertThat(call("POST", "/api/teams", player, Map.of("name", "Hand", "sportId", s.id())).status()).isEqualTo(201);
        assertThat(call("PUT", "/api/sports/" + s.id(), admin, Map.of("name", "Handball", "teamSize", 6, "rules", "x")).status()).isEqualTo(409);
        assertThat(call("DELETE", "/api/sports/" + s.id(), admin, null).status()).isEqualTo(409);

        Res v = call("POST", "/api/venues", admin, Map.of("name", "Hall", "location", "Campus", "venueType", "Indoor"));
        assertThat(v.status()).isEqualTo(201);
        assertThat(call("PUT", "/api/venues/" + v.id() + "/availability", admin, Map.of("available", false)).body().get("available").asBoolean()).isFalse();
        assertThat(call("POST", "/api/venues", player, Map.of("name", "X", "location", "Y", "venueType", "Z")).status()).isEqualTo(403);
        assertThat(call("DELETE", "/api/venues/" + v.id(), admin, null).status()).isEqualTo(204);
    }

    @Test
    @DisplayName("Team management: invitations decline (exception 6), member removal, disband")
    void teams() throws Exception {
        String captain = (String) register("Captain", "cap@test.io")[1];
        Object[] omar = register("Omar", "omar@test.io");
        String omarToken = (String) omar[1];
        long sport = call("GET", "/api/sports", null, null).body().get(0).get("id").asLong();
        long team = call("POST", "/api/teams", captain, Map.of("name", "Eagles", "sportId", sport)).id();
        assertThat(call("POST", "/api/teams/" + team + "/invitations", captain, Map.of("email", "omar@test.io")).status()).isEqualTo(201);
        assertThat(call("POST", "/api/teams/" + team + "/invitations", omarToken, Map.of("email", "cap@test.io")).status()).isEqualTo(403);
        long inv = call("GET", "/api/invitations/mine", omarToken, null).body().get(0).get("id").asLong();
        assertThat(call("POST", "/api/invitations/" + inv + "/accept", captain, null).status()).isEqualTo(403);
        assertThat(call("POST", "/api/invitations/" + inv + "/decline", omarToken, null).body().get("status").asText()).isEqualTo("DECLINED");
        assertThat(call("POST", "/api/invitations/" + inv + "/accept", omarToken, null).status()).isEqualTo(409);
        assertThat(call("POST", "/api/teams/" + team + "/join", omarToken, null).status()).isEqualTo(200);
        assertThat(call("GET", "/api/teams/open", omarToken, null).status()).isEqualTo(200);
        assertThat(call("DELETE", "/api/teams/" + team + "/members/" + omar[0], omarToken, null).status()).isEqualTo(200);
        assertThat(call("DELETE", "/api/teams/" + team, omarToken, null).status()).isEqualTo(403);
        assertThat(call("DELETE", "/api/teams/" + team, captain, null).status()).isEqualTo(204);
        assertThat(call("GET", "/api/teams/" + team, captain, null).status()).isEqualTo(404);
    }
}
