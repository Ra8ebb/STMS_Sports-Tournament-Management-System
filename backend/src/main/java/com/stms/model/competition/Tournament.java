package com.stms.model.competition;

import com.stms.model.DomainException;
import com.stms.model.organization.Faculty;
import com.stms.model.organization.Sport;
import com.stms.model.organization.University;
import com.stms.model.organization.Venue;
import com.stms.model.user.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * Tournament {abstract} – owns its configuration, registrations and rounds; checks registration
 * conditions and coordinates fixtures, scheduling, announcements and statistics
 * (CRC card "Tournament", 12 responsibilities). Fixture generation and result processing are
 * abstract and implemented by {@link KnockoutTournament} and {@link LeagueTournament}.
 * <p>
 * Both formats are stored in one table (single-table inheritance, discriminator {@code format}).
 */
@Entity
@Table(name = "tournaments")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "format", length = 20)
public abstract class Tournament {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "tournament_id")
    private Long tournamentId;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 2000)
    private String description;

    @Column(name = "registration_open_date", nullable = false)
    private LocalDate registrationOpenDate;

    @Column(name = "registration_close_date", nullable = false)
    private LocalDate registrationCloseDate;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(nullable = false, length = 4000)
    private String rules;

    @Column(name = "max_participants", nullable = false)
    private Integer maxParticipants;

    @Column(name = "allows_open_places", nullable = false)
    private Boolean allowsOpenPlaces = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TournamentStatus status = TournamentStatus.REGISTRATION_OPEN;

    /** User organizes 0..* Tournament. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organizer_id", nullable = false)
    private User organizer;

    /** Tournament is of 1 Sport. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sport_id", nullable = false)
    private Sport sport;

    /** Tournament hosted by 1 University. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "host_university_id", nullable = false)
    private University hostUniversity;

    /** Tournament limited to 0..1 Faculty. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "limited_to_faculty_id")
    private Faculty limitedToFaculty;

    /** Tournament uses 1..* Venue (required before a schedule can be generated). */
    @ManyToMany
    @JoinTable(name = "tournament_venues",
            joinColumns = @JoinColumn(name = "tournament_id"),
            inverseJoinColumns = @JoinColumn(name = "venue_id"))
    private Set<Venue> venues = new LinkedHashSet<>();

    /** Tournament won by 0..1 Team. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "champion_team_id")
    private Team champion;

    /** Tournament receives 0..* Registration. */
    @OneToMany(mappedBy = "tournament", cascade = CascadeType.ALL)
    @OrderBy("registrationId ASC")
    private List<Registration> registrations = new ArrayList<>();

    /** Tournament consists of 0..* Round (composition). */
    @OneToMany(mappedBy = "tournament", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("roundNumber ASC")
    private List<Round> rounds = new ArrayList<>();

    /** Optimistic lock: concurrent registrations/updates on the same tournament are detected. */
    @Version
    private Long version;

    protected Tournament() {
    }

    protected Tournament(String name, String description, Sport sport, University hostUniversity,
                         Faculty limitedToFaculty, User organizer) {
        this.name = name == null ? null : name.trim();
        this.description = description == null ? "" : description.trim();
        this.sport = sport;
        this.hostUniversity = hostUniversity;
        this.limitedToFaculty = limitedToFaculty;
        this.organizer = organizer;
    }

    // ================================================================ R1 configuration

    /** Sets the calendar of the tournament (validated by {@link #validateDetails()}). */
    public void setDates(LocalDate registrationOpenDate, LocalDate registrationCloseDate,
                         LocalDate startDate, LocalDate endDate) {
        requireEditable();
        this.registrationOpenDate = registrationOpenDate;
        this.registrationCloseDate = registrationCloseDate;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public void updateDetails(String name, String description) {
        requireEditable();
        this.name = name == null ? null : name.trim();
        this.description = description == null ? "" : description.trim();
    }

    /** R1 – validate its details. Returns true or throws a DomainException naming the problem. */
    public boolean validateDetails() {
        if (name == null || name.isBlank() || name.length() > 150) {
            throw DomainException.invalid("Tournament name is required (max 150 characters).");
        }
        if (description.length() > 2000) {
            throw DomainException.invalid("Description is too long (max 2000 characters).");
        }
        if (sport == null || hostUniversity == null || organizer == null) {
            throw DomainException.invalid("Sport, host university and organizer are required.");
        }
        if (limitedToFaculty != null && !limitedToFaculty.getUniversity().equals(hostUniversity)) {
            throw DomainException.invalid("The faculty must belong to the host university.");
        }
        if (registrationOpenDate == null || registrationCloseDate == null || startDate == null || endDate == null) {
            throw DomainException.invalid("Registration dates, start date and end date are required.");
        }
        if (registrationCloseDate.isBefore(registrationOpenDate)) {
            throw DomainException.invalid("Registration must close on or after the day it opens.");
        }
        if (startDate.isBefore(registrationCloseDate)) {
            throw DomainException.invalid("The tournament must start on or after the registration closing date.");
        }
        if (endDate.isBefore(startDate)) {
            throw DomainException.invalid("The end date must be on or after the start date.");
        }
        if (rules == null || rules.isBlank() || rules.length() > 4000) {
            throw DomainException.invalid("Tournament rules are required (max 4000 characters).");
        }
        if (maxParticipants == null || maxParticipants < 2 || maxParticipants > 128) {
            throw DomainException.invalid("Maximum participants must be between 2 and 128.");
        }
        return true;
    }

    /** R1 – update its configuration (rules, capacity, open places). */
    public void updateConfiguration(String rules, Integer maxParticipants, Boolean allowsOpenPlaces) {
        requireEditable();
        if (maxParticipants != null && this.registrationOpenDate != null && maxParticipants < placesUsed()) {
            throw DomainException.conflict("Capacity cannot be lower than the " + placesUsed()
                    + " places already taken.");
        }
        this.rules = rules == null ? null : rules.trim();
        this.maxParticipants = maxParticipants;
        this.allowsOpenPlaces = Boolean.TRUE.equals(allowsOpenPlaces);
    }

    /** R1 – cancel itself; registered teams are informed. */
    public void cancel() {
        if (status == TournamentStatus.COMPLETED || status == TournamentStatus.CANCELLED) {
            throw DomainException.conflict("A " + status.name().toLowerCase(Locale.ROOT).replace('_', ' ')
                    + " tournament cannot be cancelled.");
        }
        status = TournamentStatus.CANCELLED;
        announce("The tournament \"" + name + "\" has been cancelled.");
    }

    private void requireEditable() {
        if (status != TournamentStatus.REGISTRATION_OPEN && status != TournamentStatus.REGISTRATION_CLOSED) {
            throw DomainException.conflict("The tournament can only be edited before it starts.");
        }
        if (hasFixtures()) {
            throw DomainException.conflict("The tournament can no longer be edited: fixtures have been generated.");
        }
    }

    // ================================================================ R2 discovery

    /**
     * R2 – report whether it matches search and filter criteria. Null or blank criteria match
     * everything. {@code location} is matched against the host university and the venues;
     * {@code date} keeps tournaments that have not ended before that day.
     */
    public boolean matchesCriteria(String sport, String location, LocalDate date, String university) {
        if (notBlank(sport) && !this.sport.getName().toLowerCase(Locale.ROOT).contains(sport.toLowerCase(Locale.ROOT))) {
            return false;
        }
        if (notBlank(location)) {
            String needle = location.toLowerCase(Locale.ROOT);
            boolean inUniversity = hostUniversity.getLocation().toLowerCase(Locale.ROOT).contains(needle);
            boolean inVenue = venues.stream().anyMatch(v -> v.getLocation().toLowerCase(Locale.ROOT).contains(needle));
            if (!inUniversity && !inVenue) {
                return false;
            }
        }
        if (date != null && endDate.isBefore(date)) {
            return false;
        }
        return !notBlank(university) || hostUniversity.getName().toLowerCase(Locale.ROOT)
                .contains(university.toLowerCase(Locale.ROOT));
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    // ================================================================ R3 registration window and capacity

    /** R3 – registration is open when the status allows it and today is inside the registration period. */
    public boolean isRegistrationOpen() {
        LocalDate today = LocalDate.now();
        return status == TournamentStatus.REGISTRATION_OPEN && !hasFixtures()
                && !today.isBefore(registrationOpenDate) && !today.isAfter(registrationCloseDate);
    }

    /**
     * Number of participant places in use. A place is one team: every active team registration
     * takes one place, and active individual registrations fill places of {@code teamSize} players.
     */
    public int placesUsed() {
        long teams = activeRegistrations(TeamRegistration.class).size();
        long individuals = individualsWaitingForTeam();
        int teamSize = sport.getTeamSize();
        return (int) (teams + (individuals + teamSize - 1) / teamSize);
    }

    /** Active individual registrants that are not yet members of a team registered here. */
    private long individualsWaitingForTeam() {
        List<TeamRegistration> teamRegs = activeRegistrations(TeamRegistration.class);
        return activeRegistrations(IndividualRegistration.class).stream()
                .filter(r -> teamRegs.stream().noneMatch(t -> t.getTeam().isMember(r.getUser())))
                .count();
    }

    /** R3 – report whether one more participant fits (an individual may still fill a partial place). */
    public boolean hasCapacity() {
        boolean partialPlace = individualsWaitingForTeam() % sport.getTeamSize() != 0;
        return placesUsed() < maxParticipants || partialPlace;
    }

    // ================================================================ R4 eligibility

    /** R4 – a user is eligible when active and affiliated with the host university (and faculty, if limited). */
    public boolean isEligible(User user) {
        if (user == null || !user.isActive()) {
            return false;
        }
        Faculty faculty = user.getAffiliatedFaculty();
        if (faculty == null || !faculty.getUniversity().equals(hostUniversity)) {
            return false;
        }
        return limitedToFaculty == null || limitedToFaculty.equals(faculty);
    }

    /**
     * R4 – a team is eligible when it plays this sport, passes its own size check (asking Team),
     * has no open places unless allowed, and every member is eligible and not yet registered.
     */
    public boolean isTeamEligible(Team team) {
        return teamIneligibilityReason(team) == null;
    }

    /** Explains why a team is not eligible (null when it is). Used for the user-facing message. */
    public String teamIneligibilityReason(Team team) {
        if (!team.getSport().equals(sport)) {
            return "The team plays " + team.getSport().getName() + ", but this tournament is for " + sport.getName() + ".";
        }
        if (!team.checkSize()) {
            return "The team does not meet the team size rule: it has " + team.getMembers().size()
                    + " member(s) and " + team.getOpenPlaces() + " open place(s) for a team size of "
                    + sport.getTeamSize() + ".";
        }
        if (team.getOpenPlaces() > 0 && !Boolean.TRUE.equals(allowsOpenPlaces)) {
            return "This tournament does not allow teams with open places; the team must be complete ("
                    + sport.getTeamSize() + " players).";
        }
        for (User member : team.getMembers()) {
            if (!isEligible(member)) {
                return member.getFullName() + " is not eligible for this tournament.";
            }
            if (isAlreadyRegistered(member)) {
                return member.getFullName() + " is already registered in this tournament.";
            }
        }
        return null;
    }

    // ================================================================ R5 registration

    /** R5 – duplicate check for a user (individually or as a member of a registered team). */
    public boolean isAlreadyRegistered(User user) {
        boolean individually = activeRegistrations(IndividualRegistration.class).stream()
                .anyMatch(r -> r.getUser().equals(user));
        boolean inTeam = activeRegistrations(TeamRegistration.class).stream()
                .anyMatch(r -> r.getTeam().isMember(user));
        return individually || inTeam;
    }

    /** R5 – duplicate check for a team. */
    public boolean isTeamRegistered(Team team) {
        return activeRegistrations(TeamRegistration.class).stream().anyMatch(r -> r.getTeam().equals(team));
    }

    /** R5 – register a user individually after the open / eligibility / capacity / duplicate checks. */
    public IndividualRegistration registerUser(User user) {
        if (!isRegistrationOpen()) {
            throw DomainException.conflict("Registration for \"" + name + "\" is not open.");
        }
        if (!isEligible(user)) {
            throw DomainException.conflict("You are not eligible for this tournament: it is limited to "
                    + (limitedToFaculty != null ? "the " + limitedToFaculty.getName() + " of " : "")
                    + hostUniversity.getName() + " participants with an active account.");
        }
        if (!hasCapacity()) {
            throw DomainException.conflict("The tournament is full (" + maxParticipants + " participants).");
        }
        if (isAlreadyRegistered(user)) {
            throw DomainException.conflict("You are already registered in this tournament.");
        }
        IndividualRegistration registration = new IndividualRegistration(this, user);
        registrations.add(registration);
        registration.sendConfirmation();
        return registration;
    }

    /** R5 – register a team after the open / eligibility / capacity / duplicate checks. */
    public TeamRegistration registerTeam(Team team) {
        if (!isRegistrationOpen()) {
            throw DomainException.conflict("Registration for \"" + name + "\" is not open.");
        }
        if (isTeamRegistered(team)) {
            throw DomainException.conflict("The team \"" + team.getName() + "\" is already registered in this tournament.");
        }
        String reason = teamIneligibilityReason(team);
        if (reason != null) {
            throw DomainException.conflict(reason);
        }
        if (placesUsed() >= maxParticipants) {
            throw DomainException.conflict("The tournament is full (" + maxParticipants + " participants).");
        }
        TeamRegistration registration = new TeamRegistration(this, team);
        registrations.add(registration);
        registration.sendConfirmation();
        return registration;
    }

    // ================================================================ R6 automatic team formation

    /**
     * R6 – form teams RANDOMLY from approved individual registrations whose players are not yet
     * in a formed team of this tournament. Full teams of the sport's team size are created (no
     * captain, {@code formedAutomatically = true}) and a pending TeamRegistration is added for each.
     * Players that do not fill a whole team stay unplaced. No skill matching is applied.
     */
    public List<Team> formTeamsRandomly(Random random) {
        if (isRegistrationOpen()) {
            throw DomainException.conflict("Close the registration period before forming teams.");
        }
        if (hasFixtures() || status == TournamentStatus.CANCELLED || status == TournamentStatus.COMPLETED) {
            throw DomainException.conflict("Teams can only be formed before fixtures are generated.");
        }
        List<User> pool = unplacedIndividualPlayers();
        int teamSize = sport.getTeamSize();
        if (pool.size() < teamSize) {
            throw DomainException.conflict("Not enough approved individual players to form a team ("
                    + pool.size() + " available, " + teamSize + " needed).");
        }
        Collections.shuffle(pool, random);
        int freePlaces = maxParticipants - activeRegistrations(TeamRegistration.class).size();
        int teamCount = Math.min(pool.size() / teamSize, Math.max(freePlaces, 0));
        if (teamCount == 0) {
            throw DomainException.conflict("The tournament has no free places left for formed teams.");
        }
        int existingFormed = (int) activeRegistrations(TeamRegistration.class).stream()
                .filter(r -> r.getTeam().isFormedAutomatically()).count();
        List<Team> formed = new ArrayList<>();
        for (int i = 0; i < teamCount; i++) {
            List<User> players = new ArrayList<>(pool.subList(i * teamSize, (i + 1) * teamSize));
            int number = existingFormed + i;
            String teamName = "Formed Team " + (number < 26 ? String.valueOf((char) ('A' + number)) : String.valueOf(number + 1));
            Team team = Team.formAutomatically(teamName, sport, players);
            formed.add(team);
            registrations.add(new TeamRegistration(this, team));
        }
        return formed;
    }

    public List<Team> formTeamsRandomly() {
        return formTeamsRandomly(new Random());
    }

    /** Approved individual players who are not yet members of a team registered in this tournament. */
    public List<User> unplacedIndividualPlayers() {
        List<User> pool = new ArrayList<>();
        for (IndividualRegistration r : activeRegistrations(IndividualRegistration.class)) {
            if (r.getStatus() != RegistrationStatus.APPROVED) {
                continue;
            }
            boolean placed = activeRegistrations(TeamRegistration.class).stream()
                    .anyMatch(t -> t.getTeam().isMember(r.getUser()));
            if (!placed) {
                pool.add(r.getUser());
            }
        }
        return pool;
    }

    // ================================================================ R7 fixtures

    /** R7 – generate its rounds and fixtures {abstract}. */
    public abstract void generateFixtures();

    /** Common precondition of fixture generation; returns the participating (approved) teams. */
    protected List<Team> prepareFixtureGeneration() {
        if (hasFixtures()) {
            throw DomainException.conflict("Fixtures have already been generated.");
        }
        if (status == TournamentStatus.CANCELLED || status == TournamentStatus.COMPLETED) {
            throw DomainException.conflict("Fixtures cannot be generated for a " + status.name().toLowerCase(Locale.ROOT) + " tournament.");
        }
        if (isRegistrationOpen()) {
            throw DomainException.conflict("Close the registration period before generating fixtures.");
        }
        List<Team> teams = participatingTeams();
        if (teams.size() < 2) {
            throw DomainException.conflict("At least two approved teams are needed to generate fixtures ("
                    + teams.size() + " approved).");
        }
        return teams;
    }

    /** Teams with an approved team registration. */
    public List<Team> participatingTeams() {
        return registrations.stream()
                .filter(r -> r instanceof TeamRegistration && r.getStatus() == RegistrationStatus.APPROVED)
                .map(r -> ((TeamRegistration) r).getTeam())
                .toList();
    }

    protected Round addRound(int roundNumber, String roundName) {
        Round round = new Round(this, roundNumber, roundName);
        rounds.add(round);
        return round;
    }

    public boolean hasFixtures() {
        return !rounds.isEmpty();
    }

    // ================================================================ R8 schedule

    /**
     * R8 – send message to each Round to schedule its unscheduled matches at a Venue, one round
     * per day starting at {@code startDate}. The venue must be one the tournament uses.
     */
    public void generateSchedule(Venue venue, LocalDate startDate) {
        if (!hasFixtures()) {
            throw DomainException.conflict("Generate the fixtures before the schedule.");
        }
        if (status != TournamentStatus.IN_PROGRESS) {
            throw DomainException.conflict("Only a tournament in progress can be scheduled.");
        }
        if (!venues.contains(venue)) {
            throw DomainException.invalid("The venue \"" + venue.getName() + "\" is not assigned to this tournament.");
        }
        if (!venue.isAvailable()) {
            throw DomainException.conflict("The venue \"" + venue.getName() + "\" is currently unavailable.");
        }
        if (startDate == null || startDate.isBefore(LocalDate.now())) {
            throw DomainException.invalid("The schedule must start today or later.");
        }
        boolean anyUnscheduled = rounds.stream().flatMap(r -> r.getMatches().stream())
                .anyMatch(m -> m.getMatchDate() == null && m.getStatus() == MatchStatus.SCHEDULED);
        if (!anyUnscheduled) {
            throw DomainException.conflict("All matches are already scheduled; reschedule single matches instead.");
        }
        LocalDate day = startDate;
        for (Round round : rounds) {
            LocalDate last = round.scheduleMatches(venue, day);
            day = (last != null ? last : day).plusDays(1);
        }
    }

    // ================================================================ R9 results

    /** R9 – process a match result {abstract}. */
    public abstract void processResult(Match match);

    // ================================================================ R10 announcements

    /** R10 – send message to each registered Team (and individual registrant) to announce an update. */
    public void announce(String message) {
        if (message == null || message.isBlank()) {
            throw DomainException.invalid("The announcement message is required.");
        }
        String text = "Announcement · " + name + ": " + message.trim();
        Set<User> receivers = new LinkedHashSet<>();
        for (Registration r : registrations) {
            if (!r.isActive()) continue;
            if (r instanceof TeamRegistration tr) {
                receivers.addAll(tr.getTeam().getMembers());
            } else if (r instanceof IndividualRegistration ir) {
                receivers.add(ir.getUser());
            }
        }
        receivers.forEach(u -> u.receiveNotification(text));
    }

    // ================================================================ R11 status and champion

    /** R11 – change its status (allowed manual transitions are checked). */
    public void setStatus(TournamentStatus newStatus) {
        if (newStatus == null) {
            throw DomainException.invalid("Status is required.");
        }
        boolean allowed = switch (newStatus) {
            case REGISTRATION_CLOSED -> status == TournamentStatus.REGISTRATION_OPEN && !hasFixtures();
            case REGISTRATION_OPEN -> status == TournamentStatus.REGISTRATION_CLOSED && !hasFixtures();
            case IN_PROGRESS -> (status == TournamentStatus.REGISTRATION_OPEN || status == TournamentStatus.REGISTRATION_CLOSED);
            case COMPLETED -> status == TournamentStatus.IN_PROGRESS;
            case CANCELLED -> status != TournamentStatus.COMPLETED && status != TournamentStatus.CANCELLED;
        };
        if (!allowed) {
            throw DomainException.conflict("The tournament cannot change from " + status + " to " + newStatus + ".");
        }
        this.status = newStatus;
    }

    /** R11 – know its champion. */
    public void setChampion(Team team) {
        this.champion = team;
    }

    // ================================================================ R12 statistics

    /** R12 – return its statistics (registrations, teams, matches) to a Report. */
    public String getStatistics() {
        long active = registrations.stream().filter(Registration::isActive).count();
        long approved = registrations.stream().filter(r -> r.getStatus() == RegistrationStatus.APPROVED).count();
        long individual = registrations.stream().filter(r -> r instanceof IndividualRegistration && r.isActive()).count();
        long teamRegs = registrations.stream().filter(r -> r instanceof TeamRegistration && r.isActive()).count();
        long matches = rounds.stream().mapToLong(r -> r.getMatches().size()).sum();
        long finished = rounds.stream().flatMap(r -> r.getMatches().stream())
                .filter(m -> m.getStatus() == MatchStatus.FINISHED).count();
        long players = participatingTeams().stream().mapToLong(t -> t.getMembers().size()).sum();
        return String.join("\n",
                "Tournament: " + name,
                "Format: " + formatName() + " · Sport: " + sport.getName() + " · Host: " + hostUniversity.getName(),
                "Status: " + status,
                "Registrations (active / total): " + active + " / " + registrations.size()
                        + " (individual: " + individual + ", team: " + teamRegs + ", approved: " + approved + ")",
                "Participating teams: " + participatingTeams().size() + " · Players in teams: " + players,
                "Rounds: " + rounds.size() + " · Matches finished: " + finished + " / " + matches,
                "Champion: " + (champion != null ? champion.getName() : "not decided"));
    }

    public abstract String formatName();

    /**
     * True for a knockout tournament. Use this instead of {@code instanceof}: a tournament reached
     * through an association may be a lazy Hibernate proxy, which is never an instance of the
     * subclass, while a public method call is always delegated to the real object.
     */
    public abstract boolean isKnockout();

    // ================================================================ venues (Tournament uses Venue)

    public void addVenue(Venue venue) {
        venues.add(venue);
    }

    public void removeVenue(Venue venue) {
        boolean used = rounds.stream().flatMap(r -> r.getMatches().stream())
                .anyMatch(m -> venue.equals(m.getVenue()));
        if (used) {
            throw DomainException.conflict("The venue is used by scheduled matches of this tournament.");
        }
        venues.remove(venue);
    }

    // ================================================================ helpers & getters

    @SuppressWarnings("unchecked")
    protected <R extends Registration> List<R> activeRegistrations(Class<R> type) {
        return registrations.stream().filter(type::isInstance).filter(Registration::isActive)
                .map(r -> (R) r).toList();
    }

    public Round finalRound() {
        return rounds.isEmpty() ? null : rounds.get(rounds.size() - 1);
    }

    public boolean isOrganizedBy(User user) {
        return organizer.equals(user);
    }

    public Long getTournamentId() { return tournamentId; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public LocalDate getRegistrationOpenDate() { return registrationOpenDate; }
    public LocalDate getRegistrationCloseDate() { return registrationCloseDate; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public String getRules() { return rules; }
    public Integer getMaxParticipants() { return maxParticipants; }
    public boolean isAllowsOpenPlaces() { return Boolean.TRUE.equals(allowsOpenPlaces); }
    public TournamentStatus getStatus() { return status; }
    public User getOrganizer() { return organizer; }
    public Sport getSport() { return sport; }
    public University getHostUniversity() { return hostUniversity; }
    public Faculty getLimitedToFaculty() { return limitedToFaculty; }
    public Set<Venue> getVenues() { return Collections.unmodifiableSet(venues); }
    public Team getChampion() { return champion; }
    public List<Registration> getRegistrations() { return Collections.unmodifiableList(registrations); }
    public List<Round> getRounds() { return Collections.unmodifiableList(rounds); }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Tournament other)) return false;
        return tournamentId != null && tournamentId.equals(other.getTournamentId());
    }

    @Override
    public int hashCode() {
        return Tournament.class.hashCode();
    }
}
