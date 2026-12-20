import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { CalendarDays } from 'lucide-react';
import { api } from '../api/client';
import type { Page, RoundView, StandingView, TournamentSummary } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { useApi } from '../hooks/useApi';
import { Bracket, StandingsTable, TournamentList } from '../components/sport';
import { Empty, ErrorState, Panel } from '../components/ui';

/** Landing page: the live bracket of a running cup, tournaments open for registration, the running league. */
export function HomePage() {
  const { user } = useAuth();
  const all = useApi<Page<TournamentSummary>>('/api/tournaments?size=50');
  const [featured, setFeatured] = useState<{ t: TournamentSummary; rounds: RoundView[] } | null>(null);
  const [league, setLeague] = useState<{ t: TournamentSummary; standings: StandingView[] } | null>(null);

  useEffect(() => {
    const items = all.data?.items ?? [];
    const cup = items.find((t) => t.format === 'KNOCKOUT' && t.status === 'IN_PROGRESS')
      ?? items.find((t) => t.format === 'KNOCKOUT' && t.status === 'COMPLETED');
    const lg = items.find((t) => t.format === 'LEAGUE' && (t.status === 'IN_PROGRESS' || t.status === 'COMPLETED'));
    if (cup) api.get<RoundView[]>(`/api/tournaments/${cup.id}/rounds`).then((rounds) => setFeatured({ t: cup, rounds })).catch(() => setFeatured(null));
    if (lg) api.get<StandingView[]>(`/api/tournaments/${lg.id}/standings`).then((standings) => setLeague({ t: lg, standings })).catch(() => setLeague(null));
  }, [all.data]);

  const open = (all.data?.items ?? []).filter((t) => t.registrationOpen).slice(0, 5);
  const running = (all.data?.items ?? []).filter((t) => t.status === 'IN_PROGRESS').length;

  return (
    <div className="stack-lg">
      <section className="hero">
        <div>
          <h1>Every faculty match, from sign‑up to final whistle.</h1>
          <p className="lead">
            Find a tournament at your university, register alone or with your team, and follow fixtures, results and
            standings as they happen{running ? ` — ${running} competition${running > 1 ? 's are' : ' is'} running now` : ''}.
          </p>
          <div className="row">
            <Link className="btn btn-primary" to="/tournaments">Browse tournaments</Link>
            {!user && <Link className="btn btn-secondary" to="/register">Create an account</Link>}
            {user && <Link className="btn btn-secondary" to="/dashboard">Go to my dashboard</Link>}
          </div>
        </div>
        <div className="hero-board" aria-label="Featured knockout bracket">
          {featured ? (
            <>
              <div className="board-head">
                <h2>{featured.t.name}</h2>
                <Link to={`/tournaments/${featured.t.id}`}>Open tournament</Link>
              </div>
              <Bracket rounds={featured.rounds} champion={featured.t.champion} compact />
            </>
          ) : (
            <div className="board-head"><h2>Brackets appear here once a knockout cup starts.</h2></div>
          )}
        </div>
      </section>

      {all.error && <ErrorState error={all.error} onRetry={all.reload} />}

      <div className="grid-2" style={{ alignItems: 'start' }}>
        <Panel title="Open for registration" actions={<Link to="/tournaments?status=OPEN" className="btn btn-ghost btn-sm">See all</Link>} flush>
          {all.loading ? <div className="skeleton" style={{ height: 220, margin: 16 }} /> : open.length ? (
            <TournamentList items={open} />
          ) : (
            <Empty icon={<CalendarDays />} title="No registration is open right now">New tournaments are announced by organizers; check back soon.</Empty>
          )}
        </Panel>
        <Panel
          title={league ? `${league.t.name} table` : 'League table'}
          actions={league && <Link className="btn btn-ghost btn-sm" to={`/tournaments/${league.t.id}`}>Fixtures</Link>}
          flush
        >
          {league ? <StandingsTable standings={league.standings} /> : <Empty title="No league is running">Standings appear when a league starts.</Empty>}
        </Panel>
      </div>
    </div>
  );
}
