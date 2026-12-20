# Requirements Traceability Matrix

Requirement IDs follow the 15 functional groups of the project overview (FR-1 … FR-15).
Scenario references: **N#** = normal scenario step, **E#** = exception scenario step (STMS_Use_Case_Scenarios.pdf).
CRC references are to the second-iteration cards (e.g. *Tournament R5*).
Component = control component of the component diagram. Paths are relative to `backend/src/main/java/com/stms` (BE) and `frontend/src` (FE).
Tests: **D** = domain unit test class, **A** = API integration test, **E2E** = Playwright spec, **U** = frontend unit test.
All requirements below are **Implemented** and covered by at least one passing test.

## FR-1 User Management

| ID | Requirement | Scenario | CRC / class | Component | Backend | Frontend | Tables | Tests |
|---|---|---|---|---|---|---|---|---|
| FR-1.1 | Guest creates an account (becomes Player) | N8 | User R1–R2, «create» User | AccountControl | `control/account/AccountController.register` | `pages/AuthPages.tsx` RegisterPage | users, user_roles | A `SecurityAndAdministrationApiTest.accounts`; U `AuthPages.test`; E2E "new player signs up" |
| FR-1.2 | Log in with credentials; suspended accounts rejected | N8, E12 | User R2 `logIn()` | AccountControl | `AccountController.login`, `config/TokenIssuer` | LoginPage | users | D `UserTest.suspended`; A `suspension`; E2E "wrong password and suspended" |
| FR-1.3 | Manage profile and password | — | User R2 `updateProfile`, `changePassword` | AccountControl | `AccountController.updateProfile/changePassword` | ProfilePage | users | D `UserTest.passwordHashing`; A `profile` |
| FR-1.4 | Roles and permissions; assign/remove roles | N2 | User R3, Role R2–R3, Permission R1 | AccountControl | `AccountController.assignRole/removeRole/grant/revoke` | UsersPage, RolesPage | roles, permissions, role_permissions, user_roles | D `UserTest.permissions`; A `rolesAndPermissions` |
| FR-1.5 | Suspend / re-activate accounts | E12 | User R2 `setAccountStatus` | AccountControl | `AccountController.setStatus` | UsersPage | users | A `suspension`; E2E |

## FR-2 University and Faculty Management

| ID | Requirement | Scenario | CRC / class | Component | Backend | Frontend | Tables | Tests |
|---|---|---|---|---|---|---|---|---|
| FR-2.1 | Register / update / remove universities | N3 | University R1 `validateDetails` | AdministrationControl | `control/administration/UniversityController.create/update/delete` | UniversitiesPage, UniversityPage | universities | A `universityAdministration` |
| FR-2.2 | Manage faculties | N3 | University R2 `addFaculty/updateFaculty/removeFaculty` | AdministrationControl | `UniversityController.addFaculty/...` | UniversityPage | faculties | D `UserTest.universityAndFaculties`; A |
| FR-2.3 | Manage affiliated participants | N3, N8 | University R3, Faculty R2 | AdministrationControl | `UniversityController.affiliate/removeAffiliation/members` | UniversityPage | users.affiliated_faculty_id | A; E2E "affiliated" |
| FR-2.4 | Manage university administrators | — | University R4 | AdministrationControl | `UniversityController.addAdministrator/removeAdministrator` | UniversityPage | users.administered_university_id | A `universityAdministration` |

## FR-3 Sports Management

| ID | Requirement | Scenario | CRC / class | Component | Backend | Frontend | Tables | Tests |
|---|---|---|---|---|---|---|---|---|
| FR-3.1 | Supported sports with team size and rules (Football 11/5, Basketball, Volleyball, Tennis S/D, Table Tennis S/D) | N1 | Sport R1–R2 | AdministrationControl | `SportController`, `V2__reference_data.sql` | SportsPage | sports | A `sportsAndVenues`; A `normalScenario` step 1 |
| FR-3.2 | Team size locked once used | — | Sport R2 | AdministrationControl | `SportController.update` | SportsPage | sports | A `sportsAndVenues` |

## FR-4 Tournament Discovery

