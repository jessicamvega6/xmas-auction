# Xmas Auction — Plan

A mobile-first web app the auctioneer uses on a phone during the family "Xmas Auction".
Everyone starts with the same pretend money. Each gift is auctioned off. The auctioneer
records who won and for how much, and the app deducts the amount from that player's balance.
Once a player's balance hits 0, their name is crossed off.

> This plan is a living document. When the implementation drifts from it, the change is
> logged in [`docs/blog-notes.md`](blog-notes.md) ("Plan vs. reality"), not silently edited away.

## Decisions (from kickoff Q&A, 2026-12-07)

| Topic | Decision | Why |
|---|---|---|
| Java | **17** (Spring Boot 3.3) | The brief said both 21 and 17. The constraint wins, and 17 is installed. |
| Frontend | React 18 + Vite, mobile-first CSS | From the brief |
| Scaffold | User's `springboot-react-template` | Same stack, with test runners already wired |
| Persistence | **DynamoDB** in production, **in-memory** repositories for local runs and tests | ~$0/mo on the always-free tier, and data survives redeploys |
| Hosting | **AWS Lambda (Java 17 + SnapStart) behind API Gateway; React build on S3 + CloudFront** | ~$0/mo at party scale. The user chose this over Lightsail (~$10/mo). |
| Repo | `jessicamvega6/xmas-auction`, public | Linked from the blog |
| Spec gate | CI check + branch protection on `main` | "No PR merges without a spec" |
| Rules in scope | Reject bids over balance, undo last sale, edit/remove players | Chosen by the user |
| Out of scope | Recording gift names / per-player history | Not chosen by the user |

## Domain rules

1. **Starting balance:** a whole number ≥ 1. Every player starts with it.
   It can only be changed while **no sales** have been recorded. Changing it resets every player to the new amount.
2. **Players:** at most **40**. A name is trimmed, 1–40 characters, and unique (case-insensitive).
3. **Sale:** `(playerId, amount)`.
   - `amount` must be a **whole number** ≥ 1. `5.5`, `"5"`, `1e2`, and `null` are all rejected with 400.
   - `amount` must be ≤ the player's current balance (otherwise 409).
   - A player whose balance is 0 can't win (they're "out").
   - On success, `balance -= amount`.
4. **Out of money:** `balance == 0` → `out: true`. The UI crosses off the name and disables it in the winner picker.
5. **Undo last sale:** removes the most recent sale and refunds its amount. Repeatable (each undo pops one more). 404 if there are no sales.
6. **Edit player:** rename at any time (the same name rules apply).
7. **Remove player:** allowed at any time. The player's sales are deleted along with them, so undo skips them.
   *(The alternative, blocking removal when a player has sales, was rejected because it contradicts "remove after the auction starts".)*
8. **Single auction:** there is one auction at a time. "Start a new auction" clears all players and sales.

## Architecture

```
frontend (React, S3+CloudFront) --/api/*--> CloudFront --> API Gateway (HTTP API) --> Lambda (Spring Boot)
                                                                                         |
                                                                                    DynamoDB (1 table)
```

CloudFront serves the SPA and routes `/api/*` to API Gateway, so the browser sees one origin.
That means no CORS, and no mixed-content problem.

Backend packages (`com.xmasauction`):

```
controller/   REST endpoints, HTTP only
service/      AuctionService: all rules above (pure Java, fast unit tests)
repository/   interfaces + inmemory/ (local, tests) + dynamo/ (prod profile)
dto/          request/response records
model/        Player, Sale, AuctionSettings
exception/    domain exceptions + @RestControllerAdvice -> 400/404/409 JSON
```

Testing strategy:
- **Core logic (TDD, red then green):** `AuctionServiceTest`, plain JUnit using in-memory repos. Milliseconds, no Spring context.
- **HTTP contract:** MockMvc controller tests (validation, status codes, whole-number parsing).
- **Full workflow:** one `AuctionWorkflowIT` test drives setup → add players → sales → someone goes out → undo → edit/remove, through HTTP.
- **Frontend:** Vitest + React Testing Library with `fetch` stubbed.
- **DynamoDB repos:** tested against DynamoDB Local via Testcontainers (Docker).

## Spec-driven development

- Each feature gets `specs/NNN-feature-name.md` (see [`specs/README.md`](../specs/README.md)) **before** any code.
- A spec lists acceptance criteria as `AC-n` Given/When/Then items. Tests reference them (`// AC-2`).
- Every PR description must contain `Spec: specs/NNN-feature-name.md`.
- CI job `spec-check` fails if a PR changes production code (`backend/src/main/**`, non-test `frontend/src/**`, or `infra/**`) and doesn't reference an existing spec.
- Branch protection on `main` requires `spec-check`, `backend`, and `frontend` to pass, and applies to admins too.

## Batches (vertical slices, each ends in a commit + PR)

| # | Slice | Spec | End-to-end result |
|---|---|---|---|
| 0 | Repo, plan, spec process, CI + spec gate, branch protection | — (process only) | Public repo with CI running on PRs |
| 1 | Auction setup: set starting balance, add/list players (max 40) | `001-auction-setup` | On the phone, enter $100 and add names; see everyone at $100 |
| 2 | Record a sale: whole numbers only, reject over-balance bids, deduct, cross off at 0 | `002-record-sale` | Pick a winner, type the bid, and the balance drops; a $0 player is struck through |
| 3 | Undo last sale | `003-undo-sale` | Tap Undo and the money comes back |
| 4 | Edit / remove players, start new auction | `004-manage-players` | Rename a typo, remove someone, or reset for next year |
| 5 | DynamoDB repositories (`dynamo` profile) | `005-dynamodb-persistence` | The same tests pass against DynamoDB Local |
| 6 | AWS deploy: SAM template (Lambda + SnapStart, HTTP API, DynamoDB), S3 + CloudFront | `006-aws-deploy` | A public URL works on a phone. **Needs the user's AWS go-ahead (it costs money and is outward-facing).** |
| 7 | Blog write-up pass: screenshots, gotchas, plan vs. reality | — | `docs/blog-notes.md` ready to paste |

Every batch: write spec → failing test (red) → minimum code (green) → refactor → update README gaps → commit → PR.

## Known risks / open questions

- **No authentication.** Anyone with the URL could record sales. Acceptable for a one-night family event on an unguessable URL. Listed as a gap; a shared PIN could be added later.
- **Java on Lambda cold starts:** mitigated with SnapStart. Expect ~1 s for the first request after idle.
- **Concurrent auctioneers:** assumes one phone. The in-memory repo is synchronized, and DynamoDB uses a conditional transaction (`balance >= amount`).
- **AWS SAM CLI is not installed yet.** It's needed in batch 6.
