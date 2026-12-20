# Design System

## Concept

**"Chalk lines on a pitch, with a referee's card."** The product is about faculty matches, so the
identity borrows from the field itself: a deep pitch green for structure and actions, chalk-white
surfaces, and the referee's yellow card used sparingly for the moments that matter — champions,
winners, the active navigation item, focus. The one bold element is the **live bracket and
scoreboard scoreline**, rendered from real data on the home page and tournament pages; everything
around it stays quiet.

## Colour tokens (`frontend/src/styles/tokens.css`)

| Token | Hex | Use |
|---|---|---|
| `--pitch-900` | `#0A3F35` | Sidebar, hero board, hover of primary |
| `--pitch-700` (primary) | `#0F5C4D` | Primary buttons, links, active tab, avatars |
| `--pitch-600` | `#157263` | Progress bars, unread dots |
| `--pitch-100` / `--pitch-50` | `#DCEBE5` / `#EEF6F2` | Input focus halo, row hover, winner row |
| `--card-yellow` (accent) | `#F2C230` | Champion card, active nav marker, notification count, focus ring |
| `--chalk` (background) | `#F5F8F6` | App background (cool, deliberately not cream) |
| `--surface` | `#FFFFFF` | Panels, tables, dialogs |
| `--ink` / `--ink-2` / `--ink-3` | `#14211D` / `#44554F` / `#5B6C66` | Text on white: primary 16.6:1, secondary 7.9:1, tertiary 5.6:1 (all ≥ 5.2:1 on the chalk background, WCAG AA). White on pitch green 7.9:1; ink on card yellow 9.9:1 |
| `--line` / `--line-strong` | `#D3DDD8` / `#B5C4BD` | Dividers, borders, input borders |
| Success / warning / danger / info | `#1F7A4D` / `#8A5A00` / `#C23A3A` / `#275F9E` (+ light backgrounds) | Status badges, notices, toasts |

## Typography

| Role | Face | Notes |
|---|---|---|
| Display, headings, scores, numbers | **Barlow Condensed** 600/700 | Scoreboard/jersey voice; tabular numerals for scores and tables |
| Body, labels, controls | **Barlow** 400/500/600 | Same family, normal width — one family, two widths |

Fonts are bundled with `@fontsource` (no external requests). Scale: 0.78 / 0.875 / 1 / 1.15 / 1.5 / 2 / 2.75 rem; hero `clamp(2.6rem, 5vw, 4.1rem)`. Sentence case everywhere; no all-caps labels.

## Spacing, radius, elevation

* Spacing: 4 px base (`--s-1` … `--s-12`).
* Radius: 4 px (scores), 6 px (controls), 10 px (panels), pill (badges). Controls are tighter than containers.
* Elevation: panels are flat with a hairline border; only overlays (dialogs, toasts, mobile drawer) cast a shadow.

## Components (`frontend/src/components`)

| Component | States / behaviour |
|---|---|
| `Button` (primary, secondary, ghost, danger, danger-ghost; sm/md) | hover, focus ring, disabled, **busy** (spinner, aria-busy) |
| `TextField`, `SelectField`, `TextArea`, `Checkbox` | label always visible, hint, error (aria-invalid + message), focus halo |
| `Panel`, `PageHeader`, `Tabs` (role=tablist), `Badge` (7 tones) | — |
| `Loading`, `Notice` (info/success/warning/error), `ErrorState` (with retry), `Empty` (with action) | every list has an empty state that tells the user what to do |
| `Dialog` (focus moved in, Esc closes, focus restored), confirmation dialog for destructive actions, toasts (auto-dismiss, aria-live) | — |
| `Scoreline`, `MatchRow`, `Bracket`, `StandingsTable`, `TournamentList`, status badges | sport-specific components |
| `Layout` (role-aware sidebar, top bar with search and notification count, mobile drawer), `RequireAuth` (redirect / "no access" state) | — |

## Responsive behaviour

* ≤ 960 px: sidebar becomes a drawer opened from the top bar.
* Panels are CSS containers: match rows reflow according to the **panel** width (container queries), so the same component works in a full-width list and a half-width dashboard card.
* ≤ 720 px: data tables turn into labelled stacked rows.
* ≤ 640 px: the bracket reads top-to-bottom round after round; tournament facts use two columns.
* Verified at 1440, 820 and 390 px wide with no horizontal overflow (screenshots in `docs/screenshots`, Playwright mobile tests).

## Accessibility

Semantic landmarks (`aside`, `nav`, `main`, `header`), labelled inputs, visible keyboard focus (yellow ring), `aria-live` toasts, `role=alert` for errors, tab semantics, table captions, accessible names for scores ("Score 3 to 1") and bracket matches, `prefers-reduced-motion` respected, contrast ≥ 4.5:1 for text.

## Voice

Plain verbs, sentence case, actions named for what happens ("Generate fixtures", "Submit result", "Withdraw"), and toasts that repeat the action ("Registration withdrawn."). Errors come from the backend's rule and say what to do ("Close registration before forming teams.").
