package edu.ifrs;

import java.util.ArrayList;
import java.util.List;

import org.jboss.logging.Logger;

import edu.ifrs.model.Book;
import edu.ifrs.entity.BookEntity;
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
import jakarta.transaction.Transactional;

@Path("/books")
public class CatalogResource {

    private static final Logger LOG = Logger.getLogger(CatalogResource.class);

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Transactional
    public Response addBook(Book book) {
        if (book == null || isBlank(book.title()) || isBlank(book.author())) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("title e author sao obrigatorios").type(MediaType.TEXT_PLAIN).build();
        }
        BookEntity newBook = new BookEntity();
        newBook.title = book.title();
        newBook.author = book.author();
        newBook.category = book.category();
        newBook.loaned = false;
        newBook.persist();
        LOG.infof("Livro cadastrado: %d", newBook.id);
        return Response.status(Response.Status.CREATED).entity(toBook(newBook)).build();
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public List<Book> listBooks(@QueryParam("title") String title, @QueryParam("category") String category) {
        List<BookEntity> savedBooks;
        if (category != null && title != null) {
            savedBooks = BookEntity.find("lower(title) like ?1 and lower(category) = ?2",
                    "%" + title.toLowerCase() + "%", category.toLowerCase()).list();
        } else if (category != null) {
            savedBooks = BookEntity.find("lower(category) = ?1", category.toLowerCase()).list();
        } else if (title == null) {
            savedBooks = BookEntity.listAll();
        } else {
            savedBooks = BookEntity.find("lower(title) like ?1", "%" + title.toLowerCase() + "%").list();
        }

        List<Book> result = new ArrayList<>();
        for (BookEntity book : savedBooks) {
            result.add(toBook(book));
        }
        return result;
    }

    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    public Response getBook(@PathParam("id") Long id) {
        BookEntity book = BookEntity.findById(id);
        if (book == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        return Response.ok(toBook(book)).build();
    }

    @PUT
    @Path("/{id}/loan")
    @Produces(MediaType.APPLICATION_JSON)
    @Transactional
    public synchronized Response loanBook(@PathParam("id") Long id) {
        BookEntity book = BookEntity.findById(id);
        if (book == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        if (book.loaned) {
            return Response.status(Response.Status.CONFLICT).build();
        }
        book.loaned = true;
        LOG.infof("Livro emprestado: %d", id);
        return Response.ok(toBook(book)).build();
    }

    @PUT
    @Path("/{id}/return")
    @Produces(MediaType.APPLICATION_JSON)
    @Transactional
    public synchronized Response returnBook(@PathParam("id") Long id) {
        BookEntity book = BookEntity.findById(id);
        if (book == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        book.loaned = false;
        LOG.infof("Livro devolvido: %d", id);
        return Response.ok(toBook(book)).build();
    }

    private Book toBook(BookEntity book) {
        return new Book(book.id, book.title, book.author, book.category, book.loaned);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
