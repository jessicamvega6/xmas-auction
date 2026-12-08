# xmas-auction

A mobile-first web app for running a family **Xmas Auction**. Everyone starts with the same
pretend money. Players join on their own phones by entering their name and choosing a 4-digit PIN.
The admin (auctioneer) uses a secret admin link to set the starting balance and to record who won each gift
and for how much, and the app deducts the bid. Each player sees only their own balance. Anyone who runs out of money is crossed off on the shared board.

Spring Boot 3 (Java 17) REST API on AWS Lambda (Function URL) + DynamoDB; React (Vite) frontend on GitHub Pages.

- **Plan:** [`docs/PLAN.md`](docs/PLAN.md)
- **Specs (written before code):** [`specs/`](specs/)
- **Blog notes, gotchas, plan vs. reality:** [`docs/blog-notes.md`](docs/blog-notes.md)

> **Status:** batch 0 (repo, plan, CI, spec gate). The app still contains the template's sample
> `Item` CRUD. Auction features start in batch 1.

## Gaps and shortcuts

Documented here so nothing is mistaken for "done". Documenting a gap is **not** implementing it.

| Gap / shortcut | Why | Planned fix |
|---|---|---|
| No auction features yet; the template's `Item` CRUD is still in place | Batch 0 was repo/process setup only | Batches 1–4 |
| No admin or player auth yet | Not built yet | Admin token: batch 1. Player PIN login: batch 3. |
| Admin access is a secret URL: anyone who sees the link is admin, and it stays in browser history | Chosen for simplicity over a password or Cognito | Rotate `ADMIN_TOKEN` if leaked. Not planned further. |
| Self-join allows name squatting (someone joins as "Grandma" first) | Players register themselves | Admin can remove players (batch 5). Joining closes when the admin taps START. |
| 4-digit PINs are guessable (10,000 values), and there's no limit on wrong guesses | Chosen for ease at a party; lockout dropped as over-engineering | None planned. Pretend money only. |
| Data is in-memory only (lost on restart) | DynamoDB comes with the first deploy | Batch 1 |
| Not deployed | The first deploy needs AWS credentials and the owner's go-ahead | Batch 1 |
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

Every backend restart resets the in-memory database to the rows in `data.sql`.

## API

| Method | Path              | Body                        | Response         |
|--------|-------------------|-----------------------------|------------------|
| GET    | `/api/items`      |                             | 200, list        |
| GET    | `/api/items/{id}` |                             | 200, or 404      |
| POST   | `/api/items`      | `{"name","description"}`    | 201, created     |
| PUT    | `/api/items/{id}` | `{"name","description"}`    | 200, or 404      |
| DELETE | `/api/items/{id}` |                             | 204, or 404      |

`name` is required (max 100 characters). Invalid input returns 400.

## Layout

```
backend/
  pom.xml
  src/main/java/com/xmasauction/
    Application.java          Spring Boot entry point
    item/Item.java            JPA entity + validation
    item/ItemRepository.java  Spring Data repository
    item/ItemController.java  REST CRUD endpoints
  src/main/resources/
    application.properties    H2 in-memory DB, H2 console at /h2-console
    data.sql                  seed rows
  src/test/.../ItemControllerTest.java
frontend/
  vite.config.js              /api proxy
  src/api.js                  fetch wrappers for each endpoint
  src/App.jsx                 list / add / edit / delete UI
  src/App.test.jsx            Vitest + React Testing Library tests (fetch is stubbed)
  src/setupTests.js           jest-dom matchers, cleanup between tests
```

## Adding another resource

Copy the `item` package (entity, repository, controller), rename it, then add matching functions to `src/api.js` and a component that uses them. The H2 database rebuilds tables from your entities on every start, and data resets each restart.
