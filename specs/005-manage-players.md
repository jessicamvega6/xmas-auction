# 005: Manage players

**Status:** Implemented
**Batch:** 5

## Why

Players join themselves, so the admin needs to fix typos, help someone who forgot their PIN, remove an
impostor, and clear everyone out for next year.

## Acceptance criteria

**API**
- **AC-005-1:** Given a player, when the admin sends `PATCH /api/admin/players/{id}` with `{"name": "Uncle Robert"}`, then it returns 200 and the new name shows everywhere (admin list, board, `/api/me`).
- **AC-005-2:** Given a rename, then the same rules as joining apply: trimmed, 1–40 characters (else 400), unique ignoring case (else 409 "That name is taken").
- **AC-005-3:** Given a player, when the admin sends `PUT /api/admin/players/{id}/pin` with `{"pin": "1234"}`, then it returns 204, the player can log in with 1234, and the old PIN no longer works.
- **AC-005-4:** Given a player with sales, when the admin calls `DELETE /api/admin/players/{id}`, then it returns 204, the player and their sales are gone, and their session token gets 401.
- **AC-005-5:** Given a player was removed, then undo (spec 004) skips their deleted sales and refunds the newest remaining one.
- **AC-005-6:** Given an unknown `{id}`, when the admin renames, sets a PIN or removes, then it returns 404.
- **AC-005-7:** Given players and sales, when the admin calls `POST /api/admin/new-auction`, then all players and sales are deleted, `state` is `LOBBY`, and the starting balance is kept so joining is open straight away.

**UI**
- **AC-005-8:** Given the manage-players screen, when the admin taps a name, then a panel opens under it with **Rename**, **Set PIN** and **Remove <name>**. Tapping another name closes the first.
- **AC-005-9:** Given the admin taps **Remove <name>** or **Start a new auction**, then a confirmation is shown first, and nothing is called if they cancel.

## API

| Method | Path | Body | Success | Errors |
|---|---|---|---|---|
| PATCH | `/api/admin/players/{id}` | `{name}` | 200 `{id, name, balance, out}` | 400, 401, 404, 409 |
| PUT | `/api/admin/players/{id}/pin` | `{pin}` | 204 | 400, 401, 404 |
| DELETE | `/api/admin/players/{id}` | | 204 | 401, 404 |
| POST | `/api/admin/new-auction` | | 200 `{state, startingBalance}` | 401 |

## UI (mobile-first)

Design: [06 Admin manage players](../docs/designs/06-admin-manage-players.png).

A list of players with balances (out players crossed off), each opening a cream panel. "Start a new auction"
sits in a dashed red box at the bottom, apart from the list.

## Out of scope / gaps

- Setting a new PIN doesn't log the player out of phones they are already on.
