import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { CalendarDays, MapPin, Trophy, Users } from 'lucide-react';
import type { MatchView, RegistrationView, RoundView, StandingView, TournamentStatus, TournamentSummary } from '../api/types';
import { dayParts, fmtDate, fmtDay, fmtTime, formatLabel, matchStatusLabel, registrationStatusLabel, tournamentStatusLabel } from '../lib/format';
import { Badge, type Tone } from './ui';

// ------------------------------------------------------------------ status badges
const tStatusTone: Record<TournamentStatus, Tone> = {
  REGISTRATION_OPEN: 'green', REGISTRATION_CLOSED: 'amber', IN_PROGRESS: 'blue', COMPLETED: 'gold', CANCELLED: 'red',
};
export function TournamentStatusBadge({ t }: { t: Pick<TournamentSummary, 'status' | 'registrationOpen' | 'registrationOpenDate'> }) {
  if (t.status === 'REGISTRATION_OPEN' && !t.registrationOpen) {
    const upcoming = new Date(t.registrationOpenDate) > new Date();
    return <Badge tone={upcoming ? 'grey' : 'amber'}>{upcoming ? `Opens ${fmtDate(t.registrationOpenDate)}` : 'Registration ended'}</Badge>;
  }
  return <Badge tone={tStatusTone[t.status]}>{tournamentStatusLabel[t.status]}</Badge>;
}

export function MatchStatusBadge({ status }: { status: MatchView['status'] }) {
  const tone: Tone = status === 'IN_PROGRESS' ? 'gold' : status === 'FINISHED' ? 'grey' : status === 'CANCELLED' ? 'red' : 'blue';
  return <Badge tone={tone}>{matchStatusLabel[status]}</Badge>;
}

export function RegistrationStatusBadge({ status }: { status: RegistrationView['status'] }) {
  const tone: Tone = status === 'APPROVED' ? 'green' : status === 'PENDING' ? 'amber' : status === 'REJECTED' ? 'red' : 'grey';
  return <Badge tone={tone}>{registrationStatusLabel[status]}</Badge>;
}

export function FormatBadge({ format }: { format: TournamentSummary['format'] }) {
  return <Badge tone="pitch" plain>{formatLabel[format]}</Badge>;
}

// ------------------------------------------------------------------ scoreline
export function Scoreline({ m }: { m: MatchView }) {
  const r = m.result;
  const firstWon = !!r?.winner && r.winner.id === m.firstTeam?.id;
  const secondWon = !!r?.winner && r.winner.id === m.secondTeam?.id;
  return (
    <div className="scoreline">
      <span className={`team home ${m.firstTeam ? '' : 'tbd'} ${firstWon ? 'won' : ''}`}>{m.firstTeam?.name ?? 'To be decided'}</span>
      {r ? (
        <span className="score" aria-label={`Score ${r.firstTeamScore} to ${r.secondTeamScore}`}>
          <span className={firstWon ? 'win' : ''}>{r.firstTeamScore}</span>
          <span className={secondWon ? 'win' : ''}>{r.secondTeamScore}</span>
        </span>
      ) : (
        <span className="score pending" aria-label="No result yet"><span>–</span><span>–</span></span>
      )}
      <span className={`team ${m.secondTeam ? '' : 'tbd'} ${secondWon ? 'won' : ''}`}>{m.secondTeam?.name ?? 'To be decided'}</span>
    </div>
  );
}

export function MatchRow({ m, showTournament, actions, link = true }: { m: MatchView; showTournament?: boolean; actions?: ReactNode; link?: boolean }) {
  return (
    <div className="match">
      <div className="match-when">
        <strong>{m.matchDate ? fmtDay(m.matchDate) : 'Not scheduled'}</strong>
        {m.startTime && `${fmtTime(m.startTime)}–${fmtTime(m.endTime)}`}
        {m.venue && <div className="subtle">{m.venue.name}</div>}
      </div>
      <div style={{ minWidth: 0 }}>
        <div className="match-label">
          {link ? <Link to={`/matches/${m.id}`}>{m.label}</Link> : m.label}
          {showTournament && <> · {m.tournament.name}</>}
        </div>
        <Scoreline m={m} />
      </div>
      <div className="row actions">
        <MatchStatusBadge status={m.status} />
        {actions}
      </div>
    </div>
  );
}

