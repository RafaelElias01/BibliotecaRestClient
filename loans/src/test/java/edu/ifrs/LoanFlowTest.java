package edu.ifrs;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import edu.ifrs.client.IBookCatalog;
import edu.ifrs.model.Book;
import io.quarkus.test.junit.QuarkusMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

// Testa o loans com um catalog falso (sem rede)
@QuarkusTest
class LoanFlowTest {

    private String token;

    @BeforeEach
    void setUp() {
        QuarkusMock.installMockForType(new FakeCatalog(), IBookCatalog.class, RestClient.LITERAL);
        String user = "{\"name\":\"Ana\",\"email\":\"flow@teste.com\",\"password\":\"123\"}";
        given().contentType(ContentType.JSON).body(user).post("/users");
        token = given().contentType(ContentType.JSON).body(user).post("/auth/login").asString();
    }

    private io.restassured.specification.RequestSpecification auth() {
        return given().auth().oauth2(token).contentType(ContentType.JSON);
    }

    @Test
    void criaEDevolveEmprestimo() {
        int id = auth().body("{\"bookId\":1,\"borrower\":\"Ana\"}").post("/loans")
                .then().statusCode(201).body("returned", equalTo(false)).extract().path("id");
        auth().put("/loans/" + id + "/return").then().statusCode(200).body("returned", equalTo(true));
        auth().put("/loans/" + id + "/return").then().statusCode(409);
    }

    @Test
    void livroInexistenteDa404() {
        auth().body("{\"bookId\":404,\"borrower\":\"Ana\"}").post("/loans").then().statusCode(404);
    }

    @Test
    void livroJaEmprestadoDa409() {
        auth().body("{\"bookId\":2,\"borrower\":\"Ana\"}").post("/loans").then().statusCode(409);
    }

    @Test
    void erro500DoCatalogVira503() {
        auth().body("{\"bookId\":500,\"borrower\":\"Ana\"}").post("/loans").then().statusCode(503);
    }

    @Test
    void falhaDeRedeAposReservaDesfazAReserva() {
        FakeCatalog fake = new FakeCatalog();
        QuarkusMock.installMockForType(fake, IBookCatalog.class, RestClient.LITERAL);
        auth().body("{\"bookId\":600,\"borrower\":\"Ana\"}").post("/loans").then().statusCode(503);
        assertTrue(fake.returned.contains(600L));
    }

    @Test
    void listaLivrosDoCatalog() {
        auth().get("/loans/books").then().statusCode(200).body("size()", equalTo(2));
    }

    static class FakeCatalog implements IBookCatalog {
        final java.util.Set<Long> returned = new java.util.HashSet<>();

        public List<Book> listBooks() {
            return List.of(new Book(1L, "A", "X", false), new Book(2L, "B", "Y", true));
        }

        public Book getBook(Long id) {
            if (id == 404) {
                throw new WebApplicationException(Response.status(404).build());
            }
            if (id == 500) {
                throw new WebApplicationException(Response.status(500).build());
            }
            return new Book(id, "T", "A", id == 2);
        }

        public Book markAsLoaned(Long id) {
            if (id == 600) {
                throw new ProcessingException("conexao perdida");
            }
            return new Book(id, "T", "A", true);
        }

        public Book markAsReturned(Long id) {
            returned.add(id);
            return new Book(id, "T", "A", false);
        }
    }
}
