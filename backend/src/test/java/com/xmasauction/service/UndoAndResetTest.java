package com.xmasauction.service;

import com.xmasauction.exception.ApiException;
import com.xmasauction.model.GameState;
import com.xmasauction.repository.InMemoryAuctionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Spec: specs/004-undo-and-reset.md
class UndoAndResetTest {
    private AuctionService service;
    private String may;
    private String rob;

    @BeforeEach
    void setUp() {
        service = new AuctionService(new InMemoryAuctionRepository());
        service.setStartingBalance(100);
        may = service.join("Aunt May", "1111").id();
        rob = service.join("Uncle Rob", "2222").id();
        service.start();
    }

    // AC-004-1
    @Test
    void undoRefundsTheMostRecentSale() {
        service.recordSale(rob, 10);
        var sale = service.recordSale(may, 40);

        var undone = service.undoLastSale();

        assertThat(undone.saleId()).isEqualTo(sale.saleId());
        assertThat(undone.playerId()).isEqualTo(may);
        assertThat(undone.amount()).isEqualTo(40);
        assertThat(undone.balanceAfter()).isEqualTo(100);
        assertThat(balanceOf(may)).isEqualTo(100);
        assertThat(service.adminGame().lastSale().playerId()).isEqualTo(rob);
    }

    // AC-004-2
    @Test
    void undoGoesNewestFirstUntilNoneAreLeft() {
        service.recordSale(rob, 10);
        service.recordSale(may, 20);
        service.recordSale(rob, 30);

        assertThat(service.undoLastSale().amount()).isEqualTo(30);
        assertThat(service.undoLastSale().amount()).isEqualTo(20);
        assertThat(service.undoLastSale().amount()).isEqualTo(10);
        assertThatThrownBy(service::undoLastSale).isInstanceOf(ApiException.class).hasMessage("No sales to undo")
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(balanceOf(rob)).isEqualTo(100);
    }

    // AC-004-3
    @Test
    void undoingTheSaleThatTookSomeoneToZeroBringsThemBack() {
        service.recordSale(rob, 100);
        assertThat(service.adminGame().players().get(1).out()).isTrue();

        service.undoLastSale();

        assertThat(service.adminGame().players().get(1).out()).isFalse();
    }

    // AC-004-4
    @Test
    void adminGameShowsTheLastSale() {
        assertThat(service.adminGame().lastSale()).isNull();
        var sale = service.recordSale(may, 40);

        var last = service.adminGame().lastSale();

        assertThat(last.saleId()).isEqualTo(sale.saleId());
        assertThat(last.playerId()).isEqualTo(may);
        assertThat(last.name()).isEqualTo("Aunt May");
        assertThat(last.amount()).isEqualTo(40);
    }

    // AC-004-5
    @Test
    void settingTheBalanceAgainResetsEveryone() {
        service.recordSale(may, 40);
        service.recordSale(rob, 100);

        var game = service.setStartingBalance(150);

        assertThat(game.state()).isEqualTo(GameState.LOBBY);
        assertThat(game.startingBalance()).isEqualTo(150);
        assertThat(service.adminGame().players()).extracting("balance").containsOnly(150);
        assertThat(service.adminGame().players()).extracting("out").containsOnly(false);
        assertThat(service.adminGame().lastSale()).isNull();
    }

    // AC-004-6
    @Test
    void joiningReopensAfterAReset() {
        service.setStartingBalance(150);

        assertThat(service.join("Late", "3333").balance()).isEqualTo(150);
    }

    private int balanceOf(String id) {
        return service.adminGame().players().stream().filter(p -> p.id().equals(id)).findFirst().orElseThrow().balance();
    }
}
