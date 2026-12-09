package com.xmasauction.service;

import com.xmasauction.exception.ApiException;
import com.xmasauction.model.GameState;
import com.xmasauction.repository.InMemoryAuctionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Spec: specs/005-manage-players.md
class ManagePlayersTest {
    private AuctionService service;
    private String rob;
    private String robToken;
    private String may;

    @BeforeEach
    void setUp() {
        service = new AuctionService(new InMemoryAuctionRepository());
        service.setStartingBalance(100);
        var joined = service.join("Uncle Rob", "1111");
        rob = joined.id();
        robToken = joined.sessionToken();
        may = service.join("Aunt May", "2222").id();
    }

    // AC-005-1
    @Test
    void renameShowsEverywhere() {
        var renamed = service.renamePlayer(rob, "Uncle Robert");

        assertThat(renamed.name()).isEqualTo("Uncle Robert");
        assertThat(service.adminGame().players().get(0).name()).isEqualTo("Uncle Robert");
        assertThat(service.board(robToken).get(0).name()).isEqualTo("Uncle Robert");
        assertThat(service.me(robToken).name()).isEqualTo("Uncle Robert");
    }

    // AC-005-2
    @Test
    void renameFollowsTheJoinRules() {
        assertThat(service.renamePlayer(rob, "  Rob  ").name()).isEqualTo("Rob");
        assertThat(service.renamePlayer(rob, "ROB").name()).isEqualTo("ROB");
        assertStatus(() -> service.renamePlayer(rob, "   "), HttpStatus.BAD_REQUEST);
        assertStatus(() -> service.renamePlayer(rob, "x".repeat(41)), HttpStatus.BAD_REQUEST);
        assertThatThrownBy(() -> service.renamePlayer(rob, " aunt may")).isInstanceOf(ApiException.class)
                .hasMessage("That name is taken");
    }

    // AC-005-3
    @Test
    void newPinReplacesTheOldOne() {
        service.setPin(rob, "9876");

        assertThat(service.login("Uncle Rob", "9876").sessionToken()).isEqualTo(robToken);
        assertStatus(() -> service.login("Uncle Rob", "1111"), HttpStatus.UNAUTHORIZED);
        assertStatus(() -> service.setPin(rob, "12"), HttpStatus.BAD_REQUEST);
    }

    // AC-005-4
    @Test
    void removingAPlayerDeletesThemAndTheirSales() {
        service.start();
        service.recordSale(rob, 30);

        service.removePlayer(rob);

        assertThat(service.adminGame().players()).extracting("name").containsExactly("Aunt May");
        assertThat(service.adminGame().lastSale()).isNull();
        assertStatus(() -> service.me(robToken), HttpStatus.UNAUTHORIZED);
        assertStatus(service::undoLastSale, HttpStatus.CONFLICT);
    }

    // AC-005-5
    @Test
    void undoSkipsARemovedPlayersSales() {
        service.start();
        service.recordSale(may, 10);
        service.recordSale(rob, 20);

        service.removePlayer(rob);
        var undone = service.undoLastSale();

        assertThat(undone.playerId()).isEqualTo(may);
        assertThat(undone.balanceAfter()).isEqualTo(100);
    }

    // AC-005-6
    @Test
    void unknownPlayerIsNotFound() {
        assertStatus(() -> service.renamePlayer("nobody", "X"), HttpStatus.NOT_FOUND);
        assertStatus(() -> service.setPin("nobody", "1234"), HttpStatus.NOT_FOUND);
        assertStatus(() -> service.removePlayer("nobody"), HttpStatus.NOT_FOUND);
    }

    // AC-005-7
    @Test
    void newAuctionClearsEveryoneAndKeepsTheBalance() {
        service.start();
        service.recordSale(rob, 30);

        var game = service.newAuction();

        assertThat(game.state()).isEqualTo(GameState.LOBBY);
        assertThat(game.startingBalance()).isEqualTo(100);
        assertThat(service.adminGame().players()).isEmpty();
        assertThat(service.adminGame().lastSale()).isNull();
        assertThat(service.join("Uncle Rob", "5555").balance()).isEqualTo(100);
    }

    private static void assertStatus(Runnable call, HttpStatus status) {
        assertThatThrownBy(call::run).isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(status);
    }
}
