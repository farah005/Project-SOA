package tn.soa;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.is;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(Providers.class)
class BookingSagaTest {

    @BeforeEach
    void allProvidersAccept() {
        var w = Providers.server;
        w.resetAll();
        w.stubFor(put(urlPathMatching("/api/v1/flight-reservations/.*")).willReturn(okJson("{\"prixUnitaire\":300}")));
        w.stubFor(put(urlPathMatching("/api/v1/hotel-reservations/.*")).willReturn(okJson("{\"prixUnitaire\":100}")));
        w.stubFor(put(urlPathMatching("/api/v1/payments/.*")).willReturn(okJson("{\"montant\":500}")));
        w.stubFor(delete(anyUrl()).willReturn(noContent()));
    }

    private String body() {
        LocalDate in = LocalDate.now().plusDays(10);
        return "{\"flight\":\"TU1\",\"roomId\":1,\"account\":\"A1\",\"travelers\":1,\"checkIn\":\""
                + in + "\",\"checkOut\":\"" + in.plusDays(2) + "\"}";
    }

    private ValidatableResponse book(String key) {
        return given().auth().preemptive().basic("alice", "alice").contentType("application/json")
                .header("Idempotency-Key", key).body(body()).post("/api/v1/bookings").then();
    }

    private void verifyReleased() {
        for (String path : new String[] {"flight-reservations", "hotel-reservations", "payments"})
            Providers.server.verify(deleteRequestedFor(urlPathMatching("/api/v1/" + path + "/.*")));
    }

    @Test
    void successIsExecutedOnce() {
        String key = UUID.randomUUID().toString();
        String id = book(key).statusCode(201).body("status", is("CONFIRMED")).extract().path("id");
        book(key).statusCode(201).body("id", is(id));
        Providers.server.verify(1, putRequestedFor(urlPathMatching("/api/v1/payments/.*")));
        given().auth().preemptive().basic("bob", "bob").get("/api/v1/bookings/" + id).then().statusCode(404);
    }

    @Test
    void hotelRejectionReleasesFlightAndSkipsPayment() {
        Providers.server.stubFor(put(urlPathMatching("/api/v1/hotel-reservations/.*")).willReturn(status(409)));
        book(UUID.randomUUID().toString()).statusCode(409).body("status", is("FAILED"));
        Providers.server.verify(0, putRequestedFor(urlPathMatching("/api/v1/payments/.*")));
        verifyReleased();
    }

    @Test
    void paymentTimeoutIsCompensated() {
        Providers.server.stubFor(put(urlPathMatching("/api/v1/payments/.*"))
                .willReturn(okJson("{}").withFixedDelay(5000)));
        book(UUID.randomUUID().toString()).statusCode(409).body("status", is("FAILED"));
        verifyReleased();
    }

    @Test
    void failedCompensationNeedsReconciliation() {
        Providers.server.stubFor(put(urlPathMatching("/api/v1/payments/.*")).willReturn(status(503)));
        Providers.server.stubFor(delete(urlPathMatching("/api/v1/hotel-reservations/.*")).willReturn(status(500)));
        book(UUID.randomUUID().toString()).statusCode(202).body("status", is("REQUIRES_RECONCILIATION"));
    }

    @Test
    void anonymousIsRejected() {
        given().get("/api/v1/bookings").then().statusCode(401);
    }
}
