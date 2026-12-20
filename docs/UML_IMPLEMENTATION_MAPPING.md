# UML ↔ Implementation Mapping

The implementation follows the **final (second-iteration)** CRC cards and class diagram, the
component diagram and the client-object relation diagram in [original-materials](original-materials).
The original diagrams were **not modified**; implementation-level additions are listed in §5.

A script check (run during delivery) confirmed that **all 92 methods** of the final class diagram
exist in the code under the same names, on the same classes.

## 1. Entity classes (20) — `backend/src/main/java/com/stms/model`

| UML class | Java class | Model component (package) | Table | Attributes implemented |
|---|---|---|---|---|
| User | `user.User` | UserModel | `users` (+ `user_notifications`, `user_roles`) | userId, fullName, email, password (BCrypt hash), accountStatus, notifications: String[*], unreadNotifications |
| Role | `user.Role` | UserModel | `roles` (+ `role_permissions`) | roleId, name, description |
| Permission | `user.Permission` | UserModel | `permissions` | permissionId, name, description |
| University | `organization.University` | OrganizationModel | `universities` | universityId, name, location |
| Faculty | `organization.Faculty` | OrganizationModel | `faculties` | facultyId, name |
| Sport | `organization.Sport` | OrganizationModel | `sports` | sportId, name, teamSize, rules |
| Venue | `organization.Venue` | OrganizationModel | `venues` | venueId, name, location, venueType, isAvailable |
| Tournament {abstract} | `competition.Tournament` | CompetitionModel | `tournaments` (format discriminator) | tournamentId, name, description, registrationOpenDate, registrationCloseDate, startDate, endDate, rules, maxParticipants, allowsOpenPlaces, status |
| KnockoutTournament | `competition.KnockoutTournament` | CompetitionModel | `tournaments` (format = KNOCKOUT) | — |
| LeagueTournament | `competition.LeagueTournament` | CompetitionModel | `tournaments` (format = LEAGUE) | pointsForWin, pointsForDraw, pointsForLoss |
| Round | `competition.Round` | CompetitionModel | `rounds` | roundId, roundNumber, name |
| Match | `competition.Match` | CompetitionModel | `matches` | matchId, matchDate, startTime, endTime, status |
| Result | `competition.Result` | CompetitionModel | `results` | resultId, firstTeamScore, secondTeamScore, submittedAt |
| Standing | `competition.Standing` | CompetitionModel | `standings` | standingId, wins, draws, losses, /played, /points (derived getters), rank |
| Team | `competition.Team` | CompetitionModel | `teams` (+ `team_members`) | teamId, name, openPlaces, formedAutomatically |
| TeamInvitation | `competition.TeamInvitation` | CompetitionModel | `team_invitations` | invitationId, sentAt, status |
| Registration {abstract} | `competition.Registration` | CompetitionModel | `registrations` (registration_type discriminator) | registrationId, registrationDate, status |
| IndividualRegistration | `competition.IndividualRegistration` | CompetitionModel | `registrations` (INDIVIDUAL) | — |
| TeamRegistration | `competition.TeamRegistration` | CompetitionModel | `registrations` (TEAM) | — |
| Report | `competition.Report` | CompetitionModel | `reports` (+ `report_tournaments`) | reportId, title, generatedAt, content |

Enumerations `AccountStatus`, `TournamentStatus`, `RegistrationStatus`, `InvitationStatus`, `MatchStatus`, `MatchOutcome` are Java enums with exactly the values of Table 2 and are stored as strings with CHECK constraints.

## 2. Methods and CRC responsibilities

