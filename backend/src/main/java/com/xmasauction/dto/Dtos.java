package com.xmasauction.dto;

import com.xmasauction.model.GameState;

import java.util.List;

public final class Dtos {
    private Dtos() {}

    public record GameView(GameState state, Integer startingBalance) {}

    public record PlayerView(String id, String name, int balance, boolean out) {}

    public record AdminGameView(GameState state, Integer startingBalance, List<PlayerView> players) {}

    public record SaleResponse(String saleId, String playerId, int amount, int balanceAfter) {}

    public record JoinResponse(String id, String name, int balance, String sessionToken) {}
}