| ID | Requirement | Scenario | CRC / class | Component | Backend | Frontend | Tables | Tests |
|---|---|---|---|---|---|---|---|---|
| FR-4.1 | Browse tournaments (guest allowed) | N7 | Tournament R2 | TournamentControl | `TournamentController.browse` | TournamentsPage, HomePage | tournaments | A; E2E "guest browses" |
| FR-4.2 | Search and filter by sport, location, date, university/faculty, format, status | N7 | Tournament R2 `matchesCriteria()` | TournamentControl | `TournamentController.browse` | TournamentsPage filters | tournaments, universities, venues | A `normalScenario` step 7; E2E |
| FR-4.3 | View details, rules, venues, participants, results, standings, brackets | N7, N30 | Tournament, Round, Standing | TournamentControl, MatchControl | `TournamentController.details/participants`, `ScheduleController.rounds`, `StandingController` | TournamentPage, Bracket, StandingsTable | tournaments, rounds, matches, results, standings | A; U `sport.test`; E2E |

## FR-5 Team Management

| ID | Requirement | Scenario | CRC / class | Component | Backend | Frontend | Tables | Tests |
|---|---|---|---|---|---|---|---|---|
| FR-5.1 | Create team; creator becomes captain | N9 | Team R1 «create» | TeamControl | `TeamController.create` | TeamsPage CreateTeamDialog | teams, team_members | D `SchedulingAndTeamTest.teamRules`; A; E2E "captain creates a team" |
| FR-5.2 | Invite players; in-app invitation | N10 | Team (issues), TeamInvitation R2 | TeamControl | `TeamController.invite` | TeamPage | team_invitations, user_notifications | D `invitations`; A `teams`; E2E |
| FR-5.3 | Accept / decline invitations | N11, E6 | TeamInvitation R3 | TeamControl | `TeamController.accept/decline` | TeamsPage (Invitations tab) | team_invitations, team_members | D; A; E2E |
| FR-5.4 | Join an existing team through an open place | N13 | Team R4 `addMember` | TeamControl | `TeamController.join`, `openTeams` | TeamsPage (open tab) | teams, team_members | A `normalScenario` step 13 |
| FR-5.5 | Set open places, remove members, leave, disband | N11 | Team R4 | TeamControl | `TeamController.setOpenPlaces/removeMember/disband` | TeamPage | teams, team_members | D; A `teams` |

## FR-6 Tournament Registration

| ID | Requirement | Scenario | CRC / class | Component | Backend | Frontend | Tables | Tests |
|---|---|---|---|---|---|---|---|---|
| FR-6.1 | Individual registration with open/eligible/capacity/duplicate checks | N15, E1–E4 | Tournament R3–R5 `registerUser()` | TournamentControl | `RegistrationController.registerIndividually` | TournamentPage | registrations | D `RegistrationRulesTest`; A; E2E |
| FR-6.2 | Team registration by captain; partial teams where allowed | N12, N14, E5 | Tournament R4–R5 `registerTeam()`, Team R3 `checkSize()` | TournamentControl | `RegistrationController.registerTeam` | RegisterTeamDialog | registrations | D `teamSizeRule`, `wrongSport`; A |
| FR-6.3 | Registration confirmation notification | N12, N15 | IndividualRegistration R2, TeamRegistration R2 | TournamentControl | `Registration.sendConfirmation()` | NotificationsPage | user_notifications | D `individualRegistration`; E2E |
| FR-6.4 | Withdraw while registration is open | E13 | Registration R2 `withdraw()` | TournamentControl | `RegistrationController.withdraw` | RegistrationsPage | registrations | D `withdraw`; A `registrationExceptions`; E2E |

## FR-7 Automatic Team Formation (random only)

| ID | Requirement | Scenario | CRC / class | Component | Backend | Frontend | Tables | Tests |
|---|---|---|---|---|---|---|---|---|
| FR-7.1 | Form teams randomly from approved individuals by team size; report unplaced players | N17, E7 | Tournament R6 `formTeamsRandomly()` | TournamentControl | `TeamFormationController.form/pool` | ManageTournamentPage → Team formation | teams, team_members, registrations | D `randomTeamFormation`; A normal + league |
| FR-7.2 | Organizer confirms formed teams → members notified | N18 | Registration R2–R3 | TournamentControl | `RegistrationController.approve/approveAll` | Registrations tab | registrations, user_notifications | A |

## FR-8 Tournament Management

