// TypeScript mirror of the backend DTOs (com.stms.control.support.Views).

export interface Ref { id: number; name: string }

export interface UserSummary {
  id: number; fullName: string; email: string; accountStatus: 'ACTIVE' | 'SUSPENDED';
  roles: string[]; faculty: Ref | null; university: Ref | null;
}

export interface UserView {
  id: number; fullName: string; email: string; accountStatus: string; roles: string[]; permissions: string[];
  faculty: Ref | null; university: Ref | null; administeredUniversity: Ref | null; unreadNotifications: number;
}

export interface AuthResponse { token: string; expiresIn: number; user: UserView }

export interface PermissionView { id: number; name: string; description: string }
export interface RoleView { id: number; name: string; description: string; permissions: PermissionView[] }

export interface NotificationView { text: string; receivedAt: string; category: string; message: string; unread: boolean }
export interface Inbox { unread: number; notifications: NotificationView[] }

export interface SportView { id: number; name: string; teamSize: number; rules: string }
export interface FacultyView { id: number; name: string; memberCount: number }
export interface UniversityView { id: number; name: string; location: string; faculties: FacultyView[]; administrators: UserSummary[] }
export interface MemberView { userId: number; fullName: string; email: string; facultyId: number; facultyName: string }

export interface VenueView { id: number; name: string; location: string; venueType: string; available: boolean; scheduledMatches: number }

export type TournamentStatus = 'REGISTRATION_OPEN' | 'REGISTRATION_CLOSED' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED';
export type Format = 'KNOCKOUT' | 'LEAGUE';

export interface TournamentSummary {
  id: number; name: string; description: string; format: Format; status: TournamentStatus; sport: SportView;
  hostUniversity: Ref; location: string; faculty: Ref | null; organizer: Ref;
  registrationOpenDate: string; registrationCloseDate: string; startDate: string; endDate: string;
  maxParticipants: number; placesUsed: number; allowsOpenPlaces: boolean; registrationOpen: boolean; champion: Ref | null;
}

export interface TournamentDetail {
  summary: TournamentSummary; rules: string; venues: VenueView[]; points: { win: number; draw: number; loss: number } | null;
  approvedTeams: number; pendingRegistrations: number; individualRegistrations: number; teamRegistrations: number;
  hasFixtures: boolean; roundsCount: number; viewer: { registered: boolean; canManage: boolean };
}

export interface Page<T> { items: T[]; total: number; page: number; size: number }

export interface RegistrationView {
  id: number; type: 'INDIVIDUAL' | 'TEAM'; status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'WITHDRAWN';
  registrationDate: string; tournament: Ref; tournamentStatus: TournamentStatus; user: UserSummary | null; team: Ref | null;
  teamMembers: string[]; formedAutomatically: boolean;
}

export interface InvitationView { id: number; team: Ref; sport: string; invitedUser: Ref; captain: Ref | null; status: string; sentAt: string }

export interface TeamView {
  id: number; name: string; sport: SportView; captain: Ref | null; members: UserSummary[]; openPlaces: number;
  formedAutomatically: boolean; sizeValid: boolean; teamSize: number; pendingInvitations: InvitationView[];
}

export type MatchStatus = 'SCHEDULED' | 'IN_PROGRESS' | 'FINISHED' | 'CANCELLED';

export interface ResultView { id: number; firstTeamScore: number; secondTeamScore: number; winner: Ref | null; submittedBy: Ref; submittedAt: string }

export interface MatchView {
  id: number; label: string; roundId: number; roundName: string; roundNumber: number; tournament: Ref; format: Format;
  status: MatchStatus; matchDate: string | null; startTime: string | null; endTime: string | null; venue: VenueView | null;
  firstTeam: Ref | null; secondTeam: Ref | null; referees: Ref[]; result: ResultView | null; nextMatchId: number | null;
}

export interface RoundView { id: number; roundNumber: number; name: string; finished: boolean; matches: MatchView[] }

export interface StandingView { rank: number; team: Ref; played: number; wins: number; draws: number; losses: number; points: number }

export interface ParticipantView { team: Ref; members: number; formedAutomatically: boolean; captain: Ref | null }

export interface FormationResult { formedTeams: TeamView[]; unplacedPlayers: UserSummary[] }

export interface ReportView { id: number; title: string; generatedAt: string; generatedBy: Ref; tournaments: Ref[]; content: string }

export interface Statistics {
  users: number; universities: number; sports: number; venues: number; teams: number; registrations: number;
  tournamentsByStatus: Record<TournamentStatus, number>; matchesByStatus: Record<MatchStatus, number>; reports: number;
}
