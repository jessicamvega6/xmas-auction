# Blog notes: building the Xmas Auction app

Raw material for the post on https://jessicamvega6.github.io/website/.
Append as we go. Don't rewrite history.

## Plan vs. reality

| Date | Planned | What actually happened | Why |
|---|---|---|---|
| 2026-12-07 | Java 21 (Context section of brief) | Java 17 | The brief also said Java 17 under Constraints, and only JDK 17 is installed |
| 2026-12-07 | Host alongside the blog on GitHub Pages | Lambda + API Gateway + DynamoDB, frontend on S3/CloudFront | GitHub Pages only serves static files and can't run a Java backend |
| 2026-12-07 | H2 database (template default) | In-memory repos locally, DynamoDB in prod; JPA/H2 removed | DynamoDB is ~$0 at this scale and survives redeploys. H2 in a container would be wiped on every deploy. |
| 2026-12-07 | Local folder `autionXmas` | Repo and folder `xmas-auction` | Fixed the typo |
| 2026-12-08 | One user (the auctioneer) and no auth; balances visible to all | **Two roles:** admin via a secret URL, players via name + 4-digit PIN; each player sees only their own balance | Requirements change from the user after batch 0. This was the biggest plan change: it added auth, sessions, lockout and a whole player screen. |
| 2026-12-08 | Starting balance locked after the first sale | Admin can reset at any time (clears all sales, after confirming) | Requirements change |
| 2026-12-08 | Admin adds players and sets their PINs | **Players join themselves** with their name and their own PIN. Joining closes at the first sale. | Requirements change. It moved "add player" from the admin screen to the player screen and changed batch 1 to "setup + join". |
| 2026-12-08 | Lambda **+ SnapStart**, API Gateway, CloudFront + S3 for the frontend; deploy in the last batch | **Lambda Function URL** (no API Gateway, no SnapStart) + DynamoDB; frontend on **GitHub Pages**; **live from batch 1** | The user pushed back: "hosted live, but it doesn't need the full nine yards." The plan was cut back (see "Claude kept over-engineering" below). |
| 2026-12-08 | 5 wrong PINs → player locked for 5 minutes, with counters stored in DynamoDB | **No lockout** | The user cut it: not needed for a party game. Another over-engineering example (below). |
| 2026-12-08 | Spec gate: the PR names a spec file that exists | **Traceability gate:** the named spec must be changed in the PR, and every `AC-NNN-n` criterion must be tagged in a test (with tests passing). Stale tags fail on every PR. | The user asked whether a gate can check that the spec matches the code. A script can't, fully, but it can prove each criterion has a passing test. |
| 2026-12-08 | Joining closes automatically at the first sale | Admin taps a **START** button; that closes joining. Sales are only allowed after START. Reset returns to the lobby. | Requirements change. An explicit START is clearer for everyone at the party than an invisible rule tied to the first sale. |
| 2026-12-08 | Branch protection = required status checks | Also **require PRs** | The spec step only runs on `pull_request`, so a direct push to `main` would have passed `spec-check` without a spec |

## Claude kept over-engineering

A recurring theme: **Claude Code kept trying to over-engineer a one-night family party app**, and the user had to rein it in.

- The first AWS plan had Lambda **with SnapStart**, **API Gateway**, **CloudFront + S3**, DynamoDB, **Testcontainers + DynamoDB Local**, and a separate deploy batch at the very end.
  For about 40 people bidding pretend money for one evening, that's the "full nine yards". The user said so, and it was cut to:
  GitHub Pages + one Lambda Function URL + one DynamoDB table.
- Earlier the AWS cost answer was a big comparison table of five hosting options and five database options, when the user had only asked "how much would it be?"
- Other plan items that were heavier than needed and got trimmed in the same pass:
  - a DynamoDB Local test suite (the real live deployment is now the integration check)
  - a separate "DynamoDB" batch and a separate "deploy" batch (both folded into batch 1)
  - a custom security-filter package (now a simple header check)
- **PIN lockout** (5 wrong PINs → locked for 5 minutes). Claude added it on its own and justified it with a security argument ("only 10,000 PINs"). That pulled in a database-backed counter, timing logic, a `Clock` for tests, and a new error code. The user cut it: "it's not needed for this party game." The worst case is a cousin peeking at someone's pretend balance.
- **Lesson for the post:** AI coding agents default to "production-grade" architecture. Say up front how small the thing is (users, nights, stakes) and **ask for the simplest thing that works**. Then push back when the plan grows anyway.

