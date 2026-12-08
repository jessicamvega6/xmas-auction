package com.xmasauction.service;

import com.xmasauction.dto.Dtos.JoinResponse;
import com.xmasauction.exception.ApiException;
import com.xmasauction.model.GameState;
import com.xmasauction.model.Player;
import com.xmasauction.repository.InMemoryAuctionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Spec: specs/001-setup-and-join.md
class AuctionServiceTest {
    private InMemoryAuctionRepository repo;
    private AuctionService service;

    @BeforeEach
    void setUp() {
        repo = new InMemoryAuctionRepository();
        service = new AuctionService(repo);
    }

    // AC-001-1
    @Test
    void setsTheStartingBalanceInTheLobby() {
        var game = service.setStartingBalance(100);

        assertThat(game.startingBalance()).isEqualTo(100);
        assertThat(game.state()).isEqualTo(GameState.LOBBY);
    }

    // AC-001-5
    @Test
    void joiningGivesTheStartingBalanceAndASessionToken() {
        service.setStartingBalance(100);

        JoinResponse joined = service.join("Grandma", "4821");

        assertThat(joined.name()).isEqualTo("Grandma");
        assertThat(joined.balance()).isEqualTo(100);
        assertThat(joined.id()).isNotBlank();
        assertThat(joined.sessionToken()).isNotBlank();
    }

    // AC-001-6
    @Test
    void namesAreTrimmedAndMustBe1To40Characters() {
        service.setStartingBalance(100);

        assertThat(service.join("  Leo  ", "1111").name()).isEqualTo("Leo");
        assertStatus(() -> service.join("   ", "1111"), HttpStatus.BAD_REQUEST);
        assertStatus(() -> service.join("x".repeat(41), "1111"), HttpStatus.BAD_REQUEST);
        assertThat(service.join("y".repeat(40), "1111").name()).hasSize(40);
    }

    // AC-001-7
    @Test
    void pinMustBeExactlyFourDigits() {
        service.setStartingBalance(100);

        for (String bad : new String[] {"123", "12a4", "12345", "", null}) {
            assertStatus(() -> service.join("Sam", bad), HttpStatus.BAD_REQUEST);
        }
    }

    // AC-001-8
    @Test
    void namesAreUniqueIgnoringCaseAndSpaces() {
        service.setStartingBalance(100);
        service.join("Grandma", "4821");

        assertThatThrownBy(() -> service.join("  grandma ", "1234"))
                .isInstanceOf(ApiException.class)
                .hasMessage("That name is taken")
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.CONFLICT);
    }

    // AC-001-9
    @Test
    void joiningIsClosedUntilAStartingBalanceIsSet() {
        assertThatThrownBy(() -> service.join("Grandma", "4821"))
                .isInstanceOf(ApiException.class)
                .hasMessage("Joining is closed");
    }

    // AC-001-10
    @Test
    void theFortyFirstPlayerIsTurnedAway() {
        service.setStartingBalance(100);
        for (int i = 0; i < AuctionService.MAX_PLAYERS; i++) {
            repo.savePlayer(new Player("id" + i, "Player " + i, "hash", 100, "t" + i, i));
        }

        assertThatThrownBy(() -> service.join("Late", "1234"))
                .isInstanceOf(ApiException.class)
                .hasMessage("Auction is full")
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.CONFLICT);
    }

    // AC-001-11
    @Test
    void pinIsStoredAsABcryptHash() {
        service.setStartingBalance(100);
        service.join("Grandma", "4821");

        String stored = repo.findAllPlayers().get(0).pinHash();
        assertThat(stored).isNotEqualTo("4821").startsWith("$2");
        assertThat(new BCryptPasswordEncoder().matches("4821", stored)).isTrue();
    }

    // AC-001-4
    @Test
    void adminSeesEveryPlayerInJoinOrder() {
        service.setStartingBalance(100);
        service.join("Grandma", "1111");
        service.join("Uncle Rob", "2222");

        var game = service.adminGame();

        assertThat(game.players()).extracting("name").containsExactly("Grandma", "Uncle Rob");
        assertThat(game.players().get(0).balance()).isEqualTo(100);
        assertThat(game.players().get(0).out()).isFalse();
        assertThat(game.players().get(0).id()).isNotBlank();
    }

    private static void assertStatus(Runnable call, HttpStatus status) {
        assertThatThrownBy(call::run).isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(status);
    }
}
