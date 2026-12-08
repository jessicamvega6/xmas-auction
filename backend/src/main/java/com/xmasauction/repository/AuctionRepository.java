package com.xmasauction.repository;

import com.xmasauction.model.Game;
import com.xmasauction.model.Player;

import java.util.List;

public interface AuctionRepository {
    Game getGame();

    void saveGame(Game game);

    /** All players, in the order they joined. */
    List<Player> findAllPlayers();

    void savePlayer(Player player);
}
