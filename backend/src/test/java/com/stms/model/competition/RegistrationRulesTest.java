package com.stms.model.competition;

import com.stms.model.DomainException;
import com.stms.model.user.AccountStatus;
import com.stms.model.user.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Registration checks (open, eligible, capacity, duplicate, team size) and team formation. */
class RegistrationRulesTest {

    private final Fixture f = new Fixture();

    @Test
    @DisplayName("Individual registration succeeds and the player receives a confirmation")
    void individualRegistration() {
        KnockoutTournament cup = f.knockout(f.five, 4);
        User p = f.player(f.engineering);
        IndividualRegistration r = cup.registerUser(p);
        assertThat(r.getStatus()).isEqualTo(RegistrationStatus.PENDING);
        assertThat(p.getNotifications().get(0)).contains("Registration received");
        assertThat(p.getUnreadNotifications()).isEqualTo(1);
    }

    @Test
    @DisplayName("Exception 1: registration outside the registration period is rejected")
    void closedPeriod() {
        KnockoutTournament cup = f.knockout(f.five, 4);
        LocalDate past = LocalDate.now().minusDays(20);
        cup.setDates(past, past.plusDays(5), past.plusDays(6), past.plusDays(8));
        assertThatThrownBy(() -> cup.registerUser(f.player(f.engineering)))
                .isInstanceOf(DomainException.class).hasMessageContaining("not open");
    }

    @Test
    @DisplayName("Exception 2: a player of another university (or faculty) is not eligible")
    void eligibility() {
        KnockoutTournament cup = f.knockout(f.five, 4);
        User outsider = f.player(f.cu.getFaculties().get(0));
        assertThatThrownBy(() -> cup.registerUser(outsider)).hasMessageContaining("not eligible");

        KnockoutTournament facultyCup = f.open(new KnockoutTournament("Eng cup", "", f.five, f.asu, f.engineering, f.organizer), 4, true);
        assertThatThrownBy(() -> facultyCup.registerUser(f.player(f.commerce))).hasMessageContaining("not eligible");
        assertThat(facultyCup.registerUser(f.player(f.engineering))).isNotNull();

        User suspended = f.player(f.engineering);
        suspended.setAccountStatus(AccountStatus.SUSPENDED);
        assertThat(cup.isEligible(suspended)).isFalse();
    }

    @Test
    @DisplayName("Exception 3: a duplicate registration is rejected (also via a team)")
    void duplicate() {
        LeagueTournament league = f.league(f.five, 4);
        User p = f.player(f.engineering);
        league.registerUser(p);
        assertThatThrownBy(() -> league.registerUser(p)).hasMessageContaining("already registered");

        List<User> members = f.players(4, f.engineering);
        members.add(p);
        Team team = f.team("Team with p", f.five, members);
        assertThatThrownBy(() -> league.registerTeam(team)).hasMessageContaining("already registered");
    }

    @Test
    @DisplayName("Exception 4: a full tournament rejects a fifth team")
    void capacity() {
        KnockoutTournament cup = f.knockout(f.five, 4);
        for (int i = 0; i < 4; i++) {
            cup.registerTeam(f.team("T" + i, f.five, f.players(5, f.engineering)));
        }
        Team fifth = f.team("Fifth", f.five, f.players(5, f.engineering));
        assertThatThrownBy(() -> cup.registerTeam(fifth)).hasMessageContaining("full");
        assertThatThrownBy(() -> cup.registerUser(f.player(f.engineering))).hasMessageContaining("full");
    }

    @Test
    @DisplayName("Individuals fill places of teamSize players; capacity counts partial places")
    void individualCapacity() {
        KnockoutTournament cup = f.knockout(f.five, 2);
        cup.registerTeam(f.team("T", f.five, f.players(5, f.engineering)));
        for (User p : f.players(5, f.engineering)) cup.registerUser(p); // fills the 2nd place
        assertThat(cup.placesUsed()).isEqualTo(2);
        assertThatThrownBy(() -> cup.registerUser(f.player(f.engineering))).hasMessageContaining("full");
    }

    @Test
    @DisplayName("Exception 5: a team of 3 cannot enter a 5-a-side tournament without open places")
    void teamSizeRule() {
        LeagueTournament league = f.league(f.five, 4); // open places NOT allowed
        Team three = f.team("Three", f.five, f.players(3, f.engineering));
        assertThatThrownBy(() -> league.registerTeam(three)).hasMessageContaining("team size rule");
        three.setOpenPlaces(2);
        assertThatThrownBy(() -> league.registerTeam(three)).hasMessageContaining("does not allow teams with open places");

        KnockoutTournament cup = f.knockout(f.five, 4); // open places allowed (scenario step 12)
        assertThat(cup.registerTeam(three)).isNotNull();
    }

