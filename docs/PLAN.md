# Xmas Auction — Plan

A mobile-first web app for the family "Xmas Auction". Everyone starts with the same pretend money.
The **admin** (auctioneer) runs the auction from a secret admin page: they set the starting balance,
then record who won each gift and for how much, and the app deducts the amount. Each **player** joins on
their own phone by entering their name and choosing a 4-digit PIN. They see **only their own balance**,
plus a shared board where anyone who is out of money is crossed off.

> This plan is a living document. When the implementation (or the requirements) drift from it,
> the change is logged in [`docs/blog-notes.md`](blog-notes.md) ("Plan vs. reality"), not silently edited away.

## Decisions

| Topic | Decision | Why |
|---|---|---|
| Java | **17** (Spring Boot 3.3) | The brief said both 21 and 17. The constraint wins, and 17 is installed. |
| Frontend | React 18 + Vite, mobile-first CSS, React Router | From the brief. Routes needed for admin vs. player views. |
| Scaffold | User's `springboot-react-template` | Same stack, with test runners already wired |
| Persistence | **DynamoDB** in prod, **in-memory** repositories locally and in tests | ~$0/mo, and data survives redeploys |
| Hosting | **Lambda (Java 17 + SnapStart) + API Gateway; React on S3 + CloudFront** | ~$0/mo at party scale |
| Repo | `jessicamvega6/xmas-auction`, public | Linked from the blog |
| Spec gate | CI `spec-check` + branch protection (PR required, checks required, admins included) | "No PR merges without a spec" |
| Roles (v2, 2026-12-08) | **Admin** and **Player** | Only the admin resets balances and records winners. Players see only their own balance. |
| Admin auth | **Secret admin URL** `/admin/<token>` | Chosen by the user. No login screen. |
| Player auth | **Name + 4-digit PIN**, chosen by the player when they join | Chosen by the user (v3, 2026-12-08) |
| Joining | Players **join themselves**. Joining opens once the admin sets the starting balance and **closes automatically at the first sale**. | Chosen by the user. Stops latecomers from joining mid-auction with a full balance. |
| Merging PRs | **The user merges.** Claude opens each PR and waits. | Chosen by the user |
| Visibility | Admin sees all names and balances. Players see their own balance and a board of names, with "out" players crossed off (**no amounts**). | Chosen by the user |
| Reset | Admin can reset the starting balance **at any time**. Everyone goes back to the new amount and sales are cleared, after confirmation. | Chosen by the user |
| Security framework | Small custom servlet filter, **not** Spring Security | Two simple token checks. Keeps Lambda cold starts and the code small. Revisit if it grows. |

## Roles and what they can do

| Action | Admin | Player | Anonymous |
|---|---|---|---|
| Set / reset starting balance | ✅ | ❌ | ❌ |
| Join (name + own PIN), before the first sale | — | — | ✅ (becomes a player) |
| Rename / remove players, set a replacement PIN | ✅ | ❌ | ❌ |
| Record a sale (winner + amount) | ✅ | ❌ | ❌ |
| Undo last sale | ✅ | ❌ | ❌ |
| See every player's balance | ✅ | ❌ | ❌ |
| See **own** balance | — | ✅ | ❌ |
| See board (names + crossed off, no amounts) | ✅ | ✅ | ✅ (the login screen needs the names) |

## Domain rules

1. **Starting balance:** a whole number ≥ 1. Only the admin sets it.
   Setting it again **resets**: every player's balance goes to the new amount and all sales are deleted. The UI asks for confirmation first.
2. **Joining:** a player enters a name and chooses a **4-digit PIN** (`0000`–`9999`). They then start at the
   starting balance and are logged in straight away.
   - Joining is allowed only when the starting balance is set, **no sale has been recorded yet**, and there are fewer than **40** players. Otherwise the request fails with 409 and a clear message ("Joining is closed").
   - A name is trimmed, 1–40 characters, and unique (case-insensitive): "That name is taken".
   - PINs don't need to be unique (login is name + PIN).
   - Because a reset clears all sales, **a reset re-opens joining**. That's intended, since it's a fresh start.
