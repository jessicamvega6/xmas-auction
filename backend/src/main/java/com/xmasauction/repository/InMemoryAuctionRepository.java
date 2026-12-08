package com.xmasauction.repository;

import com.xmasauction.model.Game;
import com.xmasauction.model.Player;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Used for local runs and tests. Data is lost on restart. */
@Repository
@Profile("!dynamo")
public class InMemoryAuctionRepository implements AuctionRepository {
    private volatile Game game = Game.NEW;
    private final Map<String, Player> players = new ConcurrentHashMap<>();

    @Override
    public Game getGame() {
        return game;
    }

    @Override
    public void saveGame(Game game) {
        this.game = game;
    }

    @Override
    public List<Player> findAllPlayers() {
        return players.values().stream()
                .sorted(Comparator.comparingLong(Player::joinedAt).thenComparing(Player::id))
                .toList();
    }

    @Override
    public void savePlayer(Player player) {
        players.put(player.id(), player);
    }
}
