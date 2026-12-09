package com.xmasauction.dto;

import com.xmasauction.model.GameState;

import java.util.List;

public final class Dtos {
    private Dtos() {}

    public record GameView(GameState state, Integer startingBalance) {}

    public record PlayerView(String id, String name, int balance, boolean out) {}

    public record LastSale(String saleId, String playerId, String name, int amount) {}

    public record AdminGameView(GameState state, Integer startingBalance, List<PlayerView> players, LastSale lastSale) {}

    public record SaleResponse(String saleId, String playerId, int amount, int balanceAfter) {}

    public record LoginResponse(String sessionToken, String name, int balance) {}

    public record MeView(String name, int balance, Integer startingBalance, int giftsWon) {}

    public record BoardEntry(String name, boolean out) {}

    public record JoinResponse(String id, String name, int balance, String sessionToken) {}
}
