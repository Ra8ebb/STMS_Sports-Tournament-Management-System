# Additional Features

Features added beyond the literal requirements. Each one supports an existing use case, adds no
new actor, format or out-of-scope capability, and does not change the conceptual model.

| Feature | Why it helps | Where | Relation to the design |
|---|---|---|---|
| **Approve all pending registrations** | Step 16 approves many registrations at once | Organizer → Registrations | Calls `Registration.approve()` for each pending registration |
| **Close / reopen registration early** | Organizer can stop registration before the closing date (e.g. capacity reached) | Organizer header buttons | `Tournament.setStatus(REGISTRATION_CLOSED/OPEN)` (R11) |
| **Byes in knockout brackets** | Knockout works for any number of teams (3, 5, 6, …), not only powers of two | `KnockoutTournament.generateFixtures` | Teams with a bye enter round 2 through `Match.acceptTeam` |
| **Random draw for fixtures** | Fair pairings | Knockout and League fixture generation | Same methods; no skill seeding (consistent with "random only") |
| **Configurable league points** | Organizers can use 3/1/0 or 2/1/0 | Tournament form (League) | Sets the R1 attributes `pointsForWin/Draw/Loss` |
| **Live bracket on the home page** | The most important information is visible immediately | Home | Read-only view of Round/Match |
| **Global tournament search in the top bar** | Faster discovery | Top bar | Uses the discovery endpoint (FR-4) |
| **Unread badge and dashboard** | Players see upcoming matches, invitations and registrations in one place | Dashboard, bell icon | Reads existing data |
| **Team pages with open-places control** | Captains manage partial teams visibly | Team page | `Team.setOpenPlaces` (R4) |
| **Rename faculty, remove affiliation, remove administrator** | Complete CRUD for university data | University page | University R2–R4 |
| **Role–permission matrix editor** | Permissions of roles can be adjusted without code | Roles & permissions | Role R2 `grantPermission/revokePermission` |
| **Report preview before download** | Check content before exporting | Reports | `Report.collectStatistics()` text, then `exportToPdf()` |
| **Demo data that replays the scenario** | Ready-made demonstration for the presentation and testing | `STMS_DEMO_DATA=true` | Uses only domain methods |
| **Backup / restore scripts** | Data safety | `database/` | Operational, outside the model |
| **Health endpoint, Docker Compose, CI** | Easy operation and verified builds | Deployment | Infrastructure only |

Deliberately **not** added (out of scope): email/SMS, payments, skill-based formation, team availability in scheduling, double elimination, live streaming, external tracking, athlete analytics, complaints.