| Class | Methods (UML name → behaviour) | CRC |
|---|---|---|
| User | `logIn` (email + BCrypt check, false if suspended) · `updateProfile` · `changePassword` · `setAccountStatus` · `assignRole` · `removeRole` (keeps ≥1 role) · `hasPermission` (asks each Role) · `receiveNotification` · `getNotifications` · `markNotificationsRead` | R1–R7 |
| Role | `grantPermission` · `revokePermission` (keeps ≥1) · `grants` | R1–R3 |
| Permission | `getName` | R1 |
| University | `validateDetails` · `addFaculty` · `updateFaculty` · `removeFaculty` · `affiliateUser` / `removeAffiliation` (send message to Faculty) · `addAdministrator` / `removeAdministrator` | R1–R4 |
| Faculty | `addAffiliatedUser` · `removeAffiliatedUser` | R1–R2 |
| Sport | `getTeamSize` · `updateRules` | R1–R2 |
| Tournament | `validateDetails` · `updateConfiguration` · `cancel` · `matchesCriteria` · `isRegistrationOpen` · `hasCapacity` · `isEligible` · `isTeamEligible` (asks Team.checkSize) · `isAlreadyRegistered` · `isTeamRegistered` · `registerUser` · `registerTeam` · `formTeamsRandomly` · `generateFixtures` {abstract} · `generateSchedule` (asks each Round) · `processResult` {abstract} · `announce` · `setStatus` · `setChampion` · `getStatistics` | R1–R12 |
| KnockoutTournament | `generateFixtures` (bracket with winner links, random draw, byes) · `processResult` (Round.advanceWinner) · `checkFinalAndSetChampion` | R1–R3 |
| LeagueTournament | `generateFixtures` (circle-method round robin, matchdays) · `processResult` (Standing.addOutcome for each result) · `rerankStandings` | R1–R4 |
| Round | `scheduleMatches` · `isFinished` · `reportFinishedMatch` (→ Tournament.processResult) · `advanceWinner` (→ Match.passWinnerToNext) | R1–R5 |
| Match | `scheduleAt` (asks Venue.isSlotFree) · `reschedule` · `setStatus` · `addReferee` · `hasReferee` · `overlaps` · `recordResult` (creates Result, reports to Round) · `passWinnerToNext` · `acceptTeam` · `notifyTeams` · `resultCorrected` | R1–R8 |
| Venue | `setAvailability` · `isSlotFree` (asks each Match.overlaps) | R1–R4 |
| Result | `validateScores` · `determineWinner` · `correctScores` (→ Match.resultCorrected) | R1–R4 |
| Standing | `addOutcome` · `setRank` · derived `getPlayed`, `getPoints` | R1–R3 |
| Team | «create» `Team(name, sport, captain)` · `checkSize` (asks Sport) · `addMember` · `removeMember` · `setOpenPlaces` · `disband` · `notifyMembers` | R1–R5 |
| TeamInvitation | `send` (notifies invited User) · `accept` (→ Team.addMember) · `decline` | R1–R3 |
| Registration | `approve` · `reject` · `withdraw` · `sendConfirmation` {abstract} | R1–R3 |
| IndividualRegistration / TeamRegistration | `sendConfirmation` (→ User / → Team.notifyMembers) | R1–R2 |
| Report | `collectStatistics` (asks each Tournament.getStatistics) · `exportToPdf` | R1–R3 |

## 3. Associations and multiplicities → mapping

