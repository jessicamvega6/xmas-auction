# 002: START the auction and record sales

**Status:** Implemented
**Batch:** 2

## Why

When everyone is in, the admin taps START so no one can join late. Then, for each gift, the admin records
who won and for how much, and the winner's balance drops by that amount.

## Acceptance criteria

**START**
- **AC-002-1:** Given a starting balance and at least 1 player in `LOBBY`, when the admin calls `POST /api/admin/start`, then it returns 200 and `state` is `STARTED`.
- **AC-002-2:** Given no starting balance is set, when the admin calls START, then it returns 409 "Set a starting balance first".
- **AC-002-3:** Given a starting balance and no players, when the admin calls START, then it returns 409 "No players have joined yet".
- **AC-002-4:** Given the game is `STARTED`, when someone tries to join, then it returns 409 "Joining is closed".
- **AC-002-5:** Given the game is already `STARTED`, when the admin calls START again, then it returns 200 and nothing changes.

**Sales**
- **AC-002-6:** Given the game is `STARTED` and Uncle Rob has $80, when the admin posts `{"playerId": <Rob>, "amount": 25}` to `/api/admin/sales`, then it returns 201 with `balanceAfter` 55 and Rob's balance is 55.
- **AC-002-7:** Given a sale request, when `amount` is not a whole number ≥ 1 (`0`, `5.5`, `"5"`, `null`, missing), then it returns 400 and no balance changes.
- **AC-002-8:** Given Rob has $55, when the admin records a sale of 60 for him, then it returns 409 "Uncle Rob only has $55" and his balance stays 55.
- **AC-002-9:** Given the game is in `LOBBY`, when the admin records a sale, then it returns 409 "Game hasn't started".
- **AC-002-10:** Given an unknown `playerId`, when the admin records a sale, then it returns 404.
- **AC-002-11:** Given a sale takes a player to $0, then `GET /api/admin/game` shows them with `out: true`.
- **AC-002-12:** Given a player has $30, when two sales of $20 for them arrive at the same time, then exactly one succeeds and their balance is $10.

**UI**
- **AC-002-13:** Given the admin is in `LOBBY`, when they tap **START** and confirm, then START is called and the admin page switches to the record-sale screen. If they cancel, nothing is called.
- **AC-002-14:** Given the record-sale screen, then players who are out are crossed off and can't be picked.
- **AC-002-15:** Given the admin picks a winner and types an amount, then the screen previews the winner's balance before and after, and **Record sale** is disabled while the amount is not a whole number between 1 and the winner's balance.
- **AC-002-16:** Given the admin taps **Record sale** and it succeeds, then the player chips show the new balance and the amount field clears. If it fails, the API's message is shown.

## API

| Method | Path | Body | Success | Errors |
|---|---|---|---|---|
| POST | `/api/admin/start` | | 200 `{state}` | 401, 409 |
| POST | `/api/admin/sales` | `{playerId, amount}` | 201 `{saleId, playerId, amount, balanceAfter}` | 400, 401, 404, 409 |

## UI (mobile-first)

Designs: [02 Admin START](../docs/designs/02-admin-start.png), [05 Admin record sale](../docs/designs/05-admin-record-sale.png).

- **START:** a big round START button with the starting balance and the names of everyone who has joined. A confirmation ("Start now? Joining closes for everyone.") comes before the call.
- **Record a sale:** step 1, a two-column grid of player chips with balances (out players dashed and crossed off); step 2, the bid in a `$` field; a before → after preview; **Record sale −$N**.

## Out of scope / gaps

- **Undo last sale** (shown on the design) is spec 004.
- The DynamoDB repository makes AC-002-12 hold with a conditional write (`balance >= amount`). The tagged test runs against the in-memory repository; the Dynamo version is covered by the live smoke check.
