# Xmas Auction — Plan

A mobile-first web app for the family "Xmas Auction". Everyone starts with the same pretend money.
The **admin** (auctioneer) runs the auction from a secret admin page: they set the starting balance,
then record who won each gift and for how much, and the app deducts the amount. Each **player** joins on
their own phone by entering their name and choosing a 4-digit PIN. They see **only their own balance**,
plus a shared board where anyone who is out of money is crossed off.

**Scale:** ≤ 40 people, one evening a year, pretend money. **Rule of thumb: build the simplest thing that works at that scale.**

> This plan is a living document. Changes to it are logged in [`docs/blog-notes.md`](blog-notes.md) ("Plan vs. reality").

## Decisions

| Topic | Decision |
|---|---|
| Stack | Java 17 / Spring Boot 3.3 backend, React 18 + Vite frontend, mobile-first CSS |
| Hosting | **Frontend: GitHub Pages** (`jessicamvega6.github.io/xmas-auction/`). **Backend: one AWS Lambda behind a Function URL** (no API Gateway, no CloudFront, no SnapStart). **Data: one DynamoDB table.** About $0/mo. |
| Go-live | **Live from batch 1.** Every batch ships to the live URL. |
| Local runs and unit tests | In-memory repository (no AWS needed) |
| Routing | Hash routes (`#/`, `#/me`, `#/admin/<token>`), because GitHub Pages can't rewrite deep links |
| Admin auth | Secret admin URL `#/admin/<token>`. The token comes from `ADMIN_TOKEN` (a Lambda env var) and is sent as the `X-Admin-Token` header. |
| Player auth | Players **join themselves** with a name and their own 4-digit PIN, and log back in with name + PIN |
| Visibility | Admin sees all names and balances. Players see their own balance, plus a board of names with "out" players crossed off (no amounts). |
| Process | Spec per feature → failing test → minimum code → PR. CI `spec-check` (spec named, changed in the PR, and every `AC-NNN-n` criterion tagged in a test) + branch protection. **The user merges PRs.** |

## Domain rules

0. **Game state:** `LOBBY` → (admin taps **START**) → `STARTED`. In the lobby players can join but no sales can be recorded. Once started, sales are allowed and joining is closed.
1. **Starting balance:** a whole number ≥ 1, set by the admin. Setting it again **resets**: everyone goes to the new amount, all sales are cleared, and the game goes **back to `LOBBY`**, so joining re-opens until START is tapped again. The UI asks for confirmation first.
2. **Join:** name (trimmed, 1–40 characters, unique ignoring case) + 4-digit PIN. The player starts at the starting balance and is logged in.
   Joining is allowed only when the starting balance is set, the game is in **`LOBBY`** (START not tapped yet), and there are fewer than **40** players. Otherwise the app replies "Joining is closed" or "Auction is full".
2a. **START** (admin): needs a starting balance and at least 1 player. It moves the game to `STARTED` and closes joining. The UI asks for confirmation first.
3. **Sale** (admin, only when `STARTED`; otherwise 409 "Game hasn't started"): winner + amount.
   - The amount must be a **whole number** ≥ 1 (`5.5`, `"5"`, `null` → 400).
   - The amount must be ≤ the winner's balance (otherwise 409).
   - The winner's balance decreases by the amount.
4. **Out:** balance 0 → crossed off on the admin list and on the board. A player who is out can't win.
5. **Undo last sale** (admin): refunds the most recent sale. Repeatable.
6. **Manage players** (admin): rename, set a replacement PIN (for a forgotten one), remove (also deletes their sales), start a new auction (deletes everyone, back to `LOBBY`).
7. **Login:** name + PIN → a session token stored on the phone. No lockout after wrong PINs (removed 2026-12-08: not needed for a party game).
8. PINs are stored hashed (BCrypt).
9. The player screen refreshes its balance every 5 s.

## Architecture

```
phones ── GitHub Pages (React) ── HTTPS ──► Lambda Function URL (Spring Boot) ──► DynamoDB
```

Backend packages (`com.xmasauction`): `controller/`, `service/`, `repository/` (interface + `InMemory…` + `Dynamo…`), `dto/`, `model/`, `exception/`.

Deploy:
- **Backend:** one small AWS SAM template (`infra/template.yaml`) with the Lambda, Function URL (with CORS) and DynamoDB table, deployed with `sam deploy` from a laptop.
- **Frontend:** a GitHub Action builds and publishes it to Pages on merge to `main`.

## Testing

- **Core logic (TDD):** plain JUnit tests of the services with the in-memory repository. Milliseconds.
- **HTTP:** MockMvc tests for status codes, whole-number parsing, and admin/player access.
- **Full workflow:** one test drives join → START → sale → player goes out → undo → reset (back to lobby) over HTTP.
- **Live smoke check:** `scripts/smoke.sh <api-url>` runs the same happy path against the deployed app after each deploy.
- **Frontend:** Vitest + React Testing Library.

## Batches

| # | Slice | Spec | Live result |
|---|---|---|---|
| 0 | Repo, plan, CI + spec gate | — | ✅ Done |
| 0b | Remove the template's sample `Item` code, JPA and H2 | `000-remove-template-sample` | Placeholder page; `/api/items` returns 404 |
| 1 | **Setup + join, deployed:** admin sets the starting balance; players join; admin list; DynamoDB repo; SAM deploy; Pages deploy | `001-setup-and-join` | On real phones: admin sets $100, a player joins and sees $100 |
| 2 | **START + record a sale:** START button (joining closes), whole numbers, ≤ balance, cross off at 0 | `002-start-and-record-sale` | Admin taps START; a late join is refused; admin records a win; the balance drops; a $0 player is struck through |
| 3 | **Player login + live balance + board** (polling) | `003-player-view` | A player reopens the app, logs in, and watches their balance change |
| 4 | **Undo + reset** | `004-undo-and-reset` | Admin fixes a mis-tap; admin resets everyone and the game returns to the lobby |
| 5 | **Manage players** (rename, replacement PIN, remove, new auction) | `005-manage-players` | Fix a typo, help a forgotten PIN, remove an impostor |
| 6 | Blog write-up: screenshots, gotchas, plan vs. reality | — | `docs/blog-notes.md` ready to paste |

## Needs from the user before batch 1 can go live

- An AWS account with CLI credentials on this laptop (`aws configure`). The AWS CLI is already installed.
- OK to install the AWS SAM CLI (`brew install aws-sam-cli`).
- OK to turn on GitHub Pages for the repo.
- Go-ahead for the **first** deploy, since it creates real AWS resources.

## Known risks and gaps

- **Cold starts:** without SnapStart, the first request after idle takes several seconds. Open the admin page a minute before starting. Polling keeps it warm during the party.
- **Secret admin URL:** whoever sees it is admin. Rotate `ADMIN_TOKEN` if it leaks.
- **4-digit PINs** are guessable, and there is no limit on wrong guesses. Accepted, since it's pretend money at a family party.
- **Name squatting:** someone could join as "Grandma" first. The admin can remove them, and joining closes at START.
- **The Function URL is public.** Anyone can call the API, but admin actions need the token and balances need a session.
- **One admin phone assumed.** Sales use a DynamoDB conditional write (`balance >= amount`), so two admins can't overdraw a player.
