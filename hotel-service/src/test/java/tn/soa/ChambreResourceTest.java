package tn.soa;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.Matchers.notNullValue;

@QuarkusTest
class ChambreResourceTest {

    private int creerChambre(String type, int capacite, int disponible) {
        return given()
                .contentType("application/json")
                .body("{\"type\":\"" + type + "\",\"capacite\":" + capacite
                        + ",\"nombreDispo\":" + disponible + "}")
                .when()
                .post("/chambres")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
    }

    @Test
    void testCreateAndRead() {
        int id = given()
                .contentType("application/json")
                .body("{\"type\":\"double\",\"capacite\":2,\"nombreDispo\":10}")
                .when()
                .post("/chambres")
                .then()
                .statusCode(201)
                .body("id", notNullValue())
                .body("type", is("double"))
                .body("capacite", is(2))
                .body("nombreDispo", is(10))
                .extract()
                .path("id");

        given()
                .when()
                .get("/chambres/" + id)
                .then()
                .statusCode(200)
                .body("type", is("double"));
    }

    @Test
    void testPagination() {
        for (int i = 0; i < 7; i++) {
            creerChambre("test", 2, i);
        }

        given()
                .when()
                .get("/chambres")
                .then()
                .statusCode(200)
                .body("size()", is(5));

        given()
                .queryParam("page", 0)
                .queryParam("size", 5)
                .when()
                .get("/chambres")
                .then()
                .statusCode(200)
                .body("size()", is(5));

        given()
                .queryParam("page", 0)
                .queryParam("size", 3)
                .when()
                .get("/chambres")
                .then()
                .statusCode(200)
                .body("size()", is(3));

        given()
                .queryParam("page", 1000)
                .queryParam("size", 5)
                .when()
                .get("/chambres")
                .then()
                .statusCode(200)
                .body("size()", is(0));
    }

    @Test
    void testUpdateAndDelete() {
        int id = creerChambre("double", 2, 10);

        given()
                .contentType("application/json")
                .body("{\"type\":\"double\",\"capacite\":2,\"nombreDispo\":8}")
                .when()
                .put("/chambres/" + id)
                .then()
                .statusCode(200)
                .body("nombreDispo", is(8));

        given()
                .when()
                .delete("/chambres/" + id)
                .then()
                .statusCode(204);

        given()
                .when()
                .get("/chambres/" + id)
                .then()
                .statusCode(404);
    }

    @Test
    void testReservationAndRelease() {
        int id = creerChambre("suite", 4, 3);

        given()
                .contentType("application/json")
                .body("{\"nombre\":2}")
                .when()
                .post("/chambres/" + id + "/reserver")
                .then()
                .statusCode(200)
                .body("nombreDispo", is(1));

        given()
                .contentType("application/json")
                .body("{\"nombre\":2}")
                .when()
                .post("/chambres/" + id + "/liberer")
                .then()
                .statusCode(200)
                .body("nombreDispo", is(3));

        given()
                .contentType("application/json")
                .body("{\"nombre\":4}")
                .when()
                .post("/chambres/" + id + "/reserver")
                .then()
                .statusCode(400);
    }
}
