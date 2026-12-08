# 001: Set the starting balance and let players join

**Status:** Implemented (deploy pending)
**Batch:** 1

## Why

Before the auction the admin sets how much pretend money everyone starts with, and family members
join on their own phones with a name and a PIN. This is the first slice that goes live.

## Acceptance criteria

<!-- IDs are AC-<this spec's number>-n. Tag each test with the IDs it checks: // AC-NNN-n -->

**Admin**
- **AC-001-1:** Given no starting balance is set, when the admin sends `PUT /api/admin/settings` with `{"startingBalance": 100}` and the right token, then it returns 200 with `startingBalance` 100 and `state` `LOBBY`.
- **AC-001-2:** Given any request, when `startingBalance` is not a whole number ≥ 1 (`0`, `-5`, `5.5`, `"100"`, `null`, missing), then it returns 400 and nothing is saved.
- **AC-001-3:** Given a request to any `/api/admin/**` path, when the `X-Admin-Token` header is missing or wrong, then it returns 401 and nothing changes.
- **AC-001-4:** Given players have joined, when the admin calls `GET /api/admin/game`, then it returns `state`, `startingBalance` and every player's `id`, `name`, `balance` and `out`, in the order they joined.

**Join**
- **AC-001-5:** Given a starting balance of 100 and the game in `LOBBY`, when a player posts `{"name": "Grandma", "pin": "4821"}` to `/api/players`, then it returns 201 with their `id`, `name`, `balance` 100 and a `sessionToken`.
- **AC-001-6:** Given a join request, then the name is trimmed, and a name that is empty or longer than 40 characters after trimming returns 400.
- **AC-001-7:** Given a join request, when `pin` is not a string of exactly 4 digits (`"123"`, `"12a4"`, `"12345"`, the number `4821`), then it returns 400.
- **AC-001-8:** Given "Grandma" has joined, when someone joins as `"  grandma "`, then it returns 409 "That name is taken".
- **AC-001-9:** Given no starting balance is set, when someone tries to join, then it returns 409 "Joining is closed".
- **AC-001-10:** Given 40 players have joined, when someone else tries to join, then it returns 409 "Auction is full".
- **AC-001-11:** Given a player has joined, then the stored PIN is a BCrypt hash that matches their PIN and is not the PIN itself.
- **AC-001-12:** Given anyone, when they call `GET /api/game`, then it returns `state` and `startingBalance` (`null` if not set) and no player data.

**UI**
- **AC-001-13:** Given the admin opens `#/admin/<token>`, when they enter 100 and tap **Set balance**, then the API is called with that token and the page shows the starting balance and the player list with "N of 40 joined".
- **AC-001-14:** Given a phone opens `#/`, when the player enters a name and a 4-digit PIN and taps **Join the auction**, then the session token is saved on the phone and the app goes to `#/me`, which shows their name and balance.
- **AC-001-15:** Given the join API returns an error, then the join page shows its message under the form and keeps what the player typed.
- **AC-001-16:** Given any page of the app, then the header title reads **"Christmas Auction"**. This replaces the "Xmas Auction" title checked by AC-000-3, whose test is updated to match.

## API

| Method | Path | Body | Success | Errors |
|---|---|---|---|---|
| PUT | `/api/admin/settings` | `{startingBalance}` | 200 `{startingBalance, state}` | 400, 401 |
| GET | `/api/admin/game` | | 200 `{state, startingBalance, players: [{id, name, balance, out}]}` | 401 |
| GET | `/api/game` | | 200 `{state, startingBalance}` | |
| POST | `/api/players` | `{name, pin}` | 201 `{id, name, balance, sessionToken}` | 400, 409 |

Errors return `{"message": "..."}`. Admin calls send `X-Admin-Token`.

## UI (mobile-first)

Designs: [01 Admin setup](../docs/designs/01-admin-setup.png), [03 Player join](../docs/designs/03-player-join.png).

- **Admin (`#/admin/<token>`):** the starting balance in a `$` field with **Set balance**, a "Lobby · joining is open" status, and the list of players with their balances.
- **Join (`#/`):** "Everyone starts with $N of pretend money", a name field, one PIN field (digits only, max 4; simpler on phones than the four boxes in the design) and **Join the auction**. Before a balance is set it says joining hasn't opened yet.
- **Me (`#/me`):** for this batch, just the player's name and balance. Spec 003 builds the full board.

## Live check

Not testable by a tagged test, so checked by hand on real phones after the first deploy (SAM backend, Pages frontend):
the admin sets $100, a player joins on their own phone and sees $100, and the admin page lists them.

## Out of scope / gaps

- Changing the starting balance after players have joined (the reset) is spec 004. Until then a second `PUT` only changes the number for players who join later.
- Logging back in after closing the page is spec 003.
- On Lambda, two joins at the same instant could both pass the name-taken or 40-player check. Rare at a family party; the admin can remove a duplicate (spec 005).
- Session tokens never expire. They are random and only unlock one player's pretend balance.
