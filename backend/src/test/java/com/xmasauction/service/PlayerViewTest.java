package com.xmasauction.service;

import com.xmasauction.exception.ApiException;
import com.xmasauction.repository.InMemoryAuctionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Spec: specs/003-player-view.md
class PlayerViewTest {
    private AuctionService service;
    private String grandmaToken;
    private String robId;

    @BeforeEach
    void setUp() {
        service = new AuctionService(new InMemoryAuctionRepository());
        service.setStartingBalance(100);
        grandmaToken = service.join("Grandma", "4821").sessionToken();
        robId = service.join("Uncle Rob", "1111").id();
        service.join("Sam", "2222");
    }

    // AC-003-1
    @Test
    void loginIgnoresCaseAndSpacesInTheName() {
        var login = service.login(" grandma", "4821");

        assertThat(login.sessionToken()).isEqualTo(grandmaToken);
        assertThat(login.name()).isEqualTo("Grandma");
        assertThat(login.balance()).isEqualTo(100);
    }

    // AC-003-2
    @Test
    void wrongPinAndUnknownNameGiveTheSameAnswer() {
        assertUnauthorized(() -> service.login("Grandma", "0000"), "Name or PIN is wrong");
        assertUnauthorized(() -> service.login("Nobody", "4821"), "Name or PIN is wrong");
    }

    // AC-003-3
    @Test
    void meShowsBalanceStartAndGiftsWon() {
        String samId = service.adminGame().players().get(2).id();
        service.start();
        String robToken = service.login("Uncle Rob", "1111").sessionToken();
        service.recordSale(robId, 20);
        service.recordSale(robId, 25);
        service.recordSale(samId, 5);

        var me = service.me(robToken);

        assertThat(me.name()).isEqualTo("Uncle Rob");
        assertThat(me.balance()).isEqualTo(55);
        assertThat(me.startingBalance()).isEqualTo(100);
        assertThat(me.giftsWon()).isEqualTo(2);
    }

    // AC-003-4
    @Test
    void unknownOrMissingTokenIsUnauthorized() {
        for (String bad : new String[] {"nope", "", null}) {
            assertUnauthorized(() -> service.me(bad), null);
            assertUnauthorized(() -> service.board(bad), null);
        }
    }

    // AC-003-5
    @Test
    void boardListsNamesAndOutInJoinOrder() {
        service.start();
        service.recordSale(robId, 100);

        var board = service.board(grandmaToken);

        assertThat(board).extracting("name").containsExactly("Grandma", "Uncle Rob", "Sam");
        assertThat(board).extracting("out").containsExactly(false, true, false);
    }

    private static void assertUnauthorized(Runnable call, String message) {
        var thrown = assertThatThrownBy(call::run).isInstanceOf(ApiException.class);
        thrown.extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.UNAUTHORIZED);
        if (message != null) thrown.hasMessage(message);
    }
}
