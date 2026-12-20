package com.stms.model.competition;

import com.stms.model.DomainException;
import com.stms.model.organization.Venue;
import com.stms.model.user.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Venue conflicts, schedule generation, team membership and invitations. */
class SchedulingAndTeamTest {

    private final Fixture f = new Fixture();

    private KnockoutTournament cupWithFixtures(int teams) {
        KnockoutTournament cup = f.knockout(f.five, 8);
        f.readyTeams(cup, teams);
        cup.generateFixtures(new Random(9));
        return cup;
    }

    @Test
    @DisplayName("Exception 8: 16:00–17:30 conflicts with a match from 17:00; 18:00 is accepted")
    void venueConflict() {
        KnockoutTournament cup = cupWithFixtures(4);
        Match a = cup.getRounds().get(0).getMatches().get(0);
        Match b = cup.getRounds().get(0).getMatches().get(1);
        LocalDate day = LocalDate.now().plusDays(5);
        assertThat(a.scheduleAt(f.field, day, LocalTime.of(17, 0), LocalTime.of(18, 0))).isTrue();

        assertThat(b.scheduleAt(f.field, day, LocalTime.of(16, 0), LocalTime.of(17, 30))).isFalse();
        assertThat(b.getMatchDate()).isNull();
        assertThat(b.scheduleAt(f.field, day, LocalTime.of(18, 0), LocalTime.of(19, 30))).isTrue();
        assertThat(f.field.isSlotFree(day, LocalTime.of(17, 30), LocalTime.of(18, 30))).isFalse();
        assertThat(f.field.isSlotFree(day.plusDays(1), LocalTime.of(17, 30), LocalTime.of(18, 30))).isTrue();
    }

    @Test
    @DisplayName("Scenario 27: rescheduling notifies the teams of the schedule change; own slot is not a conflict")
    void reschedule() {
        KnockoutTournament cup = cupWithFixtures(4);
        Match a = cup.getRounds().get(0).getMatches().get(0);
        LocalDate day = LocalDate.now().plusDays(5);
        a.scheduleAt(f.field, day, LocalTime.of(10, 0), LocalTime.of(11, 30));
        assertThat(a.reschedule(day, LocalTime.of(11, 0), LocalTime.of(12, 30))).isTrue();
        User member = a.getFirstTeam().getMembers().get(0);
        assertThat(member.getNotifications().get(0)).startsWith(member.getNotifications().get(0).substring(0, 16) + " · Schedule change");
    }

    @Test
    @DisplayName("An unavailable venue or a venue not used by the tournament cannot be booked")
    void venueRules() {
        KnockoutTournament cup = cupWithFixtures(4);
        Match a = cup.getRounds().get(0).getMatches().get(0);
        Venue other = new Venue("Hall", "Campus", "Indoor");
        assertThatThrownBy(() -> a.scheduleAt(other, LocalDate.now().plusDays(1), LocalTime.NOON, LocalTime.of(13, 0)))
                .hasMessageContaining("not assigned");
        f.field.setAvailability(false);
        assertThat(a.scheduleAt(f.field, LocalDate.now().plusDays(1), LocalTime.NOON, LocalTime.of(13, 0))).isFalse();
        assertThatThrownBy(() -> cup.generateSchedule(f.field, LocalDate.now())).hasMessageContaining("unavailable");
        assertThatThrownBy(() -> a.scheduleAt(f.field, LocalDate.now(), LocalTime.NOON, LocalTime.of(11, 0)))
                .hasMessageContaining("after the start");
    }

    @Test
    @DisplayName("Generated schedule: rounds on successive days, no overlaps at the venue")
    void generatedSchedule() {
        KnockoutTournament cup = cupWithFixtures(8);
        LocalDate start = LocalDate.now().plusDays(1);
        cup.generateSchedule(f.field, start);
        List<Match> all = cup.getRounds().stream().flatMap(r -> r.getMatches().stream()).toList();
        assertThat(all).allSatisfy(m -> assertThat(m.getMatchDate()).isNotNull());
        for (Match m : all) {
            for (Match n : all) {
                if (m != n) {
                    assertThat(m.overlaps(n.getMatchDate(), n.getStartTime(), n.getEndTime())).isFalse();
                }
            }
        }
        LocalDate lastQuarter = cup.getRounds().get(0).getMatches().stream().map(Match::getMatchDate).max(LocalDate::compareTo).orElseThrow();
        LocalDate firstSemi = cup.getRounds().get(1).getMatches().stream().map(Match::getMatchDate).min(LocalDate::compareTo).orElseThrow();
        assertThat(firstSemi).isAfter(lastQuarter);
        assertThatThrownBy(() -> cup.generateSchedule(f.field, start)).hasMessageContaining("already scheduled");
    }

    @Test
    @DisplayName("Team: captain is first member; size check against the sport; open places")
    void teamRules() {
        User captain = f.player(f.engineering);
        Team team = new Team("Engineering Eagles", f.five, captain);
        assertThat(team.getMembers()).containsExactly(captain);
        assertThat(team.isCaptain(captain)).isTrue();
        assertThat(team.checkSize()).isFalse();
        team.setOpenPlaces(4);
        assertThat(team.checkSize()).isTrue();
        assertThatThrownBy(() -> team.setOpenPlaces(5)).hasMessageContaining("between 0 and 4");
        User joiner = f.player(f.engineering);
        team.addMember(joiner);
        assertThat(team.getOpenPlaces()).isEqualTo(3);
        assertThat(team.addMember(joiner)).isFalse();
        assertThatThrownBy(() -> team.removeMember(captain)).hasMessageContaining("captain");
        team.removeMember(joiner);
        assertThat(team.getMembers()).hasSize(1);
        f.players(4, f.engineering).forEach(team::addMember);
        assertThatThrownBy(() -> team.addMember(f.player(f.engineering))).hasMessageContaining("full");
    }

    @Test
    @DisplayName("Invitations: notification on send, accept adds the member, exception 6 decline keeps the open place")
    void invitations() {
        User captain = f.player(f.engineering);
        Team team = new Team("Eagles", f.five, captain);
        team.setOpenPlaces(4);
        User omar = f.player(f.engineering);
        TeamInvitation inv = team.invite(omar);
        assertThat(omar.getNotifications().get(0)).contains("Team invitation");
        assertThatThrownBy(() -> team.invite(omar)).hasMessageContaining("pending invitation");
        inv.accept();
        assertThat(team.isMember(omar)).isTrue();
        assertThat(team.getOpenPlaces()).isEqualTo(3);
        assertThatThrownBy(inv::decline).hasMessageContaining("already been answered");

        User other = f.player(f.engineering);
        TeamInvitation declined = team.invite(other);
        declined.decline();
        assertThat(declined.getStatus()).isEqualTo(InvitationStatus.DECLINED);
        assertThat(team.getOpenPlaces()).isEqualTo(3);
        assertThat(team.isMember(other)).isFalse();
        assertThatThrownBy(() -> team.invite(omar)).isInstanceOf(DomainException.class).hasMessageContaining("already a member");
    }
}
