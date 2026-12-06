package edu.ifrs;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.jboss.logging.Logger;

import edu.ifrs.model.Book;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/books")
public class CatalogResource {

    private static final Logger LOG = Logger.getLogger(CatalogResource.class);

    private Map<Long, Book> books = new ConcurrentHashMap<>();
    private AtomicLong idGenerator = new AtomicLong(1);

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response addBook(Book book) {
        if (book == null || isBlank(book.title()) || isBlank(book.author())) {
            LOG.warn("Cadastro de livro rejeitado: titulo e autor sao obrigatorios");
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("title e author sao obrigatorios").type(MediaType.TEXT_PLAIN).build();
        }
        Long id = idGenerator.getAndIncrement();
        Book newBook = new Book(id, book.title(), book.author(), false);
        books.put(id, newBook);
        LOG.infof("Livro cadastrado: id=%d", id);
        return Response.status(Response.Status.CREATED).entity(newBook).build();
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public List<Book> listBooks(@QueryParam("title") String title) {
        List<Book> result = new java.util.ArrayList<>();
        for (Book book : books.values()) {
            if (title == null || book.title().toLowerCase().contains(title.toLowerCase())) {
                result.add(book);
            }
        }
        return result;
    }

    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    public Response getBook(@PathParam("id") Long id) {
        Book book = books.get(id);
        if (book == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        return Response.ok(book).build();
    }

    @PUT
    @Path("/{id}/loan")
    @Produces(MediaType.APPLICATION_JSON)
    public synchronized Response loanBook(@PathParam("id") Long id) {
        Book book = books.get(id);
        if (book == null) {
            LOG.warnf("Emprestimo negado: livro %d nao existe", id);
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        if (book.loaned()) {
            LOG.warnf("Emprestimo negado: livro %d ja esta emprestado", id);
            return Response.status(Response.Status.CONFLICT).build();
        }
        Book updated = new Book(book.id(), book.title(), book.author(), true);
        books.put(id, updated);
        LOG.infof("Livro %d marcado como emprestado", id);
        return Response.ok(updated).build();
    }

    @PUT
    @Path("/{id}/return")
    @Produces(MediaType.APPLICATION_JSON)
    public synchronized Response returnBook(@PathParam("id") Long id) {
        Book book = books.get(id);
        if (book == null) {
            LOG.warnf("Devolucao negada: livro %d nao existe", id);
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        Book updated = new Book(book.id(), book.title(), book.author(), false);
        books.put(id, updated);
        LOG.infof("Livro %d marcado como devolvido", id);
        return Response.ok(updated).build();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
