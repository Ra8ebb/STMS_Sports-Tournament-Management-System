package com.stms.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.stms.config.DemoDataSeeder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/** The demonstration data replays the scenario through the domain and persists consistently. */
class DemoDataSeederApiTest extends ApiTestSupport {

    @Autowired
    private DemoDataSeeder seeder;

    @Autowired
    private TransactionTemplate tx;

    @Test
    @DisplayName("Seeded cup has played semi-finals with the winners in the final; league has standings")
    void seededData() throws Exception {
        tx.executeWithoutResult(s -> seeder.seed());

        JsonNode list = call("GET", "/api/tournaments", null, null).body();
        assertThat(list.get("total").asInt()).isEqualTo(6); // the cancelled one is hidden
        long cupId = 0, leagueId = 0;
        for (JsonNode t : list.get("items")) {
            if (t.get("name").asText().equals("Ain Shams 5-a-side Cup")) {
                cupId = t.get("id").asLong();
                assertThat(t.get("placesUsed").asInt()).isEqualTo(4);
            }
            if (t.get("name").asText().equals("Faculty Football League")) leagueId = t.get("id").asLong();
        }
        JsonNode rounds = call("GET", "/api/tournaments/" + cupId + "/rounds", null, null).body();
        JsonNode fin = rounds.get(1).get("matches").get(0);
        assertThat(fin.get("firstTeam").isNull()).isFalse();
        assertThat(fin.get("secondTeam").isNull()).isFalse();
        assertThat(rounds.toString()).contains("Engineering Eagles");
        JsonNode standings = call("GET", "/api/tournaments/" + leagueId + "/standings", null, null).body();
        assertThat(standings).hasSize(4);
        int played = 0;
        for (JsonNode s : standings) played += s.get("played").asInt();
        assertThat(played).isEqualTo(6);

        String ali = login("ali@stms.demo", DemoDataSeeder.DEMO_PASSWORD);
        assertThat(call("GET", "/api/matches/assigned", ali, null).body()).hasSize(2);
        String sally = login("sally@stms.demo", DemoDataSeeder.DEMO_PASSWORD);
        assertThat(call("GET", "/api/reports", sally, null).body()).hasSize(1);
    }
}
