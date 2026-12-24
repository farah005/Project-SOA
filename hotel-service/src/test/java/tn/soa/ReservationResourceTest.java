package tn.soa;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.is;

@QuarkusTest
class ReservationResourceTest {
    @Test
    void repeatedReserveAndReleaseHaveOneEffect() {
        int id = given().contentType("application/json")
                .body("{\"type\":\"double\",\"capacite\":2,\"nombreDispo\":1,\"prix\":100}")
                .post("/chambres").then().statusCode(201).extract().path("id");
        String body = "{\"chambreId\":" + id + ",\"voyageurs\":2}";
        for (int i = 0; i < 2; i++)
            given().header("X-Internal-Token", "test-internal-token").contentType("application/json")
                    .body(body).put("/api/v1/hotel-reservations/t1").then().statusCode(200);
        given().get("/chambres/" + id).then().body("nombreDispo", is(0));
        given().header("X-Internal-Token", "test-internal-token").contentType("application/json")
                .body(body).put("/api/v1/hotel-reservations/t2").then().statusCode(409);
        for (int i = 0; i < 2; i++)
            given().header("X-Internal-Token", "test-internal-token")
                    .delete("/api/v1/hotel-reservations/t1").then().statusCode(204);
        given().get("/chambres/" + id).then().body("nombreDispo", is(1));
        given().contentType("application/json").body(body)
                .put("/api/v1/hotel-reservations/t3").then().statusCode(401);
    }
}
