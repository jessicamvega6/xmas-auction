# 003: Player login, live balance and board

**Status:** Implemented
**Batch:** 3

## Why

Players keep their phones out during the auction. They need to see their own balance change as they win
gifts, see who is out, and get back in if they close the page. Once in, they stay in: there is no log out.

## Acceptance criteria

**API**
- **AC-003-1:** Given Grandma joined with PIN 4821, when she posts `{"name": " grandma", "pin": "4821"}` to `/api/players/login`, then it returns 200 with a `sessionToken`, her `name` and `balance`.
- **AC-003-2:** Given a wrong PIN or a name nobody has, when someone logs in, then it returns 401 with the same message "Name or PIN is wrong" in both cases.
- **AC-003-3:** Given a valid session token in `Authorization: Bearer <token>`, when the player calls `GET /api/me`, then it returns their `name`, `balance`, `startingBalance` and `giftsWon` (number of sales they've won).
- **AC-003-4:** Given a missing or unknown session token, when someone calls `GET /api/me` or `GET /api/board`, then it returns 401.
- **AC-003-5:** Given a valid session, when the player calls `GET /api/board`, then it returns every player's `name` and `out`, in join order, and **no balances**.

**UI**
- **AC-003-6:** Given a session token is saved on the phone, when the player opens `#/me`, then they see "Hi, <name>", their balance in large type, "of $<start> · you've won N gifts", and the board.
- **AC-003-7:** Given `#/me` is open, then it calls `/api/me` and `/api/board` again every 5 seconds and updates without reloading the page.
- **AC-003-8:** Given the board, then players who are out are crossed off and marked OUT, and the player's own name is marked "(you)".
- **AC-003-9:** Given no saved token, or the API returns 401, when the player opens `#/me`, then they are sent to the login form (name + PIN).
- **AC-003-10:** Given a player is logged in on a phone, then the app has no **Log out** control, and the saved token stays until the admin removes the player or starts a new auction (the API then returns 401 and AC-003-9 applies).

## API

| Method | Path | Body | Success | Errors |
|---|---|---|---|---|
| POST | `/api/players/login` | `{name, pin}` | 200 `{sessionToken, name, balance}` | 400, 401 |
| GET | `/api/me` | | 200 `{name, balance, startingBalance, giftsWon}` | 401 |
| GET | `/api/board` | | 200 `[{name, out}]` | 401 |

## UI (mobile-first)

Design: [04 Player board](../docs/designs/04-player-board.png).

- **Header:** "Hi, <name>". No log out.
- **Balance card:** "YOUR BALANCE", the amount, "of $100 · you've won 2 gifts", and a small "Live · updates every few seconds".
- **Who's still bidding:** "N of M left", then the list.
- **Login (`#/login`, linked from the join page as "Already joined? Log in"):** name and one PIN field (as on the join page), **Log in**. Logging in on another phone gives the same session token as the first.

## Out of scope / gaps

- No limit on wrong PIN guesses (decided 2026-12-08, see PLAN).
- Polling, not push: a balance can be up to 5 seconds behind.
