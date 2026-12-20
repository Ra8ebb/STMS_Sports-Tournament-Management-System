package com.stms.model.competition;

import com.stms.model.organization.Faculty;
import com.stms.model.organization.Sport;
import com.stms.model.organization.University;
import com.stms.model.organization.Venue;
import com.stms.model.user.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** CompetitionModel's implementation of {@link CompetitionData} (persistence through JPA). */
@Component
class JpaCompetitionData implements CompetitionData {

    @PersistenceContext
    private EntityManager em;

    /** Persists or merges, then flushes so that generated ids are available to the caller. */
    private <T> T save(T entity, Object id) {
        T saved;
        if (em.contains(entity)) {
            saved = entity;          // managed: new children are persisted by cascade on flush
        } else if (id == null) {
            em.persist(entity);
            saved = entity;
        } else {
            saved = em.merge(entity); // detached copy
        }
        em.flush();
        return saved;
    }

    private boolean exists(String jpql, String param, Object value) {
        return !em.createQuery(jpql, Long.class).setParameter(param, value).setMaxResults(1).getResultList().isEmpty();
    }

    // ---------------------------------------------------------------- tournaments

    @Override
    public Tournament saveTournament(Tournament tournament) {
        return save(tournament, tournament.getTournamentId());
    }

    @Override
    public Optional<Tournament> findTournament(Long id) {
        return id == null ? Optional.empty() : Optional.ofNullable(em.find(Tournament.class, id));
    }

    @Override
    public Optional<Tournament> findTournamentForUpdate(Long id) {
        return id == null ? Optional.empty()
                : Optional.ofNullable(em.find(Tournament.class, id, LockModeType.PESSIMISTIC_WRITE));
    }

    @Override
    public List<Tournament> findAllTournaments() {
        return em.createQuery("select t from Tournament t order by t.startDate desc, t.tournamentId desc", Tournament.class)
                .getResultList();
    }

    @Override
    public List<Tournament> findTournamentsOrganizedBy(User organizer) {
        return em.createQuery("select t from Tournament t where t.organizer = :o order by t.startDate desc", Tournament.class)
                .setParameter("o", organizer).getResultList();
    }

    @Override
    public Map<TournamentStatus, Long> countTournamentsByStatus() {
        Map<TournamentStatus, Long> map = new EnumMap<>(TournamentStatus.class);
        for (TournamentStatus s : TournamentStatus.values()) map.put(s, 0L);
        for (Object[] row : em.createQuery("select t.status, count(t) from Tournament t group by t.status", Object[].class).getResultList()) {
            map.put((TournamentStatus) row[0], (Long) row[1]);
        }
        return map;
    }

    @Override
    public boolean sportIsUsed(Sport sport) {
        return exists("select t.tournamentId from Tournament t where t.sport = :s", "s", sport)
                || exists("select t.teamId from Team t where t.sport = :s", "s", sport);
    }

    @Override
    public boolean universityHostsTournaments(University university) {
        return exists("select t.tournamentId from Tournament t where t.hostUniversity = :u", "u", university);
    }

    @Override
    public boolean facultyLimitsTournaments(Faculty faculty) {
        return exists("select t.tournamentId from Tournament t where t.limitedToFaculty = :f", "f", faculty);
    }

    @Override
    public boolean venueIsUsed(Venue venue) {
        return exists("select m.matchId from Match m where m.venue = :v", "v", venue)
                || exists("select t.tournamentId from Tournament t join t.venues v where v = :v", "v", venue);
    }

    // ---------------------------------------------------------------- registrations

    @Override
    public Optional<Registration> findRegistration(Long id) {
        return id == null ? Optional.empty() : Optional.ofNullable(em.find(Registration.class, id));
    }

    @Override
    public List<Registration> findRegistrationsOf(User user) {
        List<Registration> list = new ArrayList<>(em.createQuery(
                        "select r from IndividualRegistration r where r.user = :u", Registration.class)
                .setParameter("u", user).getResultList());
        list.addAll(em.createQuery(
                        "select r from TeamRegistration r join r.team t join t.members m where m = :u", Registration.class)
                .setParameter("u", user).getResultList());
        list.sort((a, b) -> b.getRegistrationId().compareTo(a.getRegistrationId()));
        return list;
    }

