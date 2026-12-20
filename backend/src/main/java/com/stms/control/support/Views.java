package com.stms.control.support;

import com.stms.model.competition.IndividualRegistration;
import com.stms.model.competition.LeagueTournament;
import com.stms.model.competition.Match;
import com.stms.model.competition.Registration;
import com.stms.model.competition.Report;
import com.stms.model.competition.Result;
import com.stms.model.competition.Round;
import com.stms.model.competition.Standing;
import com.stms.model.competition.Team;
import com.stms.model.competition.TeamInvitation;
import com.stms.model.competition.TeamRegistration;
import com.stms.model.competition.Tournament;
import com.stms.model.organization.Faculty;
import com.stms.model.organization.Sport;
import com.stms.model.organization.University;
import com.stms.model.organization.Venue;
import com.stms.model.user.Permission;
import com.stms.model.user.Role;
import com.stms.model.user.User;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;

/**
 * Data transfer objects returned by the REST API, and their mapping from entities. Entities are
 * never serialised directly: the views expose only what the client needs (no password hashes,
 * no lazy proxies) and break the bidirectional associations.
 */
public final class Views {

    private Views() {
    }

    // ================================================================ small references

    public record Ref(Long id, String name) {
    }

    public static Ref ref(User u) {
        return u == null ? null : new Ref(u.getUserId(), u.getFullName());
    }

    public static Ref ref(Team t) {
        return t == null ? null : new Ref(t.getTeamId(), t.getName());
    }

    public static Ref ref(Faculty f) {
        return f == null ? null : new Ref(f.getFacultyId(), f.getName());
    }

    public static Ref ref(University u) {
        return u == null ? null : new Ref(u.getUniversityId(), u.getName());
    }

    // ================================================================ users

    public record UserSummary(Long id, String fullName, String email, String accountStatus, List<String> roles,
                              Ref faculty, Ref university) {
    }

    public static UserSummary summary(User u) {
        Faculty f = u.getAffiliatedFaculty();
        return new UserSummary(u.getUserId(), u.getFullName(), u.getEmail(), u.getAccountStatus().name(),
                u.getRoles().stream().map(Role::getName).sorted().toList(), ref(f), f == null ? null : ref(f.getUniversity()));
    }

    public record UserView(Long id, String fullName, String email, String accountStatus, List<String> roles,
                           List<String> permissions, Ref faculty, Ref university, Ref administeredUniversity,
                           int unreadNotifications) {
    }

    public static UserView user(User u) {
        Faculty f = u.getAffiliatedFaculty();
        List<String> permissions = u.getRoles().stream().flatMap(r -> r.getPermissions().stream())
                .map(Permission::getName).distinct().sorted().toList();
        return new UserView(u.getUserId(), u.getFullName(), u.getEmail(), u.getAccountStatus().name(),
                u.getRoles().stream().map(Role::getName).sorted().toList(), permissions, ref(f),
                f == null ? null : ref(f.getUniversity()), ref(u.getAdministeredUniversity()), u.getUnreadNotifications());
    }

    public record AuthResponse(String token, long expiresIn, UserView user) {
    }

    public record PermissionView(Long id, String name, String description) {
    }

    public static PermissionView permission(Permission p) {
        return new PermissionView(p.getPermissionId(), p.getName(), p.getDescription());
    }

    public record RoleView(Long id, String name, String description, List<PermissionView> permissions) {
    }

    public static RoleView role(Role r) {
        return new RoleView(r.getRoleId(), r.getName(), r.getDescription(),
                r.getPermissions().stream().map(Views::permission)
                        .sorted((a, b) -> a.name().compareTo(b.name())).toList());
    }

    public record NotificationView(String text, String receivedAt, String category, String message, boolean unread) {
    }

    /** Splits "yyyy-MM-dd HH:mm · Category · message" back into its parts for display. */
    public static List<NotificationView> notifications(User u) {
        List<String> all = u.getNotifications();
        int unread = u.getUnreadNotifications();
        return java.util.stream.IntStream.range(0, all.size()).mapToObj(i -> {
            String text = all.get(i);
            String[] parts = text.split(" · ", 3);
            String at = parts.length > 0 ? parts[0] : "";
            String category = parts.length == 3 ? parts[1] : "Notification";
            String message = parts.length == 3 ? parts[2] : (parts.length == 2 ? parts[1] : text);
            return new NotificationView(text, at, category, message, i < unread);
        }).toList();
    }

    // ================================================================ organisation

