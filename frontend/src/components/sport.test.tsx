import { render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it } from 'vitest';
import type { MatchView, RoundView, StandingView } from '../api/types';
import { Bracket, Scoreline, StandingsTable } from './sport';

const base: MatchView = {
  id: 1, label: 'Semi-final 1', roundId: 1, roundName: 'Semi-final', roundNumber: 1, tournament: { id: 1, name: 'Cup' },
  format: 'KNOCKOUT', status: 'FINISHED', matchDate: '2026-12-17', startTime: '10:00:00', endTime: '11:30:00', venue: null,
  firstTeam: { id: 10, name: 'Engineering Eagles' }, secondTeam: { id: 11, name: 'Commerce Lions' }, referees: [],
  result: { id: 5, firstTeamScore: 3, secondTeamScore: 1, winner: { id: 10, name: 'Engineering Eagles' }, submittedBy: { id: 2, name: 'Ali' }, submittedAt: '2026-12-17T11:40:00' },
  nextMatchId: 3,
};

describe('Scoreline', () => {
  it('shows both scores and marks the winner', () => {
    render(<Scoreline m={base} />);
    expect(screen.getByLabelText('Score 3 to 1')).toBeInTheDocument();
    expect(screen.getByText('Engineering Eagles')).toHaveClass('won');
    expect(screen.getByText('Commerce Lions')).not.toHaveClass('won');
  });

  it('shows placeholders for unknown teams and missing results', () => {
    render(<Scoreline m={{ ...base, firstTeam: null, result: null, status: 'SCHEDULED' }} />);
    expect(screen.getByText('To be decided')).toHaveClass('tbd');
    expect(screen.getByLabelText('No result yet')).toBeInTheDocument();
  });
});

describe('Bracket', () => {
  it('renders every round, links matches and shows the champion', () => {
    const rounds: RoundView[] = [
      { id: 1, roundNumber: 1, name: 'Semi-final', finished: true, matches: [base, { ...base, id: 2, label: 'Semi-final 2' }] },
      { id: 2, roundNumber: 2, name: 'Final', finished: false, matches: [{ ...base, id: 3, label: 'Final', result: null, status: 'SCHEDULED', nextMatchId: null }] },
    ];
    render(<MemoryRouter><Bracket rounds={rounds} champion={{ id: 10, name: 'Engineering Eagles' }} /></MemoryRouter>);
    const bracket = screen.getByRole('list', { name: 'Knockout bracket' });
    expect(within(bracket).getAllByRole('listitem')).toHaveLength(2);
    expect(screen.getByRole('link', { name: /Final: Engineering Eagles vs Commerce Lions/ })).toHaveAttribute('href', '/matches/3');
    expect(screen.getByText('Champion')).toBeInTheDocument();
    expect(document.querySelector('.b-champion .who')?.textContent).toBe('Engineering Eagles');
  });
});

describe('StandingsTable', () => {
  it('lists teams in rank order and highlights the leader once games are played', () => {
    const rows: StandingView[] = [
      { rank: 1, team: { id: 1, name: 'Titans' }, played: 2, wins: 1, draws: 1, losses: 0, points: 4 },
      { rank: 2, team: { id: 2, name: 'Falcons' }, played: 2, wins: 1, draws: 0, losses: 1, points: 3 },
    ];
    render(<StandingsTable standings={rows} points={{ win: 3, draw: 1, loss: 0 }} />);
    const body = screen.getAllByRole('row').slice(1);
    expect(body[0]).toHaveClass('leader');
    expect(within(body[0]).getByText('Titans')).toBeInTheDocument();
    expect(within(body[1]).getByText('3')).toHaveClass('pts');
  });
});
