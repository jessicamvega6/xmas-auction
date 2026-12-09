# xmas-auction

A mobile-first web app for running a family **Xmas Auction**. Everyone starts with the same
pretend money. Players join on their own phones by entering their name and choosing a 4-digit PIN.
The admin (auctioneer) uses a secret admin link to set the starting balance and to record who won each gift
and for how much, and the app deducts the bid. Each player sees only their own balance. Anyone who runs out of money is crossed off on the shared board.

Spring Boot 3 (Java 17) REST API on AWS Lambda (Function URL) + DynamoDB; React (Vite) frontend on GitHub Pages.

- **Plan:** [`docs/PLAN.md`](docs/PLAN.md)
- **Specs (written before code):** [`specs/`](specs/)
- **Blog notes, gotchas, plan vs. reality:** [`docs/blog-notes.md`](docs/blog-notes.md)

> **Status:** all five batches built (specs [001](specs/001-setup-and-join.md)–[005](specs/005-manage-players.md)): join, log in, START, record and undo sales,
> reset, manage players, and a live balance and board on each phone. Live at https://jessicamvega6.github.io/xmas-auction/.

## Gaps and shortcuts

Documented here so nothing is mistaken for "done". Documenting a gap is **not** implementing it.

| Gap / shortcut | Why | Planned fix |
|---|---|---|
| Admin access is a secret URL: anyone who sees the link is admin, and it stays in browser history | Chosen for simplicity over a password or Cognito | Rotate `ADMIN_TOKEN` if leaked. Not planned further. |
| Self-join allows name squatting (someone joins as "Grandma" first) | Players register themselves | Admin can remove players (batch 5). Joining closes when the admin taps START. |
| 4-digit PINs are guessable (10,000 values), and there's no limit on wrong guesses | Chosen for ease at a party; lockout dropped as over-engineering | None planned. Pretend money only. |
| Local runs keep data in memory; it's lost on restart | Only the Lambda uses DynamoDB | None needed |
| On Lambda, two people joining at the same instant with the same name (or as the 40th and 41st) could both get in | The checks aren't one atomic DynamoDB write | Admin can remove a duplicate (batch 5) |
| Player session tokens never expire (specs 001, 003) | Random tokens that only unlock one pretend balance | None planned |
| Setting a new PIN doesn't log the player out of phones they're already on (spec 005) | Kept simple | None planned |
| Slow first request after idle (Lambda cold start, no SnapStart) | Kept deliberately simple | Open the admin page a minute early |
| Spec gate proves every acceptance criterion has a passing, tagged test, but not that the test really checks it (or that a skipped test isn't carrying a tag) | A script can't judge test quality | Human review of each PR |
| Branch protection can be turned off by the repo owner | GitHub always lets owners change settings | None. Process discipline. |

## Run the tests

```bash
cd backend && ./mvnw test     # backend (JUnit + MockMvc)
cd frontend && npm test       # frontend (Vitest + React Testing Library); npm run test:watch to re-run on save
scripts/test-check-spec.sh    # the CI spec gate
```

## Contributing: spec-driven, test-first

1. Write or update a spec in `specs/NNN-name.md` with criteria `AC-NNN-n` (see [`specs/README.md`](specs/README.md)).
2. Write a failing test for each acceptance criterion, tagged `// AC-NNN-n`. Run it and watch it go **red**.
3. Write the minimum code to turn it **green**, then refactor.
4. Open a PR whose description contains `Spec: specs/NNN-name.md`.
   CI (`spec-check`, `backend`, `frontend`) must pass before `main` accepts the merge.

## Run it

Two terminals:

```bash
ADMIN_TOKEN=dev ./mvnw spring-boot:run      # in backend/; API on http://localhost:8080
cd frontend && npm install && npm run dev   # UI on http://localhost:5173
```

Open http://localhost:5173 to join, and http://localhost:5173/#/admin/dev for the admin page. Vite proxies `/api/*` to the backend, so there's no CORS config.

If port 8080 is taken:

```bash
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8081
cd frontend && BACKEND_URL=http://localhost:8081 npm run dev
```

## Live reload

- **Frontend:** saving anything in `frontend/src` updates the browser immediately (Vite hot reload).
- **Backend:** Spring Boot DevTools restarts the app in a second or two whenever compiled classes change. Saving a `.java` file doesn't compile it, so trigger a build:
  - IntelliJ: Cmd+F9 (Build Project). For fully automatic reloads, enable *Settings → Build, Execution, Deployment → Compiler → Build project automatically* and *Settings → Advanced Settings → Allow auto-make to start even if developed application is currently running*.
  - Terminal: run `./mvnw compile` in a second terminal.

## API

Errors are `{"message": "..."}`. Admin calls need the `X-Admin-Token` header.

| Method | Path | Body | Returns |
|---|---|---|---|
| PUT | `/api/admin/settings` | `{startingBalance}` | `{state, startingBalance}`; also resets everyone, clears sales, back to the lobby |
| GET | `/api/admin/game` | | `{state, startingBalance, players: [{id, name, balance, out}], lastSale}` |
| GET | `/api/game` | | `{state, startingBalance}` |
| POST | `/api/players` | `{name, pin}` | 201 `{id, name, balance, sessionToken}` |
| POST | `/api/players/login` | `{name, pin}` | `{sessionToken, name, balance}` |
| GET | `/api/me` | (`Authorization: Bearer <sessionToken>`) | `{name, balance, startingBalance, giftsWon}` |
| GET | `/api/board` | (`Authorization: Bearer <sessionToken>`) | `[{name, out}]` (no balances) |
| POST | `/api/admin/start` | | `{state, startingBalance}` |
| POST | `/api/admin/sales` | `{playerId, amount}` | 201 `{saleId, playerId, amount, balanceAfter}` |
| POST | `/api/admin/sales/undo` | | `{saleId, playerId, amount, balanceAfter}` (the refunded sale) |
| PATCH | `/api/admin/players/{id}` | `{name}` | `{id, name, balance, out}` |
| PUT | `/api/admin/players/{id}/pin` | `{pin}` | 204 |
| DELETE | `/api/admin/players/{id}` | | 204 (their sales are deleted too) |
| POST | `/api/admin/new-auction` | | `{state, startingBalance}` (all players and sales deleted) |

## Deploy

Needs AWS CLI credentials (`aws sso login` or `aws configure`) and the SAM CLI.

1. **API:** `ADMIN_TOKEN=$(openssl rand -hex 16) scripts/deploy-backend.sh`. Keep the token: the admin page is `…/#/admin/<token>`.
   It prints the Function URL. Check it with `ADMIN_TOKEN=… scripts/smoke.sh <url>` (read-only).
2. **Frontend:** in the GitHub repo, set Pages' source to **GitHub Actions** and add a repository variable `API_URL` = the Function URL.
   The `Pages` workflow then publishes on every merge to `main` (it's skipped while `API_URL` is unset).

## Layout

```
backend/
  pom.xml                     Spring Boot web, BCrypt, AWS Lambda container, DynamoDB SDK
  src/main/java/com/xmasauction/
    controller/ service/ repository/ (InMemory… locally, Dynamo… with the "dynamo" profile)
    config/AdminTokenInterceptor.java   X-Admin-Token check for /api/admin/**
    StreamLambdaHandler.java            Lambda entry point
frontend/
  vite.config.js              /api proxy to the backend
  src/App.jsx                 header + hash routes (#/, #/login, #/me, #/admin/<token>, #/admin/<token>/players)
  src/pages/                  JoinPage, LoginPage, MePage (live balance + board), AdminPage (lobby + START), SaleScreen, ManagePlayersPage (+ tests)
  src/api.js                  fetch helper; VITE_API_URL in the Pages build
infra/template.yaml           SAM: Lambda + Function URL + DynamoDB table
specs/                        one spec per feature, written before code
scripts/                      check-spec.sh (CI gate), deploy-backend.sh, smoke.sh
docs/                         plan, blog notes, screen designs
```