| Association (class diagram, Table 3) | Mapping | Enforcement of multiplicity |
|---|---|---|
| University has 1..* Faculty (composition) | `faculties.university_id` NOT NULL, ON DELETE CASCADE; `cascade=ALL, orphanRemoval` | `removeFaculty` refuses to remove the last faculty; creation requires a first faculty |
| User 0..* affiliated with 0..1 Faculty | `users.affiliated_faculty_id` nullable FK | `Faculty.addAffiliatedUser` moves the user from any previous faculty |
| User 0..* administers 0..1 University | `users.administered_university_id` | `addAdministrator` refuses a second university |
| User 1 organizes 0..* Tournament | `tournaments.organizer_id` NOT NULL | — |
| Tournament 0..* is of 1 Sport | `tournaments.sport_id` NOT NULL | — |
| Tournament 0..* hosted by 1 University | `tournaments.host_university_id` NOT NULL | — |
| Tournament 0..* limited to 0..1 Faculty | `tournaments.limited_to_faculty_id` nullable | `validateDetails`: faculty must belong to host |
| Tournament 0..* uses 1..* Venue | `tournament_venues` | ≥1 venue required before scheduling (`generateSchedule`) — see §6 |
| Match 0..* played between 0..2 Team | `matches.first_team_id`, `second_team_id` nullable; CHECK teams differ | knockout slots fill as winners advance |
| Match 0..* played at 0..1 Venue | `matches.venue_id` nullable | — |
| User 0..* officiates 0..* Match | `match_referees` | only users with the Referee role (controller) |
| Match 1 has 0..1 Result (composition) | `results.match_id` UNIQUE NOT NULL, ON DELETE CASCADE | `recordResult` refuses a second result |
| User 1 submits 0..* Result | `results.submitted_by_id` NOT NULL | — |
| Result 0..* winner 0..1 Team | `results.winner_team_id` nullable (draw) | — |
| LeagueTournament 1 ranks 0..* Standing (composition) | `standings.league_id`, ON DELETE CASCADE, UNIQUE(league, team) | — |
| Standing 0..* belongs to 1 Team | `standings.team_id` NOT NULL | — |
| Tournament 0..* won by 0..1 Team | `tournaments.champion_team_id` | — |
| Team 0..* plays 1 Sport | `teams.sport_id` NOT NULL | — |
| User 1..* member of 0..* Team | `team_members` | captain is the first member; `removeMember` refuses the captain |
| Team 1 issues 0..* TeamInvitation | `team_invitations.team_id` NOT NULL, cascade | — |
| TeamInvitation 0..* invites 1 User | `team_invitations.invited_user_id` NOT NULL | — |
| Tournament 1 receives 0..* Registration | `registrations.tournament_id` NOT NULL | — |
| IndividualRegistration 0..* made by 1 User | `registrations.user_id` | CHECK constraint `ck_registration_kind` |
| TeamRegistration 0..* registers 1 Team | `registrations.team_id` | CHECK constraint |
| User 1 generates 0..* Report | `reports.generated_by_id` NOT NULL | — |
| Team 0..* captained by 0..1 User | `teams.captain_id` nullable (formed teams have none) | — |
| Report 0..* covers 1..* Tournament | `report_tournaments` | constructor refuses an empty list |
| User 0..* is assigned 1..* Role | `user_roles` | constructor needs a role; `removeRole` keeps ≥1 |
| Role 0..* grants 1..* Permission | `role_permissions` | `revokePermission` keeps ≥1 |
| Tournament 1 consists of 0..* Round (composition) | `rounds.tournament_id`, cascade, UNIQUE(tournament, round_number) | — |
| Round 1 contains 1..* Match (composition) | `matches.round_id`, cascade | every generated round has ≥1 match (byes go to round 2) |
| Match 0..2 feeds winner into 0..1 Match | `matches.next_match_id` self FK | bracket generation links each match to its next |

Generalizations: `Tournament ← KnockoutTournament, LeagueTournament` and `Registration ← IndividualRegistration, TeamRegistration` (Java inheritance + single-table mapping).

## 4. Component diagram → code

| Component | Provided interface | Code |
|---|---|---|
| ParticipantInterface, OrganizerInterface, RefereeInterface, AdministratorInterface | — (used by actors) | React pages grouped in `frontend/src/App.tsx` by these four components |
| AccountControl | AccountManagement | `AccountController`, `NotificationController` |
| AdministrationControl | Administration | `UniversityController`, `SportController`, `ReportController` |
| TournamentControl | TournamentManagement | `TournamentController`, `RegistrationController`, `TeamFormationController` |
| TeamControl | TeamManagement | `TeamController` |
| SchedulingControl | Scheduling | `VenueController`, `ScheduleController` |
| MatchControl | MatchManagement | `MatchController`, `ResultController`, `StandingController` |
| UserModel | UserData | `model.user.UserData` (+ `JpaUserData`) |
| CompetitionModel | CompetitionData | `model.competition.CompetitionData` (+ `JpaCompetitionData`) |
| OrganizationModel | OrganizationData | `model.organization.OrganizationData` (+ `JpaOrganizationData`) |
| STMSDatabase | DataStore | PostgreSQL via JPA/Hibernate (EntityManager) |

