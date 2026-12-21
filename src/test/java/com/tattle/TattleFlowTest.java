package com.tattle;

import static com.tattle.support.Samples.LONDON;
import static com.tattle.support.Samples.SYDNEY;
import static org.assertj.core.api.Assertions.assertThat;

import com.tattle.alert.Alert;
import com.tattle.alert.AlertRepository;
import com.tattle.card.CardProfile;
import com.tattle.card.CardProfileRepository;
import com.tattle.scoring.RiskLevel;
import com.tattle.scoring.ScoringService;
import com.tattle.support.Samples;
import com.tattle.support.TestDatabase;
import com.tattle.transaction.IncomingTransaction;
import com.tattle.transaction.Transaction;
import com.tattle.transaction.TransactionRepository;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/** Runs the whole app over HTTP with a database behind it. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
    "tattle.simulation.enabled=false",
    "tattle.simulation.scenario-cooldown=0s",
    "server.address=127.0.0.1"
})
@Import(TestDatabase.class)
class TattleFlowTest {

    @LocalServerPort
    private int port;
    @Autowired
    private ScoringService scoring;
    @Autowired
    private CardProfileRepository cards;
    @Autowired
    private TransactionRepository transactions;
    @Autowired
    private AlertRepository alerts;

    private final HttpClient http = HttpClient.newHttpClient();
    // MongoDB keeps milliseconds, so finer detail would make stored times look different
    private final Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    private String cardId;

    @BeforeEach
    void useAFreshCard() {
        cardId = "test-" + UUID.randomUUID();
        cards.save(Samples.card(cardId, null));
    }

    @Test
    void impossibleTravelRaisesOneAlertThatExplainsItself() {
        scoring.score(Samples.inStore(cardId, SYDNEY, 5_000, now.minusSeconds(600)));
        Transaction abroad = scoring.score(Samples.inStore(cardId, LONDON, 6_000, now));

        assertThat(abroad.riskLevel()).isEqualTo(RiskLevel.ALERT);
        assertThat(alertsForCard()).singleElement().satisfies(alert -> {
            assertThat(alert.riskScore()).isEqualTo(70);
            assertThat(alert.lastSeen().place()).isEqualTo(SYDNEY);
            assertThat(alert.reasons()).singleElement()
                    .satisfies(reason -> assertThat(reason.explanation()).contains("Sydney and London"));
        });
    }

    @Test
    void ownerIsNotBlamedAfterAThiefUsesTheirCard() {
        scoring.score(Samples.inStore(cardId, SYDNEY, 5_000, now.minusSeconds(600)));
        scoring.score(Samples.inStore(cardId, LONDON, 5_000, now.minusSeconds(300)));
        Transaction owner = scoring.score(Samples.inStore(cardId, SYDNEY, 5_000, now));

        assertThat(owner.riskLevel()).isEqualTo(RiskLevel.CLEAR);
    }

    @Test
    void flaggedSpendingDoesNotChangeWhatIsUsual() {
        CardProfile before = cards.findById(cardId).orElseThrow();
        scoring.score(Samples.online(cardId, 500_000, now));

        assertThat(cards.findById(cardId).orElseThrow().spending()).isEqualTo(before.spending());
    }

    @Test
    void sameEventTwiceIsScoredOnce() {
        IncomingTransaction event = Samples.online(cardId, 5_000, now);
        assertThat(scoring.score(event).id()).isEqualTo(scoring.score(event).id());
        assertThat(savedForCard()).hasSize(1);
    }

    @Test
    void simultaneousPurchasesCannotSlipPastEachOther() {
        try (ExecutorService pool = Executors.newFixedThreadPool(5)) {
            List<CompletableFuture<Transaction>> burst = IntStream.range(0, 5)
                    .mapToObj(i -> CompletableFuture.supplyAsync(
                            () -> scoring.score(Samples.online(cardId, 5_000, now)), pool))
                    .toList();
            burst.forEach(CompletableFuture::join);
        }
        // Exactly one of the five is the fifth, whichever order they landed in
        assertThat(savedForCard()).filteredOn(saved -> saved.riskScore() == 35).hasSize(1);
    }

    @Test
    void scenariosScoreAsPromised() throws Exception {
        assertThat(post("/api/scenarios/TWO_PLACES")).contains("\"riskScore\":70");
        assertThat(post("/api/scenarios/CARD_TESTING")).contains("\"riskScore\":75");
        assertThat(post("/api/scenarios/BIG_PURCHASE")).contains("\"riskScore\":40", "\"riskLevel\":\"WATCH\"");
        assertThat(get("/api/stats")).contains("IMPOSSIBLE_TRAVEL", "SPENDING_SPIKE", "RAPID_REPEATS");
    }

    @Test
    void unknownScenarioIsABadRequest() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(address("/api/scenarios/NOPE"))
                .POST(HttpRequest.BodyPublishers.noBody()).build();
        assertThat(http.send(request, BodyHandlers.ofString()).statusCode()).isEqualTo(400);
    }

    @Test
    void savedAlertsReachAnOpenDashboard() throws Exception {
        var response = http.send(HttpRequest.newBuilder(address("/api/live")).build(), BodyHandlers.ofInputStream());
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(response.body()))) {
            CompletableFuture<Boolean> sawAlert = CompletableFuture.supplyAsync(() -> lines.lines()
                    .anyMatch(line -> line.startsWith("data:") && line.contains(cardId) && line.contains("evidence")));

            scoring.score(Samples.inStore(cardId, SYDNEY, 5_000, now.minusSeconds(600)));
            scoring.score(Samples.inStore(cardId, LONDON, 6_000, now));

            assertThat(sawAlert.get(10, TimeUnit.SECONDS)).isTrue();
        }
    }

    private List<Alert> alertsForCard() {
        return alerts.findAll().stream().filter(alert -> alert.cardId().equals(cardId)).toList();
    }

    private List<Transaction> savedForCard() {
        return transactions.findForCardBetween(cardId, now.minusSeconds(3600), now.plusSeconds(1));
    }

    private String get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(address(path)).build(), BodyHandlers.ofString()).body();
    }

    private String post(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(address(path)).POST(HttpRequest.BodyPublishers.noBody()).build();
        return http.send(request, BodyHandlers.ofString()).body();
    }

    private URI address(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }
}
