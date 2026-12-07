package edu.ifrs;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

@QuarkusTest
class LoanApiTest {

    private static final String USER = "{\"name\":\"Ana\",\"email\":\"%s\",\"password\":\"123\"}";

    private String login(String email) {
        given().contentType(ContentType.JSON).body(USER.formatted(email)).post("/users").then().statusCode(201);
        return given().contentType(ContentType.JSON).body(USER.formatted(email))
                .post("/auth/login").then().statusCode(200).extract().asString();
    }

    @Test
    void cadastroNaoDevolveSenha() {
        given().contentType(ContentType.JSON).body(USER.formatted("a@teste.com"))
                .post("/users").then().statusCode(201).body(not(containsString("password")));
    }

    @Test
    void emailDuplicadoDa409() {
        given().contentType(ContentType.JSON).body(USER.formatted("b@teste.com")).post("/users");
        given().contentType(ContentType.JSON).body(USER.formatted("b@teste.com"))
                .post("/users").then().statusCode(409);
    }

    @Test
    void cadastroInvalidoDa400() {
        given().contentType(ContentType.JSON).body("{\"name\":\"Ana\"}").post("/users").then().statusCode(400);
    }

    @Test
    void loginComSenhaErradaDa401() {
        given().contentType(ContentType.JSON).body(USER.formatted("c@teste.com")).post("/users");
        given().contentType(ContentType.JSON)
                .body("{\"email\":\"c@teste.com\",\"password\":\"errada\"}")
                .post("/auth/login").then().statusCode(401);
    }

    @Test
    void loansExigeToken() {
        given().get("/loans").then().statusCode(401);
    }

    @Test
    void healthEmetricasEstaoDisponiveis() {
        given().get("/q/health/ready").then().statusCode(200);
        given().get("/q/metrics").then().statusCode(200);
    }

    @Test
    void emprestimoInvalidoDa400() {
        String token = login("d@teste.com");
        given().auth().oauth2(token).contentType(ContentType.JSON).body("{\"bookId\":1}")
                .post("/loans").then().statusCode(400);
    }

    @Test
    void listaDeLivrosComCatalogForaDoArDevolve503() {
        String token = login("f@teste.com");
        given().auth().oauth2(token).get("/loans/books").then().statusCode(503);
    }

    @Test
    void loginIgnoraMaiusculasNoEmail() {
        given().contentType(ContentType.JSON).body(USER.formatted("G@teste.com")).post("/users");
        given().contentType(ContentType.JSON)
                .body("{\"email\":\"g@teste.com\",\"password\":\"123\"}")
                .post("/auth/login").then().statusCode(200);
    }

    @Test
    void catalogForaDoArDevolve503() {
        String token = login("e@teste.com");
        given().auth().oauth2(token).contentType(ContentType.JSON)
                .body("{\"bookId\":1,\"borrower\":\"Ana\"}")
                .post("/loans").then().statusCode(503);
    }
}
