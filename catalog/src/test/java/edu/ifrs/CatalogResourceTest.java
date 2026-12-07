package edu.ifrs;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

@QuarkusTest
class CatalogResourceTest {

    private int createBook(String title) {
        return given().contentType(ContentType.JSON)
                .body("{\"title\":\"" + title + "\",\"author\":\"Autor\"}")
                .post("/books").then().statusCode(201).extract().path("id");
    }

    @Test
    void cadastraEBuscaLivro() {
        int id = createBook("Dom Casmurro");
        given().get("/books/" + id).then().statusCode(200)
                .body("title", equalTo("Dom Casmurro")).body("loaned", equalTo(false));
    }

    @Test
    void rejeitaLivroSemTitulo() {
        given().contentType(ContentType.JSON).body("{\"author\":\"Autor\"}")
                .post("/books").then().statusCode(400);
    }

    @Test
    void livroInexistenteDa404() {
        given().get("/books/9999").then().statusCode(404);
    }

    @Test
    void healthEmetricasEstaoDisponiveis() {
        given().get("/q/health/ready").then().statusCode(200);
        given().get("/q/metrics").then().statusCode(200);
    }

    @Test
    void emprestaEDevolveLivro() {
        int id = createBook("Memorias Postumas");
        given().put("/books/" + id + "/loan").then().statusCode(200).body("loaned", equalTo(true));
        given().put("/books/" + id + "/loan").then().statusCode(409);
        given().put("/books/" + id + "/return").then().statusCode(200).body("loaned", equalTo(false));
    }
}