    @Override
    public long countRegistrations() {
        return em.createQuery("select count(r) from Registration r", Long.class).getSingleResult();
    }

    // ---------------------------------------------------------------- teams & invitations

    @Override
    public Team saveTeam(Team team) {
        return save(team, team.getTeamId());
    }

    @Override
    public void saveTeams(List<Team> teams) {
        for (Team team : teams) {
            if (team.getTeamId() == null) {
                em.persist(team);
            }
        }
        em.flush();
    }

    @Override
    public Optional<Team> findTeam(Long id) {
        return id == null ? Optional.empty() : Optional.ofNullable(em.find(Team.class, id));
    }

    @Override
    public List<Team> findTeamsOf(User user) {
        return em.createQuery("select distinct t from Team t join t.members m where m = :u order by t.name", Team.class)
                .setParameter("u", user).getResultList();
    }

    @Override
    public List<Team> findTeamsWithOpenPlaces(Long sportId) {
        String jpql = "select t from Team t where t.openPlaces > 0"
                + (sportId != null ? " and t.sport.sportId = :s" : "") + " order by t.name";
        var query = em.createQuery(jpql, Team.class);
        if (sportId != null) query.setParameter("s", sportId);
        return query.getResultList();
    }

    @Override
    public boolean teamHasHistory(Team team) {
        return exists("select r.registrationId from TeamRegistration r where r.team = :t", "t", team)
                || exists("select m.matchId from Match m where m.firstTeam = :t or m.secondTeam = :t", "t", team);
    }

    @Override
    public void deleteTeam(Team team) {
        em.remove(team);
    }

    @Override
    public long countTeams() {
        return em.createQuery("select count(t) from Team t", Long.class).getSingleResult();
    }

    @Override
    public Optional<TeamInvitation> findInvitation(Long id) {
        return id == null ? Optional.empty() : Optional.ofNullable(em.find(TeamInvitation.class, id));
    }

    @Override
    public List<TeamInvitation> findInvitationsFor(User user) {
        return em.createQuery("select i from TeamInvitation i where i.invitedUser = :u order by i.sentAt desc",
                TeamInvitation.class).setParameter("u", user).getResultList();
    }

    // ---------------------------------------------------------------- matches

    @Override
    public Optional<Match> findMatch(Long id) {
        return id == null ? Optional.empty() : Optional.ofNullable(em.find(Match.class, id));
    }

    @Override
    public List<Match> findMatchesOfficiatedBy(User referee) {
        return em.createQuery("select m from Match m join m.referees r where r = :u "
                        + "order by m.matchDate nulls last, m.startTime", Match.class)
                .setParameter("u", referee).getResultList();
    }

    @Override
    public List<Match> findMatchesOfTeams(List<Team> teams) {
        if (teams.isEmpty()) return List.of();
        List<Match> list = em.createQuery("select m from Match m where m.firstTeam in :t or m.secondTeam in :t "
                        + "order by m.matchDate nulls last, m.startTime", Match.class)
                .setParameter("t", teams).getResultList();
        return new ArrayList<>(new LinkedHashSet<>(list));
    }

    @Override
    public Map<MatchStatus, Long> countMatchesByStatus() {
        Map<MatchStatus, Long> map = new EnumMap<>(MatchStatus.class);
        for (MatchStatus s : MatchStatus.values()) map.put(s, 0L);
        for (Object[] row : em.createQuery("select m.status, count(m) from Match m group by m.status", Object[].class).getResultList()) {
            map.put((MatchStatus) row[0], (Long) row[1]);
        }
        return map;
    }

    // ---------------------------------------------------------------- reports

    @Override
    public Report saveReport(Report report) {
        return save(report, report.getReportId());
    }

    @Override
    public Optional<Report> findReport(Long id) {
        return id == null ? Optional.empty() : Optional.ofNullable(em.find(Report.class, id));
    }

    @Override
    public List<Report> findAllReports() {
        return em.createQuery("select r from Report r order by r.generatedAt desc", Report.class).getResultList();
    }
}
