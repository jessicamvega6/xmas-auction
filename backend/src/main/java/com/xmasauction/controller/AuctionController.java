package com.xmasauction.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.xmasauction.dto.Dtos.AdminGameView;
import com.xmasauction.dto.Dtos.GameView;
import com.xmasauction.dto.Dtos.JoinResponse;
import com.xmasauction.dto.Dtos.SaleResponse;
import com.xmasauction.exception.ApiException;
import com.xmasauction.service.AuctionService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * Bodies are read as raw JSON so that only real whole numbers and real strings are accepted
 * ("100" and 5.5 are not a starting balance; 4821 is not a PIN).
 */
@RestController
@RequestMapping("/api")
public class AuctionController {
    private final AuctionService service;

    public AuctionController(AuctionService service) {
        this.service = service;
    }

    @PutMapping("/admin/settings")
    public GameView setSettings(@RequestBody JsonNode body) {
        JsonNode amount = body.get("startingBalance");
        if (amount == null || !amount.isInt() || amount.intValue() < 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Starting balance must be a whole number of at least 1");
        }
        return service.setStartingBalance(amount.intValue());
    }

    @GetMapping("/admin/game")
    public AdminGameView adminGame() {
        return service.adminGame();
    }

    @PostMapping("/admin/start")
    public GameView start() {
        return service.start();
    }

    @PostMapping("/admin/sales")
    @ResponseStatus(HttpStatus.CREATED)
    public SaleResponse recordSale(@RequestBody JsonNode body) {
        String playerId = text(body, "playerId");
        if (playerId == null) throw new ApiException(HttpStatus.BAD_REQUEST, "playerId is required");
        JsonNode amount = body.get("amount");
        if (amount == null || !amount.isInt() || amount.intValue() < 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Amount must be a whole number of at least 1");
        }
        return service.recordSale(playerId, amount.intValue());
    }

    @GetMapping("/game")
    public GameView game() {
        return service.publicGame();
    }

    @PostMapping("/players")
    @ResponseStatus(HttpStatus.CREATED)
    public JoinResponse join(@RequestBody JsonNode body) {
        return service.join(text(body, "name"), text(body, "pin"));
    }

    private static String text(JsonNode body, String field) {
        JsonNode node = body.get(field);
        return node != null && node.isTextual() ? node.textValue() : null;
    }
}