| ID | Requirement | Scenario | CRC / class | Component | Backend | Frontend | Tables | Tests |
|---|---|---|---|---|---|---|---|---|
| FR-8.1 | Create and configure tournaments (validated) | N4–N5 | Tournament R1 `validateDetails/updateConfiguration` | TournamentControl | `TournamentController.create/update` | TournamentFormPage | tournaments | D `validateDetails`; A; E2E "organizer … creates a league" |
| FR-8.2 | Review registrations: approve / reject | N16 | Registration R2 | TournamentControl | `RegistrationController.list/approve/reject` | Registrations tab | registrations | A |
| FR-8.3 | Close / reopen registration, cancel tournament | N16, E11 | Tournament R1 `cancel`, R11 `setStatus` | TournamentControl | `TournamentController.closeRegistration/reopen/cancel` | ManageTournamentPage | tournaments | D `cancel`; A `registrationExceptions` |
| FR-8.4 | Announcements to registered teams | N28 | Tournament R10 `announce()` | TournamentControl | `TournamentController.announce` | Settings tab | user_notifications | A (champion announcement) |

## FR-9 Venue Management

| ID | Requirement | Scenario | CRC / class | Component | Backend | Frontend | Tables | Tests |
|---|---|---|---|---|---|---|---|---|
| FR-9.1 | Add / update venues and availability | N6 | Venue R1–R2 | SchedulingControl | `VenueController` | VenuesPage | venues | A `sportsAndVenues` |
| FR-9.2 | Assign venues to tournaments | N6 | Tournament uses Venue | TournamentControl | `TournamentController.addVenue/removeVenue` | Venues tab | tournament_venues | A; E2E |
| FR-9.3 | Prevent overlapping matches at a venue | N20, E8 | Venue R4 `isSlotFree`, Match R4 `overlaps` | SchedulingControl | `Match.scheduleAt`, `MatchController.schedule` | MatchPage SchedulePanel | matches | D `venueConflict`, `generatedSchedule`; A conflict 409 |

## FR-10 Tournament Scheduling

| ID | Requirement | Scenario | CRC / class | Component | Backend | Frontend | Tables | Tests |
|---|---|---|---|---|---|---|---|---|
| FR-10.1 | Knockout fixtures (rounds, pairings, winner links, byes) | N19 | KnockoutTournament R1 | SchedulingControl | `ScheduleController.generateFixtures` | Fixtures tab | rounds, matches | D `fourTeamBracket`, `anyTeamCount` (8 sizes) |
| FR-10.2 | League round-robin fixtures (matchdays) | N29 | LeagueTournament R2 | SchedulingControl | same | Fixtures tab | rounds, matches, standings | D `roundRobin` (6 sizes) |
| FR-10.3 | Generate match schedule (date, time, venue) without venue conflicts; team availability **not** considered | N20 | Tournament R8, Round R2, Match R2 | SchedulingControl | `ScheduleController.generateSchedule` | Fixtures tab | matches | D `generatedSchedule`; A |
| FR-10.4 | Reschedule a match; teams notified | N27 | Match R2 `reschedule` | MatchControl | `MatchController.schedule` | MatchPage | matches | D `reschedule`; A step 27 |

## FR-11 Match Management

| ID | Requirement | Scenario | CRC / class | Component | Backend | Frontend | Tables | Tests |
|---|---|---|---|---|---|---|---|---|
| FR-11.1 | Assign / remove referees (users with Referee role) | N21 | Match R3 `addReferee` | MatchControl | `MatchController.addReferee/removeReferee` | MatchPage RefereePanel | match_referees | A |
| FR-11.2 | Referee views assigned matches and details | N22 | User R6 | MatchControl | `MatchController.assigned/get` | OfficiatePage, MatchPage | matches | A; E2E "referee plays the final" |
| FR-11.3 | Match status: scheduled → in progress → finished (league cancel) | N23 | Match R3 `setStatus` | MatchControl | `MatchController.status` | StatusPanel | matches | D `resultPreconditions`, `cancelledMatch`; A; E2E |

## FR-12 Results Management

