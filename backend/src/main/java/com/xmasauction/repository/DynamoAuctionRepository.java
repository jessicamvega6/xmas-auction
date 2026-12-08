package com.xmasauction.repository;

import com.xmasauction.model.Game;
import com.xmasauction.model.GameState;
import com.xmasauction.model.Player;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One table, partition key {@code pk}: the game is item {@code GAME}, each player is {@code PLAYER#<id>}.
 * At ≤ 40 players a scan is fine.
 */
@Repository
@Profile("dynamo")
public class DynamoAuctionRepository implements AuctionRepository {
    private static final String GAME_KEY = "GAME";
    private static final String PLAYER_PREFIX = "PLAYER#";

    private final DynamoDbClient dynamo;
    private final String table;

    public DynamoAuctionRepository(DynamoDbClient dynamo, @Value("${auction.table}") String table) {
        this.dynamo = dynamo;
        this.table = table;
    }

    @Override
    public Game getGame() {
        Map<String, AttributeValue> item = dynamo.getItem(r -> r.tableName(table).key(key(GAME_KEY)).consistentRead(true)).item();
        if (item == null || item.isEmpty()) return Game.NEW;
        Integer balance = item.containsKey("startingBalance") ? Integer.valueOf(item.get("startingBalance").n()) : null;
        return new Game(balance, GameState.valueOf(item.get("state").s()));
    }

    @Override
    public void saveGame(Game game) {
        Map<String, AttributeValue> item = new HashMap<>(key(GAME_KEY));
        item.put("state", s(game.state().name()));
        if (game.startingBalance() != null) item.put("startingBalance", n(game.startingBalance()));
        dynamo.putItem(r -> r.tableName(table).item(item));
    }

    @Override
    public List<Player> findAllPlayers() {
        return dynamo.scanPaginator(ScanRequest.builder().tableName(table).consistentRead(true).build())
                .items().stream()
                .filter(i -> i.get("pk").s().startsWith(PLAYER_PREFIX))
                .map(i -> new Player(
                        i.get("pk").s().substring(PLAYER_PREFIX.length()),
                        i.get("name").s(),
                        i.get("pinHash").s(),
                        Integer.parseInt(i.get("balance").n()),
                        i.get("sessionToken").s(),
                        Long.parseLong(i.get("joinedAt").n())))
                .sorted(Comparator.comparingLong(Player::joinedAt).thenComparing(Player::id))
                .toList();
    }

    @Override
    public void savePlayer(Player p) {
        Map<String, AttributeValue> item = new HashMap<>(key(PLAYER_PREFIX + p.id()));
        item.put("name", s(p.name()));
        item.put("pinHash", s(p.pinHash()));
        item.put("balance", n(p.balance()));
        item.put("sessionToken", s(p.sessionToken()));
        item.put("joinedAt", n(p.joinedAt()));
        dynamo.putItem(r -> r.tableName(table).item(item));
    }

    private static Map<String, AttributeValue> key(String pk) {
        return Map.of("pk", s(pk));
    }

    private static AttributeValue s(String v) {
        return AttributeValue.fromS(v);
    }

    private static AttributeValue n(long v) {
        return AttributeValue.fromN(Long.toString(v));
    }
}
