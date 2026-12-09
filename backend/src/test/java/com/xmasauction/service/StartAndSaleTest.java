package com.xmasauction.service;

import com.xmasauction.exception.ApiException;
import com.xmasauction.model.GameState;
import com.xmasauction.repository.InMemoryAuctionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Spec: specs/002-start-and-record-sale.md
class StartAndSaleTest {
    private InMemoryAuctionRepository repo;
    private AuctionService service;

    @BeforeEach
    void setUp() {
        repo = new InMemoryAuctionRepository();
        service = new AuctionService(repo);
    }

    // AC-002-1
    @Test
    void startMovesTheGameToStarted() {
        service.setStartingBalance(100);
        service.join("Grandma", "1111");

        assertThat(service.start().state()).isEqualTo(GameState.STARTED);
        assertThat(service.publicGame().state()).isEqualTo(GameState.STARTED);
    }

    // AC-002-2
    @Test
    void startNeedsAStartingBalance() {
        assertConflict(service::start, "Set a starting balance first");
    }

    // AC-002-3
    @Test
    void startNeedsAPlayer() {
        service.setStartingBalance(100);

        assertConflict(service::start, "No players have joined yet");
    }

    // AC-002-4
    @Test
    void joiningIsClosedOnceStarted() {
        startWith("Grandma");

        assertConflict(() -> service.join("Late", "2222"), "Joining is closed");
    }

    // AC-002-5
    @Test
    void startingTwiceChangesNothing() {
        startWith("Grandma");

        assertThat(service.start().state()).isEqualTo(GameState.STARTED);
        assertThat(service.adminGame().players()).hasSize(1);
    }

    // AC-002-6
    @Test
    void aSaleTakesTheAmountOffTheWinner() {
        String rob = startWith("Uncle Rob");
        service.recordSale(rob, 20);

        var sale = service.recordSale(rob, 25);

        assertThat(sale.balanceAfter()).isEqualTo(55);
        assertThat(sale.amount()).isEqualTo(25);
        assertThat(sale.playerId()).isEqualTo(rob);
        assertThat(sale.saleId()).isNotBlank();
        assertThat(balanceOf(rob)).isEqualTo(55);
    }

    // AC-002-7
    @Test
    void amountMustBeAtLeastOne() {
        String rob = startWith("Uncle Rob");

        assertThatThrownBy(() -> service.recordSale(rob, 0)).isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(balanceOf(rob)).isEqualTo(100);
    }

    // AC-002-8
    @Test
    void aSaleCantBeMoreThanTheWinnerHas() {
        String rob = startWith("Uncle Rob");
        service.recordSale(rob, 45);

        assertConflict(() -> service.recordSale(rob, 60), "Uncle Rob only has $55");
        assertThat(balanceOf(rob)).isEqualTo(55);
    }

    // AC-002-9
    @Test
    void noSalesInTheLobby() {
        service.setStartingBalance(100);
        String rob = service.join("Uncle Rob", "1111").id();

        assertConflict(() -> service.recordSale(rob, 10), "Game hasn't started");
        assertThat(balanceOf(rob)).isEqualTo(100);
    }

    // AC-002-10
    @Test
    void unknownPlayerIsNotFound() {
        startWith("Uncle Rob");

        assertThatThrownBy(() -> service.recordSale("nobody", 10)).isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // AC-002-11
    @Test
    void aPlayerAtZeroIsOut() {
        String rob = startWith("Uncle Rob");

        service.recordSale(rob, 100);

        var player = service.adminGame().players().get(0);
        assertThat(player.balance()).isZero();
        assertThat(player.out()).isTrue();
    }

    // AC-002-12
    @Test
    void twoSalesAtOnceCantOverdraw() throws Exception {
        String rob = startWith("Uncle Rob");
        service.recordSale(rob, 70);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch go = new CountDownLatch(1);
        Callable<Boolean> sale = () -> {
            go.await();
            try {
                service.recordSale(rob, 20);
                return true;
            } catch (ApiException e) {
                return false;
            }
        };
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < 2; i++) results.add(pool.submit(sale));

        go.countDown();
        int succeeded = 0;
        for (Future<Boolean> r : results) if (r.get()) succeeded++;
        pool.shutdown();

        assertThat(succeeded).isEqualTo(1);
        assertThat(balanceOf(rob)).isEqualTo(10);
    }

    private String startWith(String name) {
        service.setStartingBalance(100);
        String id = service.join(name, "1111").id();
        service.start();
        return id;
    }

    private int balanceOf(String id) {
        return service.adminGame().players().stream().filter(p -> p.id().equals(id)).findFirst().orElseThrow().balance();
    }

    private static void assertConflict(Runnable call, String message) {
        assertThatThrownBy(call::run).isInstanceOf(ApiException.class).hasMessage(message)
                .extracting(e -> ((ApiException) e).status()).isEqualTo(HttpStatus.CONFLICT);
    }
}
