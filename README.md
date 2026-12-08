# xmas-auction

A mobile-first web app for running a family **Xmas Auction**. Everyone starts with the same
pretend money. Players join on their own phones by entering their name and choosing a 4-digit PIN.
The admin (auctioneer) uses a secret admin link to set the starting balance and to record who won each gift
and for how much, and the app deducts the bid. Each player sees only their own balance. Anyone who runs out of money is crossed off on the shared board.

Spring Boot 3 (Java 17) REST API on AWS Lambda (Function URL) + DynamoDB; React (Vite) frontend on GitHub Pages.

- **Plan:** [`docs/PLAN.md`](docs/PLAN.md)
- **Specs (written before code):** [`specs/`](specs/)
- **Blog notes, gotchas, plan vs. reality:** [`docs/blog-notes.md`](docs/blog-notes.md)

> **Status:** batch 0 done (repo, plan, CI, spec gate), and the template's sample `Item` code is removed.
> The app is a placeholder page; auction features start in batch 1.

## Gaps and shortcuts

Documented here so nothing is mistaken for "done". Documenting a gap is **not** implementing it.

| Gap / shortcut | Why | Planned fix |
|---|---|---|
| No auction features yet: the app is a placeholder page | Template sample removed; features not built yet | Batches 1–5 |
| No admin or player auth yet | Not built yet | Admin token: batch 1. Player PIN login: batch 3. |
| Admin access is a secret URL: anyone who sees the link is admin, and it stays in browser history | Chosen for simplicity over a password or Cognito | Rotate `ADMIN_TOKEN` if leaked. Not planned further. |
| Self-join allows name squatting (someone joins as "Grandma" first) | Players register themselves | Admin can remove players (batch 5). Joining closes when the admin taps START. |
| 4-digit PINs are guessable (10,000 values), and there's no limit on wrong guesses | Chosen for ease at a party; lockout dropped as over-engineering | None planned. Pretend money only. |
| No data storage at all yet | Template's H2 database removed; nothing needs storage until batch 1 | DynamoDB (in-memory for tests), batch 1 |
| Not deployed | The first deploy needs AWS credentials and the owner's go-ahead | Batch 1 |
| Player session tokens never expire (specs 001, 003) | Random tokens that only unlock one pretend balance | None planned |
| Setting a new PIN doesn't log the player out of phones they're already on (spec 005) | Kept simple | None planned |
| Slow first request after idle (Lambda cold start, no SnapStart) | Kept deliberately simple | Open the admin page a minute early |
| Spec gate proves every acceptance criterion has a passing, tagged test, but not that the test really checks it (or that a skipped test isn't carrying a tag) | A script can't judge test quality | Human review of each PR |
| Branch protection can be turned off by the repo owner | GitHub always lets owners change settings | None. Process discipline. |

## Run the tests

```bash
cd backend && ./mvnw test     # backend (JUnit + MockMvc; no tests until batch 1)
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
cd backend && ./mvnw spring-boot:run        # API on http://localhost:8080
cd frontend && npm install && npm run dev   # UI on http://localhost:5173
```

Open http://localhost:5173. Vite proxies `/api/*` to the backend, so there's no CORS config.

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

None yet: the template's sample `/api/items` was removed ([spec 000](specs/000-remove-template-sample.md)). Batch 1 adds the auction API.

## Layout

```
backend/
  pom.xml                     Spring Boot web + validation (no database yet)
  src/main/java/com/xmasauction/Application.java
frontend/
  vite.config.js              /api proxy to the backend
  src/App.jsx                 placeholder page (batch 1 adds the real screens)
  src/App.test.jsx            Vitest + React Testing Library
  src/setupTests.js           jest-dom matchers, cleanup between tests
specs/                        one spec per feature, written before code
scripts/check-spec.sh         CI spec gate (+ test-check-spec.sh)
docs/                         plan and blog notes
```