The provided interfaces of the control components (AccountManagement, …) are realised by the REST endpoints of their controllers ([API_DOCUMENTATION.md](API_DOCUMENTATION.md) groups them the same way). Each controller depends only on the data interfaces its component requires in Table 5 of the component description.

## 5. Implementation-level additions (not in the conceptual model)

Technical classes (kept out of the domain model, as the instructor requires): the 14 controllers, request records and DTO `Views`, `CurrentUser`, `Permissions` constants, `ApiExceptionHandler`, `NotFoundException`, `ForbiddenException`, `DomainException`, `SecurityConfig`, `TokenIssuer`, `AdminBootstrap`, `DemoDataSeeder`, the three `Jpa*Data` implementations.

Additional members on entity classes, each a helper of a UML responsibility:

| Member | Why |
|---|---|
| `Match.position` attribute | order of matches in a round, for labels like "Semi-final 2" |
| `@Version` fields on User, Venue, Tournament, Match, Team | optimistic locking (concurrent updates) |
| `Tournament.setDates`, `updateDetails`, `addVenue`, `removeVenue` | setters for creation/edit and for the "uses Venue" association |
| `Tournament.placesUsed`, `unplacedIndividualPlayers`, `participatingTeams`, `teamIneligibilityReason`, `finalRound`, `isOrganizedBy`, `hasFixtures`, `formatName`, `isKnockout` | queries used by R3–R7 and for user-facing messages; `isKnockout` replaces `instanceof` (proxy-safe) |
| `formTeamsRandomly(Random)`, `generateFixtures(Random)` overloads | deterministic random draws in tests and demo data |
| `LeagueTournament.setPoints` | configure the R1 attributes |
| `Standing.reset` (package-private) | re-apply all results after a correction so points stay exact |
| `Match.removeReferee`, `replaceTeam`, `label`, `teamsText`, `involves` | referee removal, knockout correction, display |
| `Team.invite`, `rename`, `isMember`, `isCaptain` | "Team issues TeamInvitation" association, checks |
| `User.passwordMatches`, `affiliateWith`, `administer`, `hasRole`, `isActive` | helpers of R2/R4 kept inside the class (information hiding) |
| `University.updateDetails`, `findFaculty`; `Sport.rename`; `Venue.updateDetails`, `attachMatch`, `detachMatch` | edit operations and inverse-side maintenance |

## 6. Justified deviations

| Topic | Diagram | Implementation | Reason |
|---|---|---|---|
| Signature of `validateDetails(): Boolean` | returns Boolean | returns `true` or throws `DomainException` with the reason | the user must be told *which* rule failed |
| `exportToPdf(): String` | String | the String is the PDF document encoded in Base64; the controller streams the bytes | keeps the diagram's type while producing a real PDF file |
| Tournament uses **1..*** Venue | at least one venue | a tournament can be created before its venue (scenario step 4 before step 6); a venue is required before `generateSchedule` | follows the scenario order |
| `Team.checkSize()` | "check its own size" | members ≥ 1, members ≤ team size, members + open places = team size | precise rule needed for partial teams (N12, E5) |
| Notifications | `String[*]` on User | ordered list, newest first, capped at 200, date and category in the text | as described on the CRC card (Table 1) |
| `TournamentStatus` transitions | not specified | OPEN ⇄ CLOSED (before fixtures) → IN_PROGRESS (fixtures) → COMPLETED (champion); CANCELLED from any non-final state | needed to enforce the workflow |

No change was made to the conceptual model: no class, attribute or association was removed, and no controller or service was added to the class diagram.