    public record SportView(Long id, String name, int teamSize, String rules) {
    }

    public static SportView sport(Sport s) {
        return new SportView(s.getSportId(), s.getName(), s.getTeamSize(), s.getRules());
    }

    public record FacultyView(Long id, String name, int memberCount) {
    }

    public record UniversityView(Long id, String name, String location, List<FacultyView> faculties,
                                 List<UserSummary> administrators) {
    }

    public static UniversityView university(University u) {
        return new UniversityView(u.getUniversityId(), u.getName(), u.getLocation(),
                u.getFaculties().stream().map(f -> new FacultyView(f.getFacultyId(), f.getName(), f.getAffiliatedUsers().size())).toList(),
                u.getAdministrators().stream().map(Views::summary).toList());
    }

    public record VenueView(Long id, String name, String location, String venueType, boolean available,
                            long scheduledMatches) {
    }

    public static VenueView venue(Venue v) {
        long scheduled = v.getMatches().stream().filter(m -> m.getMatchDate() != null
                && m.getStatus() != com.stms.model.competition.MatchStatus.CANCELLED).count();
        return new VenueView(v.getVenueId(), v.getName(), v.getLocation(), v.getVenueType(), v.isAvailable(), scheduled);
    }

    // ================================================================ tournaments

    public record TournamentSummary(Long id, String name, String description, String format, String status,
                                    SportView sport, Ref hostUniversity, String location, Ref faculty, Ref organizer,
                                    LocalDate registrationOpenDate, LocalDate registrationCloseDate,
                                    LocalDate startDate, LocalDate endDate, int maxParticipants, int placesUsed,
                                    boolean allowsOpenPlaces, boolean registrationOpen, Ref champion) {
    }

    public static TournamentSummary tournamentSummary(Tournament t) {
        return new TournamentSummary(t.getTournamentId(), t.getName(), t.getDescription(), format(t), t.getStatus().name(),
                sport(t.getSport()), ref(t.getHostUniversity()), t.getHostUniversity().getLocation(),
                ref(t.getLimitedToFaculty()), ref(t.getOrganizer()), t.getRegistrationOpenDate(), t.getRegistrationCloseDate(),
                t.getStartDate(), t.getEndDate(), t.getMaxParticipants(), t.placesUsed(), t.isAllowsOpenPlaces(),
                t.isRegistrationOpen(), ref(t.getChampion()));
    }

    public record LeaguePoints(int win, int draw, int loss) {
    }

    public record ViewerState(boolean registered, boolean canManage) {
    }

    public record TournamentDetail(TournamentSummary summary, String rules, List<VenueView> venues,
                                   LeaguePoints points, int approvedTeams, int pendingRegistrations,
                                   int individualRegistrations, int teamRegistrations, boolean hasFixtures,
                                   int roundsCount, ViewerState viewer) {
    }

    public static TournamentDetail tournamentDetail(Tournament t, ViewerState viewer) {
        LeaguePoints points = org.hibernate.Hibernate.unproxy(t) instanceof LeagueTournament l
                ? new LeaguePoints(l.getPointsForWin(), l.getPointsForDraw(), l.getPointsForLoss()) : null;
        int pending = (int) t.getRegistrations().stream()
                .filter(r -> r.getStatus() == com.stms.model.competition.RegistrationStatus.PENDING).count();
        int individual = (int) t.getRegistrations().stream().filter(r -> r instanceof IndividualRegistration && r.isActive()).count();
        int team = (int) t.getRegistrations().stream().filter(r -> r instanceof TeamRegistration && r.isActive()).count();
        return new TournamentDetail(tournamentSummary(t), t.getRules(), t.getVenues().stream().map(Views::venue).toList(),
                points, t.participatingTeams().size(), pending, individual, team, t.hasFixtures(), t.getRounds().size(), viewer);
    }

    public static String format(Tournament t) {
        return t.isKnockout() ? "KNOCKOUT" : "LEAGUE";
    }

    // ================================================================ registrations

    public record RegistrationView(Long id, String type, String status, LocalDate registrationDate,
                                   Ref tournament, String tournamentStatus, UserSummary user, Ref team,
                                   List<String> teamMembers, boolean formedAutomatically) {
    }

