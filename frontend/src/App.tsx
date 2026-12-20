import { Link, Route, Routes } from 'react-router-dom';
import { Compass } from 'lucide-react';
import { Layout, RequireAuth } from './components/Layout';
import { Empty } from './components/ui';
import { HomePage } from './pages/HomePage';
import { TournamentsPage } from './pages/TournamentsPage';
import { TournamentPage } from './pages/TournamentPage';
import { LoginPage, RegisterPage } from './pages/AuthPages';
import { MatchPage } from './pages/MatchPage';
import { DashboardPage, MyMatchesPage, NotificationsPage, ProfilePage, RegistrationsPage } from './pages/ParticipantPages';
import { TeamPage, TeamsPage } from './pages/TeamPages';
import { ManageTournamentPage, ManageTournamentsPage, OfficiatePage, TournamentFormPage, VenuesPage } from './pages/OrganizerPages';
import { AdminOverviewPage, ReportsPage, RolesPage, SportsPage, UniversitiesPage, UniversityPage, UsersPage } from './pages/AdminPages';

const ORGANIZE = ['MANAGE_TOURNAMENTS', 'MANAGE_ALL_TOURNAMENTS'];

/**
 * Routes, grouped by the presentation components of the component diagram:
 * ParticipantInterface, OrganizerInterface, RefereeInterface and AdministratorInterface.
 */
export function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />
      <Route element={<Layout />}>
        {/* ParticipantInterface – guests, players and captains */}
        <Route index element={<HomePage />} />
        <Route path="tournaments" element={<TournamentsPage />} />
        <Route path="tournaments/:id" element={<TournamentPage />} />
        <Route path="matches/:id" element={<MatchPage />} />
        <Route path="dashboard" element={<RequireAuth><DashboardPage /></RequireAuth>} />
        <Route path="matches" element={<RequireAuth><MyMatchesPage /></RequireAuth>} />
        <Route path="teams" element={<RequireAuth permission="MANAGE_TEAMS"><TeamsPage /></RequireAuth>} />
        <Route path="teams/:id" element={<RequireAuth><TeamPage /></RequireAuth>} />
        <Route path="registrations" element={<RequireAuth permission="REGISTER_FOR_TOURNAMENT"><RegistrationsPage /></RequireAuth>} />
        <Route path="notifications" element={<RequireAuth><NotificationsPage /></RequireAuth>} />
        <Route path="profile" element={<RequireAuth><ProfilePage /></RequireAuth>} />

        {/* OrganizerInterface */}
        <Route path="organize" element={<RequireAuth permission={ORGANIZE}><ManageTournamentsPage /></RequireAuth>} />
        <Route path="organize/new" element={<RequireAuth permission="CREATE_TOURNAMENT"><TournamentFormPage /></RequireAuth>} />
        <Route path="organize/:id" element={<RequireAuth permission={ORGANIZE}><ManageTournamentPage /></RequireAuth>} />
        <Route path="organize/:id/edit" element={<RequireAuth permission={ORGANIZE}><TournamentFormPage /></RequireAuth>} />
        <Route path="venues" element={<RequireAuth permission="MANAGE_VENUES"><VenuesPage /></RequireAuth>} />

        {/* RefereeInterface */}
        <Route path="officiate" element={<RequireAuth permission={['SUBMIT_RESULTS', 'UPDATE_MATCH_STATUS']}><OfficiatePage /></RequireAuth>} />

        {/* AdministratorInterface */}
        <Route path="admin" element={<RequireAuth permission="VIEW_STATISTICS"><AdminOverviewPage /></RequireAuth>} />
        <Route path="admin/users" element={<RequireAuth permission="MANAGE_USERS"><UsersPage /></RequireAuth>} />
        <Route path="admin/roles" element={<RequireAuth permission="MANAGE_ROLES"><RolesPage /></RequireAuth>} />
        <Route path="admin/universities" element={<RequireAuth permission="MANAGE_UNIVERSITIES"><UniversitiesPage /></RequireAuth>} />
        <Route path="universities/:id" element={<RequireAuth permission={['MANAGE_UNIVERSITIES', 'MANAGE_UNIVERSITY']}><UniversityPage /></RequireAuth>} />
        <Route path="admin/sports" element={<RequireAuth permission="MANAGE_SPORTS"><SportsPage /></RequireAuth>} />
        <Route path="admin/reports" element={<RequireAuth permission="GENERATE_REPORTS"><ReportsPage /></RequireAuth>} />

        <Route path="*" element={
          <Empty icon={<Compass />} title="This page doesn't exist" action={<Link className="btn btn-primary" to="/">Go to home</Link>}>
            Check the address, or use the navigation to find what you need.
          </Empty>} />
      </Route>
    </Routes>
  );
}
