package com.xmasauction.service;

import com.xmasauction.dto.Dtos.AdminGameView;
import com.xmasauction.dto.Dtos.BoardEntry;
import com.xmasauction.dto.Dtos.LoginResponse;
import com.xmasauction.dto.Dtos.MeView;
import com.xmasauction.dto.Dtos.GameView;
import com.xmasauction.dto.Dtos.JoinResponse;
import com.xmasauction.dto.Dtos.LastSale;
import com.xmasauction.dto.Dtos.PlayerView;
import com.xmasauction.dto.Dtos.SaleResponse;
import com.xmasauction.exception.ApiException;
import com.xmasauction.model.Game;
import com.xmasauction.model.GameState;
import com.xmasauction.model.Player;
import com.xmasauction.model.Sale;
import com.xmasauction.repository.AuctionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class AuctionService {
    public static final int MAX_PLAYERS = 40;
    private static final Pattern PIN = Pattern.compile("\\d{4}");

    private final AuctionRepository repo;
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();

    public AuctionService(AuctionRepository repo) {
        this.repo = repo;
    }

    /** Setting the balance (again) resets: everyone gets the new amount, sales are cleared, back to the lobby. */
    public synchronized GameView setStartingBalance(int amount) {
        if (amount < 1) throw badRequest("Starting balance must be a whole number of at least 1");
        for (Player p : repo.findAllPlayers()) {
            repo.savePlayer(new Player(p.id(), p.name(), p.pinHash(), amount, p.sessionToken(), p.joinedAt()));
        }
        for (Sale s : repo.findAllSales()) repo.deleteSale(s.id());
        Game game = new Game(amount, GameState.LOBBY);
        repo.saveGame(game);
        return new GameView(game.state(), game.startingBalance());
    }

    public GameView publicGame() {
        Game game = repo.getGame();
        return new GameView(game.state(), game.startingBalance());
    }

    public AdminGameView adminGame() {
        Game game = repo.getGame();
        List<PlayerView> players = repo.findAllPlayers().stream()
                .map(p -> new PlayerView(p.id(), p.name(), p.balance(), p.out()))
                .toList();
        LastSale last = latestSale().flatMap(s -> players.stream()
                        .filter(p -> p.id().equals(s.playerId()))
                        .findFirst()
                        .map(p -> new LastSale(s.id(), s.playerId(), p.name(), s.amount())))
                .orElse(null);
        return new AdminGameView(game.state(), game.startingBalance(), players, last);
    }

    public synchronized JoinResponse join(String rawName, String pin) {
        String name = cleanName(rawName);
        checkPin(pin);

        Game game = repo.getGame();
        if (game.startingBalance() == null || game.state() != GameState.LOBBY) {
            throw new ApiException(HttpStatus.CONFLICT, "Joining is closed");
        }
        List<Player> players = repo.findAllPlayers();
        if (players.size() >= MAX_PLAYERS) throw new ApiException(HttpStatus.CONFLICT, "Auction is full");
        checkNameFree(name, null, players);

        Player player = new Player(UUID.randomUUID().toString(), name, bcrypt.encode(pin),
                game.startingBalance(), UUID.randomUUID().toString(), System.currentTimeMillis());
        repo.savePlayer(player);
        return new JoinResponse(player.id(), player.name(), player.balance(), player.sessionToken());
    }

    /** Closes joining and allows sales. Starting again is a no-op. */
    public synchronized GameView start() {
        Game game = repo.getGame();
        if (game.startingBalance() == null) throw conflict("Set a starting balance first");
        if (game.state() == GameState.LOBBY) {
            if (repo.findAllPlayers().isEmpty()) throw conflict("No players have joined yet");
            game = new Game(game.startingBalance(), GameState.STARTED);
            repo.saveGame(game);
        }
        return new GameView(game.state(), game.startingBalance());
    }

    /** Not synchronized: the repository's conditional write is what stops two sales overdrawing a player. */
    public SaleResponse recordSale(String playerId, int amount) {
        if (amount < 1) throw badRequest("Amount must be a whole number of at least 1");
        if (repo.getGame().state() != GameState.STARTED) throw conflict("Game hasn't started");
        Player player = repo.findPlayer(playerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No such player"));

        // Always later than the previous sale, so "undo last sale" can't mix up two sales in the same millisecond.
        long createdAt = Math.max(System.currentTimeMillis(), latestSale().map(s -> s.createdAt() + 1).orElse(0L));
        Sale sale = new Sale(UUID.randomUUID().toString(), playerId, amount, createdAt);
        OptionalInt after = repo.recordSale(sale);
        if (after.isEmpty()) {
            int balance = repo.findPlayer(playerId).map(Player::balance).orElse(player.balance());
            throw conflict(player.name() + " only has $" + balance);
        }
        return new SaleResponse(sale.id(), playerId, amount, after.getAsInt());
    }

    /** Same answer for a wrong PIN and an unknown name. Returns the player's existing session token. */
    public LoginResponse login(String name, String pin) {
        String key = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        Player player = repo.findAllPlayers().stream()
                .filter(p -> p.name().toLowerCase(Locale.ROOT).equals(key))
                .findFirst()
                .filter(p -> pin != null && bcrypt.matches(pin, p.pinHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Name or PIN is wrong"));
        return new LoginResponse(player.sessionToken(), player.name(), player.balance());
    }

    public MeView me(String sessionToken) {
        Player player = playerFor(sessionToken, repo.findAllPlayers());
        long giftsWon = repo.findAllSales().stream().filter(s -> s.playerId().equals(player.id())).count();
        return new MeView(player.name(), player.balance(), repo.getGame().startingBalance(), (int) giftsWon);
    }

    /** Names and who's out, no balances. */
    public List<BoardEntry> board(String sessionToken) {
        List<Player> players = repo.findAllPlayers();
        playerFor(sessionToken, players);
        return players.stream().map(p -> new BoardEntry(p.name(), p.out())).toList();
    }

    private static Player playerFor(String sessionToken, List<Player> players) {
        return players.stream()
                .filter(p -> sessionToken != null && !sessionToken.isEmpty() && p.sessionToken().equals(sessionToken))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please log in again"));
    }

    public synchronized SaleResponse undoLastSale() {
        Sale sale = latestSale().orElseThrow(() -> conflict("No sales to undo"));
        int balance = repo.undoSale(sale).orElseThrow(() -> conflict("No sales to undo"));
        return new SaleResponse(sale.id(), sale.playerId(), sale.amount(), balance);
    }

    /** Same name rules as joining. */
    public synchronized PlayerView renamePlayer(String id, String rawName) {
        String name = cleanName(rawName);
        Player p = player(id);
        checkNameFree(name, id, repo.findAllPlayers());
        Player renamed = new Player(p.id(), name, p.pinHash(), p.balance(), p.sessionToken(), p.joinedAt());
        repo.savePlayer(renamed);
        return new PlayerView(renamed.id(), renamed.name(), renamed.balance(), renamed.out());
    }

    /** For a forgotten PIN. Phones already logged in stay logged in. */
    public synchronized void setPin(String id, String pin) {
        checkPin(pin);
        Player p = player(id);
        repo.savePlayer(new Player(p.id(), p.name(), bcrypt.encode(pin), p.balance(), p.sessionToken(), p.joinedAt()));
    }

    /** Deletes the player and their sales; their session token stops working. */
    public synchronized void removePlayer(String id) {
        player(id);
        for (Sale s : repo.findAllSales()) {
            if (s.playerId().equals(id)) repo.deleteSale(s.id());
        }
        repo.deletePlayer(id);
    }

    /** Deletes every player and sale; keeps the starting balance so joining is open straight away. */
    public synchronized GameView newAuction() {
        for (Sale s : repo.findAllSales()) repo.deleteSale(s.id());
        for (Player p : repo.findAllPlayers()) repo.deletePlayer(p.id());
        Game game = new Game(repo.getGame().startingBalance(), GameState.LOBBY);
        repo.saveGame(game);
        return new GameView(game.state(), game.startingBalance());
    }

    private Player player(String id) {
        return repo.findPlayer(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No such player"));
    }

    private static String cleanName(String rawName) {
        String name = rawName == null ? "" : rawName.trim();
        if (name.isEmpty() || name.length() > 40) throw badRequest("Name must be 1 to 40 characters");
        return name;
    }

    private static void checkPin(String pin) {
        if (pin == null || !PIN.matcher(pin).matches()) throw badRequest("PIN must be exactly 4 digits");
    }

    /** Unique ignoring case; {@code exceptId} lets a player keep their own name in a different case. */
    private static void checkNameFree(String name, String exceptId, List<Player> players) {
        String key = name.toLowerCase(Locale.ROOT);
        if (players.stream().anyMatch(p -> !p.id().equals(exceptId) && p.name().toLowerCase(Locale.ROOT).equals(key))) {
            throw new ApiException(HttpStatus.CONFLICT, "That name is taken");
        }
    }

    private Optional<Sale> latestSale() {
        return repo.findAllSales().stream().max(Comparator.comparingLong(Sale::createdAt));
    }

    private static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, message);
    }

    private static ApiException badRequest(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }
}
