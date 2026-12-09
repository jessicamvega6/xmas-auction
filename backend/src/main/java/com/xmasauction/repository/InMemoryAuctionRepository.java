package com.xmasauction.repository;

import com.xmasauction.model.Game;
import com.xmasauction.model.Player;
import com.xmasauction.model.Sale;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.ConcurrentHashMap;

/** Used for local runs and tests. Data is lost on restart. */
@Repository
@Profile("!dynamo")
public class InMemoryAuctionRepository implements AuctionRepository {
    private volatile Game game = Game.NEW;
    private final Map<String, Player> players = new ConcurrentHashMap<>();
    private final List<Sale> sales = new ArrayList<>();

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

    @Override
    public Optional<Player> findPlayer(String id) {
        return Optional.ofNullable(players.get(id));
    }

    @Override
    public synchronized OptionalInt recordSale(Sale sale) {
        Player p = players.get(sale.playerId());
        if (p == null || p.balance() < sale.amount()) return OptionalInt.empty();
        Player after = new Player(p.id(), p.name(), p.pinHash(), p.balance() - sale.amount(), p.sessionToken(), p.joinedAt());
        players.put(p.id(), after);
        sales.add(sale);
        return OptionalInt.of(after.balance());
    }

    @Override
    public synchronized List<Sale> findAllSales() {
        return List.copyOf(sales);
    }

    @Override
    public synchronized OptionalInt undoSale(Sale sale) {
        Player p = players.get(sale.playerId());
        if (p == null || !sales.remove(sale)) return OptionalInt.empty();
        Player after = new Player(p.id(), p.name(), p.pinHash(), p.balance() + sale.amount(), p.sessionToken(), p.joinedAt());
        players.put(p.id(), after);
        return OptionalInt.of(after.balance());
    }

    @Override
    public synchronized void deleteSale(String id) {
        sales.removeIf(s -> s.id().equals(id));
    }

    @Override
    public void deletePlayer(String id) {
        players.remove(id);
    }
}
