# 000: Remove the template's sample `Item` code

**Status:** Implemented
**Batch:** cleanup before batch 1

## Why

The project was scaffolded from a Spring Boot + React template that ships a sample `Item` CRUD
(entity, repository, controller, seed data, React list/edit UI). None of it is part of the auction,
and it pulls in JPA + H2, which the plan replaced with DynamoDB. Removing it now keeps batch 1 focused.

## Acceptance criteria

- **AC-000-3:** Given a phone opens the app, then it shows the **"Xmas Auction"** title and **makes no API calls** (the item list UI is gone; batch 1 adds the real screens).
  *Superseded by [spec 001](001-setup-and-join.md): the real screens call the API, and the title is "Christmas Auction" (AC-001-16). Its test was removed.*

## Backend

The `item/` package, `data.sql`, H2 settings and the JPA + H2 dependencies are deleted. There are no backend
criteria: a test proving deleted code is gone wasn't worth keeping (owner's call, 2026-12-08).

## UI (mobile-first)

A placeholder page with the title "Xmas Auction" and the line "Getting ready…". Batch 1 replaces it.

## Out of scope / gaps

- The placeholder page is not a feature. Batch 1 (`001-setup-and-join`) adds the real admin and player screens.