3. **Sale** (admin only): `(playerId, amount)`.
   - `amount` must be a **whole number** ≥ 1. `5.5`, `"5"`, `1e2`, and `null` are all rejected with 400.
   - `amount` must be ≤ the player's balance (otherwise 409).
   - A player whose balance is 0 can't win.
   - On success, `balance -= amount`.
4. **Out of money:** `balance == 0` → `out: true`. The name is crossed off on the admin list and on the public board.
5. **Undo last sale** (admin): removes the most recent sale and refunds it. Repeatable. 404 if there are no sales.
6. **Edit player** (admin): rename at any time. If a player forgets their PIN, the admin sets a replacement PIN
   and tells them. PINs are hashed, so they can't be looked up. A new PIN logs out that player's sessions.
7. **Remove player** (admin): allowed at any time. Deletes the player's sales and sessions.
8. **Start new auction** (admin): deletes all players and sales.
9. **Player login:** name + PIN → a random session token (kept in the phone's `localStorage`).
   After **5 wrong PINs, that player is locked for 5 minutes**. Lockout state lives in the repository, not in memory, because Lambda runs several instances.
10. **Player view** polls `GET /api/me` every 5 s so the balance updates after a sale without a manual refresh.

## API sketch

| Method | Path | Who | Purpose |
|---|---|---|---|
| GET | `/api/board` | anyone | `[{id, name, out}]` (no amounts) |
| POST | `/api/join` | anyone (before the first sale) | `{name, pin}` → `{token, playerId}`, 201 |
| POST | `/api/login` | anyone | `{name, pin}` → `{token, playerId}` |
| GET | `/api/me` | player (`Authorization: Bearer <session>`) | `{name, balance, out}` |
| GET | `/api/admin/auction` | admin (`X-Admin-Token`) | starting balance, all players with balances, sale count |
| PUT | `/api/admin/auction/starting-balance` | admin | set/reset (clears sales) |
| PUT/DELETE | `/api/admin/players/{id}` | admin | rename, replacement PIN / remove |
| POST | `/api/admin/sales` | admin | record a sale |
| DELETE | `/api/admin/sales/last` | admin | undo |
| DELETE | `/api/admin/auction` | admin | start a new auction |

The admin token comes from the `ADMIN_TOKEN` env var: a long random string set in AWS and in local dev.
It's compared in constant time. The frontend route `/admin/:token` keeps it in `sessionStorage` and sends it as a header,
so the token isn't in every API URL.

## Architecture

```
phones (React SPA from S3 via CloudFront)
   │  /api/*  (same origin, so no CORS)
   ▼
CloudFront ──► API Gateway (HTTP API) ──► Lambda: Spring Boot (SnapStart) ──► DynamoDB (1 table)
```

Backend packages (`com.xmasauction`):

```
controller/   AdminController, PlayerController, BoardController (HTTP only)
service/      AuctionService (rules), PlayerAuthService (PIN login, lockout, sessions)
repository/   interfaces + inmemory/ (local, tests) + dynamo/ (prod profile)
dto/          request/response records
model/        Player, Sale, AuctionSettings, Session
security/     AdminTokenFilter, PlayerSessionFilter
exception/    domain exceptions + @RestControllerAdvice -> 400/401/403/404/409/423 JSON
```

Frontend routes:

```
/                 join (name + choose PIN) or log in (pick name, enter PIN)
/me               my balance + board
/admin/:token     admin dashboard: starting balance, players, record sale, undo, reset
```

Testing strategy:
- **Core logic (TDD, red then green):** `AuctionServiceTest` and `PlayerAuthServiceTest`, plain JUnit with in-memory repos and an injectable `Clock` (for lockout timing). No Spring context.
- **HTTP contract + security:** MockMvc tests. Every admin endpoint returns 401 without the token, and a player can't read another player's balance.
- **Full workflow:** `AuctionWorkflowIT` drives admin setup → players log in → sales → a player goes out (crossed off on the board) → undo → reset → edit/remove, all over HTTP.
- **Frontend:** Vitest + React Testing Library with `fetch` stubbed.
- **DynamoDB repos:** tested against DynamoDB Local via Testcontainers.

## Spec-driven development

- Each feature gets `specs/NNN-feature-name.md` **before** code (see [`specs/README.md`](../specs/README.md)).
- Acceptance criteria are `AC-n` Given/When/Then items. Tests reference them (`// AC-2`).
- Every PR description contains `Spec: specs/NNN-feature-name.md`. The `spec-check` CI job and branch protection enforce it.

## Batches (vertical slices, each ends in a commit + PR)

| # | Slice | Spec | End-to-end result |
|---|---|---|---|
| 0 | Repo, plan, spec process, CI + spec gate, branch protection | — | ✅ Done |
| 1 | **Setup + join:** admin token gate, admin sets starting balance; players join with name + own PIN (max 40) and land on "my balance"; admin list. Template `Item` code removed. | `001-setup-and-join` | Admin opens `/admin/<token>` and enters $100; a player joins on their phone and sees $100; the admin sees them in the list. A wrong or missing admin token is rejected. |
| 2 | **Record a sale:** whole numbers only, reject over-balance bids, deduct, cross off at 0, **joining closes** | `002-record-sale` | Admin picks the winner and types the bid; the balance drops; a $0 player is struck through; a new join is refused |
| 3 | **Player login + live balance + board:** log back in with name + PIN, lockout, polling | `003-player-view` | A player reopens the app, logs in, and watches only their own balance update after a sale, plus who's crossed off |
| 4 | **Undo last sale + reset starting balance** | `004-undo-and-reset` | Admin fixes a mis-tap; admin resets everyone to a new amount after confirming |
| 5 | **Manage players:** rename, replacement PIN, remove, start new auction | `005-manage-players` | Fix a typo, help a player who forgot their PIN, remove an impostor, start fresh for next year |
| 6 | DynamoDB repositories (`dynamo` profile) | `006-dynamodb-persistence` | The same tests pass against DynamoDB Local |
| 7 | AWS deploy: SAM (Lambda + SnapStart, HTTP API, DynamoDB, `ADMIN_TOKEN` secret), S3 + CloudFront | `007-aws-deploy` | A public URL works on phones. **Needs the user's go-ahead (it costs money and is outward-facing).** |
| 8 | Blog write-up pass: screenshots, gotchas, plan vs. reality | — | `docs/blog-notes.md` ready to paste |

Every batch: write spec → failing test (red) → minimum code (green) → refactor → update README gaps → commit → PR → **the user merges** → next batch.

## Known risks / open questions

- **Secret admin URL:** whoever sees the link is admin. It also lands in browser history and possibly CloudFront access logs.
  Mitigation: a long random token that can be rotated by changing `ADMIN_TOKEN`. Listed as a gap.
- **4-digit PINs are weak** (10,000 combinations). Mitigated by the 5-attempt lockout. Fine for pretend money at a family party, but not for anything real.
- **PIN storage:** hashed (BCrypt) so they aren't stored in plain text. With only 10,000 values, though, hashing alone doesn't stop an attacker who steals the DB, and the lockout is the real control. The admin also needs to be able to *show* a PIN when a player forgets it, which conflicts with hashing. **Decision:** hash, and when a PIN is forgotten the admin sets a new one rather than looking it up.
- **Java on Lambda cold starts:** mitigated with SnapStart. Expect ~1 s for the first request after idle.
- **Name squatting:** with self-join, anyone with the app URL could join as "Grandma" before Grandma does.
  Mitigation: the admin can remove players (batch 5), and joining closes at the first sale. Listed as a gap.
- **Concurrent admins:** assumes one admin phone. The in-memory repo is synchronized, and DynamoDB uses a conditional transaction (`balance >= amount`).
- **Polling every 5 s** from up to 40 phones is about 8 req/s. That's far inside the Lambda/DynamoDB free tiers.
- **AWS SAM CLI is not installed yet.** It's needed in batch 7.