// ------------------------------------------------------------------ bracket (knockout)
export function Bracket({ rounds, champion, compact }: { rounds: RoundView[]; champion: { id: number; name: string } | null; compact?: boolean }) {
  return (
    <div className="bracket-scroll">
      <div className="bracket" role="list" aria-label="Knockout bracket">
        {rounds.map((round) => (
          <div className="b-round" key={round.id} role="listitem">
            <h4><span>{round.name}</span>{round.finished && <span className="subtle">Played</span>}</h4>
            <div className="b-matches">
              {round.matches.map((m) => <BracketMatch key={m.id} m={m} compact={compact} />)}
            </div>
          </div>
        ))}
        <div className="b-round">
          <h4><span>Champion</span></h4>
          <div className="b-matches">
            <div className={`b-champion ${champion ? '' : 'pending'}`}>
              <Trophy aria-hidden />
              <div className="who">{champion ? champion.name : 'To be decided'}</div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

function BracketMatch({ m, compact }: { m: MatchView; compact?: boolean }) {
  const r = m.result;
  const side = (team: MatchView['firstTeam'], score: number | undefined) => {
    const won = !!r?.winner && team?.id === r.winner.id;
    const lost = !!r && !won;
    return (
      <div className={`b-team ${team ? '' : 'tbd'} ${won ? 'won' : ''} ${lost ? 'lost' : ''}`}>
        <span className="name">{team?.name ?? 'Winner of earlier match'}</span>
        <span className="pts">{score ?? ''}</span>
      </div>
    );
  };
  return (
    <Link className="b-match" to={`/matches/${m.id}`} aria-label={`${m.label}: ${m.firstTeam?.name ?? 'TBD'} vs ${m.secondTeam?.name ?? 'TBD'}`}>
      {side(m.firstTeam, r?.firstTeamScore)}
      {side(m.secondTeam, r?.secondTeamScore)}
      {!compact && (
        <div className="b-meta">
          <span>{m.label}</span>
          <span>{m.matchDate ? `${fmtDay(m.matchDate)} ${fmtTime(m.startTime)}` : 'Not scheduled'}</span>
        </div>
      )}
    </Link>
  );
}

// ------------------------------------------------------------------ league standings
export function StandingsTable({ standings, points }: { standings: StandingView[]; points?: { win: number; draw: number; loss: number } | null }) {
  return (
    <div className="table-wrap">
      <table className="table standings">
        <caption className="sr-only">League standings</caption>
        <thead>
          <tr>
            <th scope="col">#</th><th scope="col">Team</th>
            <th scope="col" className="num" title="Played">P</th><th scope="col" className="num" title="Won">W</th>
            <th scope="col" className="num" title="Drawn">D</th><th scope="col" className="num" title="Lost">L</th>
            <th scope="col" className="num" title={points ? `Win ${points.win}, draw ${points.draw}, loss ${points.loss}` : 'Points'}>Pts</th>
          </tr>
        </thead>
        <tbody>
          {standings.map((s) => (
            <tr key={s.team.id} className={s.rank === 1 && s.played > 0 ? 'leader' : ''}>
              <td className="rank">{s.rank}</td>
              <td className="team">{s.team.name}</td>
              <td className="num">{s.played}</td><td className="num">{s.wins}</td><td className="num">{s.draws}</td><td className="num">{s.losses}</td>
              <td className="num pts">{s.points}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

// ------------------------------------------------------------------ tournament list
export function TournamentList({ items, to = (t) => `/tournaments/${t.id}` }: { items: TournamentSummary[]; to?: (t: TournamentSummary) => string }) {
  return (
    <ul className="t-list">
      {items.map((t) => {
        const { d, m } = dayParts(t.startDate);
        const pct = Math.min(100, Math.round((t.placesUsed / t.maxParticipants) * 100));
        return (
          <li key={t.id}>
            <Link className="t-item" to={to(t)}>
              <div className="t-date" aria-label={`Starts ${fmtDate(t.startDate)}`}>
                <div className="d">{d}</div>
                <div className="m">{m}</div>
              </div>
              <div style={{ minWidth: 0 }}>
                <div className="t-title">{t.name}</div>
                <div className="t-meta">
                  <span>{t.sport.name}</span>
                  <span>{formatLabel[t.format]}</span>
                  <span><MapPin aria-hidden />{t.hostUniversity.name}{t.faculty ? `, ${t.faculty.name}` : ''}</span>
                  {t.champion && <span><Trophy aria-hidden />{t.champion.name}</span>}
                </div>
              </div>
              <div className="t-side">
                <TournamentStatusBadge t={t} />
                <span className="subtle"><Users size={13} style={{ display: 'inline', verticalAlign: '-2px' }} aria-hidden /> {t.placesUsed} of {t.maxParticipants} places</span>
                <span className="capacity" aria-hidden><span style={{ width: `${pct}%` }} /></span>
              </div>
            </Link>
          </li>
        );
      })}
    </ul>
  );
}

export function DateRange({ from, to }: { from: string; to: string }) {
  return <span className="row" style={{ gap: 6 }}><CalendarDays size={15} aria-hidden />{fmtDate(from)} – {fmtDate(to)}</span>;
}
