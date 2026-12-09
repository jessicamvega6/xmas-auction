# 004: Undo the last sale and reset balances

**Status:** Implemented
**Batch:** 4

## Why

The admin will mis-tap at a family party. They need to take back the last sale, and to reset everyone if
they set the wrong starting amount.

## Acceptance criteria

**Undo**
- **AC-004-1:** Given Aunt May won a gift for $40 in the most recent sale, when the admin calls `POST /api/admin/sales/undo`, then it returns 200 with that sale, her balance goes up by 40, and the sale is gone.
- **AC-004-2:** Given three sales, when the admin undoes three times, then they are refunded newest first, and a fourth undo returns 409 "No sales to undo".
- **AC-004-3:** Given a sale took a player to $0, when it is undone, then they are no longer `out`.
- **AC-004-4:** Given sales exist, when the admin calls `GET /api/admin/game`, then it includes `lastSale` (`{saleId, playerId, name, amount}`), or `null` when there are none.

**Reset**
- **AC-004-5:** Given players and sales exist and the game is `STARTED`, when the admin sets the starting balance to 150, then every player has 150, all sales are deleted and `state` is `LOBBY`.
- **AC-004-6:** Given a reset has put the game back in `LOBBY`, when someone new tries to join, then they can (joining re-opens).

**UI**
- **AC-004-7:** Given a last sale exists, then the record-sale screen shows **Undo last sale · <name>, $<amount>**. Tapping it undoes after a confirmation and refreshes the chips. With no sales the button is hidden.
- **AC-004-8:** Given players have joined, when the admin taps **Set balance**, then a confirmation says everyone goes back to the new amount, all sales are cleared and joining re-opens. Cancel changes nothing.

## API

| Method | Path | Body | Success | Errors |
|---|---|---|---|---|
| POST | `/api/admin/sales/undo` | | 200 `{saleId, playerId, amount, balanceAfter}` | 401, 409 |
| PUT | `/api/admin/settings` | `{startingBalance}` | 200 `{startingBalance, state}` (now also resets) | 400, 401 |
| GET | `/api/admin/game` | | adds `lastSale` | 401 |

## UI (mobile-first)

Designs: [05 Admin record sale](../docs/designs/05-admin-record-sale.png) (undo button), [01 Admin setup](../docs/designs/01-admin-setup.png) (reset note under **Set balance**).

## Out of scope / gaps

- No "redo". A wrongly undone sale is recorded again.