## Gotchas

- **First deploy (2026-12-08):** `sam build` + `sam deploy` of the Spring Boot Lambda took a few minutes; the package is 29 MB. The first request after idle took about **5 s** (cold start, no SnapStart), as the plan expected.
- **Pages deploy failed with "No artifacts named github-pages"** (twice in a row on 2026-12-08). Upload and deploy were in one job, and `deploy-pages` asked for the artifact about a second after the upload. Splitting into `build` and `deploy` jobs, as GitHub's own starter workflow does, fixed it.
- **Headless Chrome won't go narrower than 500 px**, so a 390 px "phone" screenshot is silently cropped. Not a layout bug.

- **GitHub Pages can't host a backend.** It's static only. If the frontend is on HTTPS (Pages, CloudFront), the API must be HTTPS too, or the browser blocks it as mixed content.
- **AWS cost comparison** (approx., us-east-1, Dec 2026):
  - Lightsail container ~$10/mo
  - RDS Postgres micro ~$15/mo
  - DynamoDB ~$0 (always-free tier)
  - Lambda ~$0 at this traffic
  - S3 + CloudFront < $1/mo
- **A required check that is skipped can still be "green".** The spec gate only runs on PRs, so branch protection must also require PRs, or a direct push slips through.
- **"Private balance" turns a tiny app into an auth project.** It needs player identity, sessions, PIN lockout, and an admin secret.
- **Hashing a 4-digit PIN gives little protection.** There are only 10,000 values to try. A lockout would be the real defence, but it was dropped as overkill for this game.
- *(Superseded: lockout removed.)* Lockout counters can't live in memory on Lambda. Several instances may serve requests, so they'd have to go in the database.
- **Jackson accepts `5.5` as an `int` by default** (it silently truncates). Whole-number-only bids need `ACCEPT_FLOAT_AS_INT` turned off.
- **Self-registration opens the door to name squatting.** Someone can join as "Grandma" first. The defences are "admin can remove" and "joining closes at the first sale".
- *(Superseded by the START button.)* A reset re-opens joining. Because joining was tied to "no sales yet" and a reset clears the sales, this fell out of the rules. With START, it's now explicit: reset → back to the lobby.
- **Implicit rules vs. explicit state.** "Joining closes at the first sale" was clever but invisible. A START button gives the app a visible state (`LOBBY` → `STARTED`) that everyone at the party understands.
- **Spring Boot on Lambda without SnapStart has slow cold starts** (several seconds for the first request after idle). That's accepted: during the party, 40 phones polling every 5 s keep it warm. The admin should open the page a minute before starting.
- **GitHub Pages has no SPA rewrites,** so deep links like `/admin/<token>` would 404. Use hash routes (`#/admin/<token>`). Bonus: the part after `#` is never sent to any server, so the admin token stays out of server logs.
- **A Lambda Function URL is public (auth type NONE)** and handles CORS itself. The allowed origin must be the GitHub Pages origin, and the allowed headers must include `X-Admin-Token` and `Authorization`.
- **SAM vs. CDK:** both compile to CloudFormation. For three resources (Lambda, Function URL, table), SAM's ~30 lines of YAML beat CDK's code plus a one-time `cdk bootstrap` step. CDK in Java was tempting ("even the infrastructure is Java"), but SAM stayed.
- **"A spec exists" is a weak gate.** An empty file, a spec with no criteria, or an old spec reused for new code all passed. Traceability IDs (`AC-001-2` in the spec, `// AC-001-2` in a test) close most of that for ~60 lines of bash. The rest (is the test *good*?) still needs a human.
- **Deleting code still needs a spec under this gate.** Removing the template's sample `Item` CRUD touched production code, so it got a tiny spec (000) whose criteria describe the *absence*: `/api/items` returns 404, no database starts, and the page makes no API calls.
  - *Follow-up:* the owner then removed the backend "it's gone" test (`TemplateSampleRemovedTest`) as unnecessary, so spec 000 now has only the frontend criterion. Writing tests for code that no longer exists is another small example of over-doing it.
- **Stale build output can fake a test result.** After deleting `data.sql`, the "no data.sql" test still failed: an old copy was sitting in `target/classes`. `./mvnw clean test` fixed it. CI always starts clean, so it wouldn't have been fooled. Locally, use `clean` after deleting resources.
- **S3 is a great static host but a bad database.** It has no transactions, and "subtract the bid" needs atomicity.

## Screenshots / demo

_(added in batch 8)_
