package com.xmasauction.model;

public record Player(String id, String name, String pinHash, int balance, String sessionToken, long joinedAt) {
    public boolean out() {
        return balance == 0;
    }
}
