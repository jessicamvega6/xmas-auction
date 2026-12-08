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

## Gotchas

- **GitHub Pages can't host a backend.** It's static only. If the frontend is on HTTPS (Pages, CloudFront), the API must be HTTPS too, or the browser blocks it as mixed content.
- **AWS cost comparison** (approx., us-east-1, Dec 2026):
  - Lightsail container ~$10/mo
  - RDS Postgres micro ~$15/mo
  - DynamoDB ~$0 (always-free tier)
  - Lambda ~$0 at this traffic
  - S3 + CloudFront < $1/mo
- **S3 is a great static host but a bad database.** It has no transactions, and "subtract the bid" needs atomicity.

## Screenshots / demo

_(added in batch 7)_
