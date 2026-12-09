package com.xmasauction.repository;

import com.xmasauction.model.Game;
import com.xmasauction.model.Player;

import com.xmasauction.model.Sale;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

public interface AuctionRepository {
    Game getGame();

    void saveGame(Game game);

    /** All players, in the order they joined. */
    List<Player> findAllPlayers();

    void savePlayer(Player player);

    Optional<Player> findPlayer(String id);

    /**
     * Atomically takes {@code sale.amount()} off the player and stores the sale, but only if their
     * balance covers it. Returns the new balance, or empty if the balance was too low.
     */
    OptionalInt recordSale(Sale sale);

    List<Sale> findAllSales();
}
