# 000: Remove the template's sample `Item` code

**Status:** Implemented
**Batch:** cleanup before batch 1

## Why

The project was scaffolded from a Spring Boot + React template that ships a sample `Item` CRUD
(entity, repository, controller, seed data, React list/edit UI). None of it is part of the auction,
and it pulls in JPA + H2, which the plan replaced with DynamoDB. Removing it now keeps batch 1 focused.

## Acceptance criteria

- **AC-000-1:** Given the backend is running, when anything calls `/api/items`, then it gets **404** (the sample API is gone).
- **AC-000-2:** Given the backend starts, then it starts **without a database** (no JPA, no H2, no `data.sql`).
- **AC-000-3:** Given a phone opens the app, then it shows the **"Xmas Auction"** title and **makes no API calls** (the item list UI is gone; batch 1 adds the real screens).

## API

| Method | Path | Body | Success | Errors |
|---|---|---|---|---|
| any | `/api/items[/{id}]` | | — | 404 (removed) |

## UI (mobile-first)

A placeholder page with the title "Xmas Auction" and the line "Getting ready…". Batch 1 replaces it.

## Out of scope / gaps

- The placeholder page is not a feature. Batch 1 (`001-setup-and-join`) adds the real admin and player screens.