    public static RegistrationView registration(Registration r) {
        Tournament t = r.getTournament();
        if (r instanceof IndividualRegistration ir) {
            return new RegistrationView(r.getRegistrationId(), "INDIVIDUAL", r.getStatus().name(), r.getRegistrationDate(),
                    new Ref(t.getTournamentId(), t.getName()), t.getStatus().name(), summary(ir.getUser()), null, List.of(), false);
        }
        Team team = ((TeamRegistration) r).getTeam();
        return new RegistrationView(r.getRegistrationId(), "TEAM", r.getStatus().name(), r.getRegistrationDate(),
                new Ref(t.getTournamentId(), t.getName()), t.getStatus().name(), null, ref(team),
                team.getMembers().stream().map(User::getFullName).toList(), team.isFormedAutomatically());
    }

    // ================================================================ teams

    public record TeamView(Long id, String name, SportView sport, Ref captain, List<UserSummary> members,
                           int openPlaces, boolean formedAutomatically, boolean sizeValid, int teamSize,
                           List<InvitationView> pendingInvitations) {
    }

    public static TeamView team(Team t) {
        return new TeamView(t.getTeamId(), t.getName(), sport(t.getSport()), ref(t.getCaptain()),
                t.getMembers().stream().map(Views::summary).toList(), t.getOpenPlaces(), t.isFormedAutomatically(),
                t.checkSize(), t.getSport().getTeamSize(),
                t.getInvitations().stream().filter(i -> i.getStatus() == com.stms.model.competition.InvitationStatus.PENDING)
                        .map(Views::invitation).toList());
    }

    public record InvitationView(Long id, Ref team, String sport, Ref invitedUser, Ref captain, String status,
                                 LocalDateTime sentAt) {
    }

    public static InvitationView invitation(TeamInvitation i) {
        return new InvitationView(i.getInvitationId(), ref(i.getTeam()), i.getTeam().getSport().getName(),
                ref(i.getInvitedUser()), ref(i.getTeam().getCaptain()), i.getStatus().name(), i.getSentAt());
    }

    // ================================================================ rounds, matches, standings

    public record ResultView(Long id, int firstTeamScore, int secondTeamScore, Ref winner, Ref submittedBy,
                             LocalDateTime submittedAt) {
    }

    public static ResultView result(Result r) {
        return r == null ? null : new ResultView(r.getResultId(), r.getFirstTeamScore(), r.getSecondTeamScore(),
                ref(r.getWinner()), ref(r.getSubmittedBy()), r.getSubmittedAt());
    }

    public record MatchView(Long id, String label, Long roundId, String roundName, int roundNumber, Ref tournament,
                            String format, String status, LocalDate matchDate, LocalTime startTime, LocalTime endTime,
                            VenueView venue, Ref firstTeam, Ref secondTeam, List<Ref> referees, ResultView result,
                            Long nextMatchId) {
    }

    public static MatchView match(Match m) {
        Round r = m.getRound();
        Tournament t = r.getTournament();
        return new MatchView(m.getMatchId(), m.label(), r.getRoundId(), r.getName(), r.getRoundNumber(),
                new Ref(t.getTournamentId(), t.getName()), format(t), m.getStatus().name(), m.getMatchDate(),
                m.getStartTime(), m.getEndTime(), m.getVenue() == null ? null : venue(m.getVenue()),
                ref(m.getFirstTeam()), ref(m.getSecondTeam()), m.getReferees().stream().map(Views::ref).toList(),
                result(m.getResult()), m.getNextMatch() == null ? null : m.getNextMatch().getMatchId());
    }

    public record RoundView(Long id, int roundNumber, String name, boolean finished, List<MatchView> matches) {
    }

    public static RoundView round(Round r) {
        return new RoundView(r.getRoundId(), r.getRoundNumber(), r.getName(), r.isFinished(),
                r.getMatches().stream().map(Views::match).toList());
    }

    public record StandingView(int rank, Ref team, int played, int wins, int draws, int losses, int points) {
    }

    public static StandingView standing(Standing s) {
        return new StandingView(s.getRank(), ref(s.getTeam()), s.getPlayed(), s.getWins(), s.getDraws(), s.getLosses(),
                s.getPoints());
    }

    // ================================================================ reports

    public record ReportView(Long id, String title, LocalDateTime generatedAt, Ref generatedBy, List<Ref> tournaments,
                             String content) {
    }

    public static ReportView report(Report r) {
        return new ReportView(r.getReportId(), r.getTitle(), r.getGeneratedAt(), ref(r.getGeneratedBy()),
                r.getTournaments().stream().map(t -> new Ref(t.getTournamentId(), t.getName())).toList(), r.getContent());
    }

    public static boolean same(Object a, Object b) {
        return Objects.equals(a, b);
    }
}
