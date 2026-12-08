package com.xmasauction.model;

/** The single auction. {@code startingBalance} is null until the admin sets it. */
public record Game(Integer startingBalance, GameState state) {
    public static final Game NEW = new Game(null, GameState.LOBBY);
}