| ID | Requirement | Scenario | CRC / class | Component | Backend | Frontend | Tables | Tests |
|---|---|---|---|---|---|---|---|---|
| FR-12.1 | Submit result (finished match, assigned referee), validated, winner determined, teams notified | N24 | Match R5, Result R2–R3, Match R8 | MatchControl | `ResultController.submit` | ResultPanel | results | D `invalidScores`; A; E2E |
| FR-12.2 | Reject invalid results (negative, knockout draw) | E9 | Result R2 | MatchControl | `Result.validateScores` | ResultPanel (client hint) | results | D; A (422); E2E |
| FR-12.3 | Authorized correction → re-processing and notification | E10 | Result R4, Match R6 | MatchControl | `ResultController.correct` | ResultPanel (correct) | results, matches, standings | D `correctionUpdatesBracket`, `pointsRankingAndCorrection`; A |

## FR-13 Standings and Rankings

| ID | Requirement | Scenario | CRC / class | Component | Backend | Frontend | Tables | Tests |
|---|---|---|---|---|---|---|---|---|
| FR-13.1 | League: points (configurable), standings, ranking | N29 | LeagueTournament R1, R3–R4; Standing R2–R3 | MatchControl | `LeagueTournament.processResult/rerankStandings`, `StandingController` | StandingsTable | standings | D `drawGivesOnePoint`, `leagueChampion`; A `leagueScenario` |
| FR-13.2 | Knockout: winner advances, bracket updated | N25 | KnockoutTournament R2, Round R5, Match R7 | MatchControl | `KnockoutTournament.processResult` | Bracket | matches | D `championIsDetermined`; A |
| FR-13.3 | Champion determined; tournament completed; announcement | N28 | KnockoutTournament R3, Tournament R11 | MatchControl | `checkFinalAndSetChampion` | TournamentPage champion card | tournaments.champion_team_id | D; A; E2E |

## FR-14 Notifications (in-app only)

| ID | Requirement | Scenario | CRC / class | Component | Backend | Frontend | Tables | Tests |
|---|---|---|---|---|---|---|---|---|
| FR-14.1 | Receive and keep notifications (invitation, registration, formed teams, schedule, change, result, correction, champion, announcements) | N10–N28, §6 | User R7; senders Team R5, TeamInvitation R2, Registration R3, Match R8, Tournament R10 | AccountControl | `NotificationController.inbox` | NotificationsPage, bell badge | user_notifications, users.unread_notifications | D `UserTest.notifications`; A step 30; E2E |
| FR-14.2 | Mark notifications as read | N30 | User R7 `markNotificationsRead` | AccountControl | `NotificationController.markRead` | NotificationsPage | users | A |

## FR-15 Administration and Reports

| ID | Requirement | Scenario | CRC / class | Component | Backend | Frontend | Tables | Tests |
|---|---|---|---|---|---|---|---|---|
| FR-15.1 | Platform statistics | N31 | Tournament R12 | AdministrationControl | `ReportController.statistics` | AdminOverviewPage | all | A |
| FR-15.2 | Generate report covering 1..* tournaments | N31 | Report R1–R2 `collectStatistics()` | AdministrationControl | `ReportController.generate` | ReportsPage | reports, report_tournaments | A; E2E |
| FR-15.3 | Export report as PDF (only format) | N31 | Report R3 `exportToPdf()` | AdministrationControl | `ReportController.pdf` | ReportsPage download | reports | A (`%PDF` signature); E2E (download) |

## Non-functional requirements

| ID | Requirement | Implementation | Verification |
|---|---|---|---|
| NFR-1 | Only Knockout and League formats; no out-of-scope features | Two concrete Tournament subclasses; no email/SMS/payment code | Code review; UML mapping |
| NFR-2 | Security: hashed passwords, authorization per permission, no secrets in repo | BCrypt, JWT, `User.hasPermission`, env-based admin bootstrap, `.env.example` | A 401/403 tests; `.gitignore` |
| NFR-3 | Data integrity and concurrency | FKs, CHECK/UNIQUE constraints, pessimistic and optimistic locks | Schema; A tests on both H2 and PostgreSQL |
| NFR-4 | Usability, responsiveness, accessibility | Design system, labelled controls, focus ring, reduced motion, container queries | Screenshots at 3 viewports; E2E mobile overflow tests |
| NFR-5 | Maintainability | Layered by component diagram, typed API, 85 automated tests, CI | CI workflow |
