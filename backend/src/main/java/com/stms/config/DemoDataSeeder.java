package com.stms.config;

import com.stms.control.support.Permissions;
import com.stms.model.competition.CompetitionData;
import com.stms.model.competition.KnockoutTournament;
import com.stms.model.competition.LeagueTournament;
import com.stms.model.competition.Match;
import com.stms.model.competition.MatchStatus;
import com.stms.model.competition.Registration;
import com.stms.model.competition.RegistrationStatus;
import com.stms.model.competition.Report;
import com.stms.model.competition.Round;
import com.stms.model.competition.Team;
import com.stms.model.competition.TeamInvitation;
import com.stms.model.competition.Tournament;
import com.stms.model.competition.TournamentStatus;
import com.stms.model.organization.Faculty;
import com.stms.model.organization.OrganizationData;
import com.stms.model.organization.Sport;
import com.stms.model.organization.University;
import com.stms.model.organization.Venue;
import com.stms.model.user.Role;
import com.stms.model.user.User;
import com.stms.model.user.UserData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Loads realistic demonstration data (STMS_DEMO_DATA=true) by replaying the normal use-case
 * scenario through the real domain methods: accounts and roles, Ain Shams University and its
 * faculties, venues, teams and invitations, registrations, random team formation, a Knockout cup
 * with played semi-finals, a League with standings, open tournaments, a cancelled tournament and a
 * report. It only runs when the database contains no tournaments.
 * <p>
 * All demo accounts use the password {@value #DEMO_PASSWORD} – for local demonstrations only.
 */
@Component
@Order(2)
public class DemoDataSeeder implements ApplicationRunner {

    public static final String DEMO_PASSWORD = "Stms@2026";
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final boolean enabled;
    private final UserData userData;
    private final OrganizationData org;
    private final CompetitionData competition;
    private final Random random = new Random(7);

    public DemoDataSeeder(@Value("${stms.demo-data:false}") boolean enabled, UserData userData,
                          OrganizationData org, CompetitionData competition) {
        this.enabled = enabled;
        this.userData = userData;
        this.org = org;
        this.competition = competition;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!enabled || !competition.findAllTournaments().isEmpty()) {
            return;
        }
        seed();
        log.info("Demo data loaded. Log in with e.g. sally@stms.demo / {}", DEMO_PASSWORD);
    }

    private Role role(String name) {
        return userData.findRoleByName(name).orElseThrow();
    }

    private User user(String name, String email, String roleName) {
        return userData.findUserByEmail(email)
                .orElseGet(() -> userData.saveUser(new User(name, email, DEMO_PASSWORD, role(roleName))));
    }

    private Sport sport(String name) {
        return org.findSportByName(name).orElseThrow();
    }

    public void seed() {
        LocalDate today = LocalDate.now();

        // ---------------------------------------------------------------- 1–2 accounts and roles
        User sally = user("Sally Hassan", "sally@stms.demo", Permissions.ROLE_SYSTEM_ADMIN);
        User abdelrahman = user("Abdelrahman Mostafa", "abdelrahman@stms.demo", Permissions.ROLE_PLAYER);
        abdelrahman.assignRole(role(Permissions.ROLE_ORGANIZER));
        User ali = user("Ali Mahmoud", "ali@stms.demo", Permissions.ROLE_REFEREE);
        User mona = user("Mona Adel", "mona@stms.demo", Permissions.ROLE_REFEREE);
        User abdelraouf = user("Abdelraouf Samir", "abdelraouf@stms.demo", Permissions.ROLE_PLAYER);
        User shahid = user("Shahid Karim", "shahid@stms.demo", Permissions.ROLE_PLAYER);
        User omar = user("Omar Farouk", "omar@stms.demo", Permissions.ROLE_PLAYER);

        String[] names = {"Youssef Nabil", "Karim Ashraf", "Hassan Tarek", "Mahmoud Ehab", "Ziad Wael",
                "Mostafa Hany", "Amr Sherif", "Tarek Fawzy", "Islam Gamal", "Adham Reda",
                "Seif Khaled", "Marwan Osama", "Hazem Yasser", "Fady Nader", "Bassem Lotfy",
                "Ahmed Saber", "Mohamed Zaki", "Nour Eldin", "Ibrahim Salah", "Khaled Magdy",
                "Omar Hesham", "Yehia Kamal", "Sherif Mounir", "Ramy Fathy", "Hossam Adly",
                "Ayman Rashad", "Walid Sobhy", "Tamer Lamei"};
        List<User> players = new ArrayList<>();
        for (String n : names) {
            String email = n.toLowerCase().replace(' ', '.') + "@stms.demo";
            players.add(user(n, email, Permissions.ROLE_PLAYER));
        }
        User laila = user("Laila Mansour", "laila@stms.demo", Permissions.ROLE_PLAYER);
        User nada = user("Nada Ibrahim", "nada@stms.demo", Permissions.ROLE_PLAYER);
        User cairoPlayer = user("Mariam Selim", "mariam@stms.demo", Permissions.ROLE_PLAYER);

        // ---------------------------------------------------------------- 3 universities and faculties
        University asu = org.saveUniversity(new University("Ain Shams University", "Abbassia, Cairo", "Faculty of Engineering"));
        Faculty engineering = asu.getFaculties().get(0);
        Faculty commerce = asu.addFaculty("Faculty of Commerce");
        Faculty science = asu.addFaculty("Faculty of Science");
        University cu = org.saveUniversity(new University("Cairo University", "Giza", "Faculty of Engineering"));
        Faculty cuMedicine = cu.addFaculty("Faculty of Medicine");
        org.saveUniversity(asu);
        org.saveUniversity(cu);

        asu.addAdministrator(abdelraouf);
        abdelraouf.assignRole(role(Permissions.ROLE_UNIVERSITY_ADMIN));
        for (User u : List.of(shahid, omar, abdelraouf, laila)) asu.affiliateUser(engineering, u);
        asu.affiliateUser(science, nada);
        cu.affiliateUser(cuMedicine, cairoPlayer);
        for (int i = 0; i < players.size(); i++) {
            Faculty f = i < 10 ? engineering : (i < 19 ? commerce : science);
            asu.affiliateUser(f, players.get(i));
        }

        // ---------------------------------------------------------------- 6 venues
        Venue fieldA = org.saveVenue(new Venue("Engineering Field A", "Abbassia Campus, Cairo", "Football field"));
        Venue fieldB = org.saveVenue(new Venue("Science Field B", "Abbassia Campus, Cairo", "Football field"));
        Venue hall = org.saveVenue(new Venue("Main Sports Hall", "Abbassia Campus, Cairo", "Indoor hall"));
        Venue court = org.saveVenue(new Venue("Commerce Court", "Abbassia Campus, Cairo", "Basketball court"));
        Venue cuHall = org.saveVenue(new Venue("Cairo University Indoor Hall", "Giza", "Indoor hall"));
        Venue old = org.saveVenue(new Venue("Old Tennis Courts", "Abbassia Campus, Cairo", "Tennis court"));
        old.setAvailability(false);

        Sport five = sport("Football 5-a-side");

        // ---------------------------------------------------------------- 4–5 the 5-a-side cup (Knockout)
        KnockoutTournament cup = new KnockoutTournament("Ain Shams 5-a-side Cup",
                "Spring knockout cup between the faculties of Ain Shams University. Four teams, single elimination.",
                five, asu, null, abdelrahman);
        cup.setDates(today.minusDays(10), today, today, today.plusDays(7));
        cup.updateConfiguration("FIFA futsal rules adapted for 5-a-side: two halves of 20 minutes; knockout ties are decided by penalties.",
                4, true);
        cup.validateDetails();
        competition.saveTournament(cup);
        cup.addVenue(fieldA);

        // 9–13 Engineering Eagles: Shahid creates, invites Omar and two players, sets 1 open place, another player joins.
        Team eagles = new Team("Engineering Eagles", five, shahid);
        competition.saveTeam(eagles);
        for (User invited : List.of(omar, players.get(0), players.get(1))) {
            TeamInvitation inv = eagles.invite(invited);
            competition.saveTeam(eagles);
            inv.accept();
        }
        eagles.setOpenPlaces(1);
        // 14 Commerce Lions (complete team)
        Team lions = new Team("Commerce Lions", five, players.get(10));
        competition.saveTeam(lions);
        for (int i = 11; i <= 14; i++) {
            lions.invite(players.get(i)).accept();
        }
        competition.saveTeam(lions);
        // 12 register Eagles with 1 open place, 13 then a player joins through the open place
        cup.registerTeam(eagles);
        eagles.addMember(players.get(2));
        cup.registerTeam(lions);
        // 15 ten individual registrations
        List<User> individuals = new ArrayList<>(players.subList(3, 10));
        individuals.addAll(players.subList(15, 18));
        for (User p : individuals) cup.registerUser(p);
        competition.saveTournament(cup);
        // 16 registration closes, organizer approves; 17 random team formation; 18 confirm formed teams
        cup.setStatus(TournamentStatus.REGISTRATION_CLOSED);
        cup.getRegistrations().stream().filter(r -> r.getStatus() == RegistrationStatus.PENDING).forEach(Registration::approve);
        competition.saveTeams(cup.formTeamsRandomly(random));
        competition.saveTournament(cup);
        cup.getRegistrations().stream().filter(r -> r.getStatus() == RegistrationStatus.PENDING).forEach(Registration::approve);
        // 19 fixtures, 20 schedule, 21 referees
        cup.generateFixtures(random);
        competition.saveTournament(cup);
        cup.generateSchedule(fieldA, today);
        competition.saveTournament(cup);
        Round semis = cup.getRounds().get(0);
        Match sf1 = semis.getMatches().get(0);
        Match sf2 = semis.getMatches().get(1);
        Match fin = cup.getRounds().get(1).getMatches().get(0);
        sf1.addReferee(ali);
        sf2.addReferee(mona);
        fin.addReferee(ali);
        // 22–26 semi-finals played
        // Engineering Eagles win their semi-final, as in the scenario (3 – 1).
        play(sf1, ali, sf1.getFirstTeam().equals(eagles) ? 3 : 1, sf1.getFirstTeam().equals(eagles) ? 1 : 3);
        play(sf2, mona, sf2.getSecondTeam().equals(eagles) ? 1 : 2, sf2.getSecondTeam().equals(eagles) ? 3 : 0);
        competition.saveTournament(cup);

        // ---------------------------------------------------------------- 29 Faculty Football League (League)
        LeagueTournament league = new LeagueTournament("Faculty Football League",
                "Round-robin league of the Ain Shams faculties. 3 points for a win, 1 for a draw.",
                five, asu, null, abdelrahman);
        league.setDates(today.minusDays(14), today, today, today.plusDays(10));
        league.updateConfiguration("Each team plays every other team once. Ranking: points, then wins, then fewer losses.", 4, false);
        league.setPoints(3, 1, 0);
        league.validateDetails();
        competition.saveTournament(league);
        league.addVenue(fieldB);
        Team strikers = completeTeam("Science Strikers", five, players.get(19), players.subList(20, 24));
        Team falcons = completeTeam("Engineering Falcons", five, laila, List.of(players.get(24), players.get(25), players.get(26), players.get(27)));
        Team eagles2 = completeTeam("Abbassia United", five, players.get(3), players.subList(4, 8));
        Team lions2 = completeTeam("Commerce Titans", five, players.get(15), List.of(players.get(16), players.get(17), players.get(18), players.get(14)));
        for (Team t : List.of(strikers, falcons, eagles2, lions2)) {
            league.registerTeam(t);
        }
        competition.saveTournament(league);
        league.setStatus(TournamentStatus.REGISTRATION_CLOSED);
        league.getRegistrations().forEach(Registration::approve);
        league.generateFixtures(random);
        competition.saveTournament(league);
        league.generateSchedule(fieldB, today);
        competition.saveTournament(league);
        for (Round r : league.getRounds()) {
            for (Match m : r.getMatches()) m.addReferee(mona);
        }
        Round md1 = league.getRounds().get(0);
        play(md1.getMatches().get(0), mona, 2, 0);
        play(md1.getMatches().get(1), mona, 1, 3);
        play(league.getRounds().get(1).getMatches().get(0), mona, 1, 1); // the 1–1 draw of Matchday 2
        competition.saveTournament(league);

        // ---------------------------------------------------------------- open and upcoming tournaments
        KnockoutTournament volley = new KnockoutTournament("Ain Shams Volleyball Open",
                "Knockout volleyball tournament open to all Ain Shams students. Teams of six; open places allowed.",
                sport("Volleyball"), asu, null, abdelrahman);
        volley.setDates(today.minusDays(2), today.plusDays(12), today.plusDays(15), today.plusDays(20));
        volley.updateConfiguration("Best of three sets to 25 points; deciding set to 15.", 8, true);
        volley.validateDetails();
        competition.saveTournament(volley);
        volley.addVenue(hall);
        volley.registerUser(nada);
        volley.registerUser(players.get(8));

        LeagueTournament tt = new LeagueTournament("Engineering Table Tennis League",
                "Singles round-robin league for the Faculty of Engineering.",
                sport("Table Tennis Singles"), asu, engineering, abdelrahman);
        tt.setDates(today.minusDays(1), today.plusDays(9), today.plusDays(11), today.plusDays(25));
        tt.updateConfiguration("Best of five games to 11 points.", 12, false);
        tt.validateDetails();
        competition.saveTournament(tt);
        tt.addVenue(hall);
        tt.registerUser(players.get(9));

        KnockoutTournament basket = new KnockoutTournament("Inter-faculty Basketball Cup",
                "Basketball knockout for the faculties of Ain Shams University. Registration opens soon.",
                sport("Basketball"), asu, null, abdelrahman);
        basket.setDates(today.plusDays(5), today.plusDays(20), today.plusDays(25), today.plusDays(30));
        basket.updateConfiguration("FIBA rules, four quarters of 10 minutes.", 8, true);
        basket.validateDetails();
        competition.saveTournament(basket);
        basket.addVenue(court);

        LeagueTournament cairo = new LeagueTournament("Cairo University Tennis Doubles League",
                "Doubles league hosted by Cairo University.", sport("Tennis Doubles"), cu, null, abdelrahman);
        cairo.setDates(today.minusDays(3), today.plusDays(14), today.plusDays(16), today.plusDays(30));
        cairo.updateConfiguration("Best of three sets with match tie-break.", 6, true);
        cairo.validateDetails();
        competition.saveTournament(cairo);
        cairo.addVenue(cuHall);

        // exception 11: a tournament without registrations is cancelled
        KnockoutTournament cancelled = new KnockoutTournament("Winter Tennis Singles Cup",
                "Cancelled: no registrations were received.", sport("Tennis Singles"), asu, null, abdelrahman);
        cancelled.setDates(today.minusDays(20), today.plusDays(1), today.plusDays(3), today.plusDays(5));
        cancelled.updateConfiguration("Best of three sets.", 8, false);
        cancelled.validateDetails();
        competition.saveTournament(cancelled);
        cancelled.cancel();

        // 31 a participation report covering both football tournaments
        competition.saveReport(new Report("Spring participation report", sally, List.of(cup, league)));
    }

    private Team completeTeam(String name, Sport sport, User captain, List<User> others) {
        Team team = new Team(name, sport, captain);
        competition.saveTeam(team);
        for (User u : others) {
            team.invite(u).accept();
        }
        team.setOpenPlaces(0);
        competition.saveTeam(team);
        return team;
    }

    private void play(Match match, User referee, int first, int second) {
        match.setStatus(MatchStatus.IN_PROGRESS);
        match.setStatus(MatchStatus.FINISHED);
        match.recordResult(referee, first, second);
    }
}
