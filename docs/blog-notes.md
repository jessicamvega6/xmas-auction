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
| 2026-12-08 | Branch protection = required status checks | Also **require PRs** | The spec step only runs on `pull_request`, so a direct push to `main` would have passed `spec-check` without a spec |

## Gotchas

- **GitHub Pages can't host a backend.** It's static only. If the frontend is on HTTPS (Pages, CloudFront), the API must be HTTPS too, or the browser blocks it as mixed content.
- **AWS cost comparison** (approx., us-east-1, Dec 2026):
  - Lightsail container ~$10/mo
  - RDS Postgres micro ~$15/mo
  - DynamoDB ~$0 (always-free tier)
  - Lambda ~$0 at this traffic
  - S3 + CloudFront < $1/mo
- **A required check that is skipped can still be "green".** The spec gate only runs on PRs, so branch protection must also require PRs, or a direct push slips through.
- **"Private balance" turns a tiny app into an auth project.** It needs player identity, sessions, PIN lockout, and an admin secret.
- **Hashing a 4-digit PIN gives little protection.** There are only 10,000 values to try. The rate limit/lockout is the real defence.
- **Lockout counters can't live in memory on Lambda.** Several instances may serve requests, so the counters go in the database.
- **Jackson accepts `5.5` as an `int` by default** (it silently truncates). Whole-number-only bids need `ACCEPT_FLOAT_AS_INT` turned off.
- **Self-registration opens the door to name squatting.** Someone can join as "Grandma" first. The defences are "admin can remove" and "joining closes at the first sale".
- **A reset re-opens joining.** Because joining is tied to "no sales yet" and a reset clears the sales, this falls out of the rules. It's worth spelling out so it isn't mistaken for a bug.
- **S3 is a great static host but a bad database.** It has no transactions, and "subtract the bid" needs atomicity.

## Screenshots / demo

_(added in batch 8)_