    @Test
    @DisplayName("A team of another sport is rejected")
    void wrongSport() {
        KnockoutTournament cup = f.knockout(f.five, 4);
        Team single = f.team("Solo", f.singles, f.players(1, f.engineering));
        assertThatThrownBy(() -> cup.registerTeam(single)).hasMessageContaining("this tournament is for");
    }

    @Test
    @DisplayName("Exception 13: withdrawal frees the place, but only while registration is open")
    void withdraw() {
        LeagueTournament league = f.league(f.five, 4);
        User p = f.player(f.engineering);
        IndividualRegistration r = league.registerUser(p);
        r.withdraw();
        assertThat(r.getStatus()).isEqualTo(RegistrationStatus.WITHDRAWN);
        assertThat(league.isAlreadyRegistered(p)).isFalse();
        IndividualRegistration again = league.registerUser(p);
        league.setStatus(TournamentStatus.REGISTRATION_CLOSED);
        assertThatThrownBy(again::withdraw).hasMessageContaining("closed");
    }

    @Test
    @DisplayName("Exception 7: 12 approved individuals with team size 5 form 2 random teams; 2 are unplaced")
    void randomTeamFormation() {
        KnockoutTournament cup = f.knockout(f.five, 4);
        List<User> players = f.players(12, f.engineering);
        players.forEach(cup::registerUser);
        cup.setStatus(TournamentStatus.REGISTRATION_CLOSED);
        cup.getRegistrations().forEach(Registration::approve);

        List<Team> teams = cup.formTeamsRandomly(new Random(42));

        assertThat(teams).hasSize(2).allSatisfy(t -> {
            assertThat(t.getMembers()).hasSize(5);
            assertThat(t.isFormedAutomatically()).isTrue();
            assertThat(t.getCaptain()).isNull();
            assertThat(t.checkSize()).isTrue();
        });
        assertThat(cup.unplacedIndividualPlayers()).hasSize(2);
        assertThat(cup.placesUsed()).isEqualTo(3); // 2 formed teams + 1 partial place for the 2 waiting players
        assertThatThrownBy(cup::formTeamsRandomly).hasMessageContaining("Not enough");
    }

    @Test
    @DisplayName("Team formation is refused while registration is open")
    void formationNeedsClosedRegistration() {
        KnockoutTournament cup = f.knockout(f.five, 4);
        assertThatThrownBy(cup::formTeamsRandomly).hasMessageContaining("Close the registration");
    }

    @Test
    @DisplayName("Tournament details are validated (dates, capacity, faculty of host)")
    void validateDetails() {
        KnockoutTournament t = new KnockoutTournament("X", "", f.five, f.asu, null, f.organizer);
        LocalDate d = LocalDate.now();
        t.setDates(d, d.minusDays(1), d, d);
        t.updateConfiguration("r", 4, false);
        assertThatThrownBy(t::validateDetails).hasMessageContaining("close on or after");
        t.setDates(d, d.plusDays(1), d, d);
        assertThatThrownBy(t::validateDetails).hasMessageContaining("start on or after");
        t.setDates(d, d, d.plusDays(1), d);
        assertThatThrownBy(t::validateDetails).hasMessageContaining("end date");
        t.setDates(d, d, d, d);
        t.updateConfiguration("r", 1, false);
        assertThatThrownBy(t::validateDetails).hasMessageContaining("between 2 and 128");
        KnockoutTournament wrongFaculty = new KnockoutTournament("Y", "", f.five, f.asu, f.cu.getFaculties().get(0), f.organizer);
        wrongFaculty.setDates(d, d, d, d);
        wrongFaculty.updateConfiguration("r", 4, false);
        assertThatThrownBy(wrongFaculty::validateDetails).hasMessageContaining("faculty must belong");
    }

    @Test
    @DisplayName("Exception 11: cancelling; a completed or cancelled tournament cannot be cancelled again")
    void cancel() {
        KnockoutTournament t = f.knockout(f.five, 4);
        t.cancel();
        assertThat(t.getStatus()).isEqualTo(TournamentStatus.CANCELLED);
        assertThat(t.isRegistrationOpen()).isFalse();
        assertThatThrownBy(t::cancel).isInstanceOf(DomainException.class);
    }
}
