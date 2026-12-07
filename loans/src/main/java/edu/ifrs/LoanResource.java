package edu.ifrs;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.microprofile.faulttolerance.Fallback;
import org.eclipse.microprofile.faulttolerance.Timeout;
import org.eclipse.microprofile.faulttolerance.exceptions.TimeoutException;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.jboss.logging.Logger;

import edu.ifrs.client.IBookCatalog;
import edu.ifrs.entity.LoanEntity;
import edu.ifrs.model.Book;
import edu.ifrs.model.Loan;
import edu.ifrs.model.LoanRequest;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.transaction.Transactional;

@Path("/loans")
@RolesAllowed("User")
public class LoanResource {

    private static final Logger LOG = Logger.getLogger(LoanResource.class);

    @Inject
    @RestClient
    IBookCatalog bookCatalog;

    @GET
    @Path("/books")
    @Produces(MediaType.APPLICATION_JSON)
    @Timeout(3000)
    @Fallback(fallbackMethod = "recoverListBooks", applyOn = { ProcessingException.class, TimeoutException.class })
    public Response listBooks() {
        return Response.ok(bookCatalog.listBooks()).build();
    }

    public Response recoverListBooks() {
        LOG.warn("Catalog indisponivel ao listar livros");
        return unavailable();
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public List<Loan> listLoans(@QueryParam("borrower") String borrower) {
        List<LoanEntity> savedLoans;
        if (borrower == null) {
            savedLoans = LoanEntity.listAll();
        } else {
            savedLoans = LoanEntity.find("lower(borrower) = ?1", borrower.toLowerCase()).list();
        }

        List<Loan> result = new ArrayList<>();
        for (LoanEntity loan : savedLoans) {
            result.add(toLoan(loan));
        }
        return result;
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    // newLoan faz ate 3 chamadas ao catalog (getBook, markAsLoaned e, se preciso, desfazer a reserva)
    @Timeout(10000)
    @Fallback(fallbackMethod = "recoverNewLoan", applyOn = { ProcessingException.class, TimeoutException.class })
    @Transactional
    public Response newLoan(LoanRequest request) {
        if (request == null || request.bookId() == null
                || request.borrower() == null || request.borrower().isBlank()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("bookId e borrower sao obrigatorios").type(MediaType.TEXT_PLAIN).build();
        }

        Book book;
        try {
            book = bookCatalog.getBook(request.bookId());
        } catch (WebApplicationException e) {
            return catalogError(e, request.bookId());
        }
        if (book.loaned()) {
            return Response.status(Response.Status.CONFLICT).build();
        }

        try {
            bookCatalog.markAsLoaned(request.bookId());
        } catch (WebApplicationException e) {
            return catalogError(e, request.bookId());
        } catch (ProcessingException e) {
            releaseBook(request.bookId());
            throw e;
        }

        LoanEntity loan = new LoanEntity();
        loan.bookId = request.bookId();
        loan.borrower = request.borrower();
        loan.loanDate = LocalDate.now();
        loan.returned = false;
        loan.persist();
        LOG.infof("Emprestimo criado: %d", loan.id);

        return Response.status(Response.Status.CREATED).entity(toLoan(loan)).build();
    }

    public Response recoverNewLoan(LoanRequest request) {
        LOG.warn("Catalog indisponivel ao criar emprestimo");
        return unavailable();
    }

    @PUT
    @Path("/{id}/return")
    @Produces(MediaType.APPLICATION_JSON)
    @Timeout(3000)
    @Fallback(fallbackMethod = "recoverReturnLoan", applyOn = { ProcessingException.class, TimeoutException.class })
    @Transactional
    public Response returnLoan(@PathParam("id") Long id) {
        LoanEntity loan = LoanEntity.findById(id);
        if (loan == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        if (loan.returned) {
            return Response.status(Response.Status.CONFLICT).build();
        }

        try {
            bookCatalog.markAsReturned(loan.bookId);
        } catch (WebApplicationException e) {
            return catalogError(e, loan.bookId);
        }

        loan.returnDate = LocalDate.now();
        loan.returned = true;
        LOG.infof("Emprestimo devolvido: %d", loan.id);

        return Response.ok(toLoan(loan)).build();
    }

    public Response recoverReturnLoan(Long id) {
        LOG.warnf("Catalog indisponivel ao devolver emprestimo %d", id);
        return unavailable();
    }

    private Response unavailable() {
        return Response.status(Response.Status.SERVICE_UNAVAILABLE)
                .entity("catalog indisponivel, tente novamente mais tarde").type(MediaType.TEXT_PLAIN).build();
    }

    private Response catalogError(WebApplicationException e, Long bookId) {
        int status = e.getResponse().getStatus();
        LOG.warnf("Catalog retornou status %d para o livro %d", status, bookId);
        if (status == 404) {
            return Response.status(Response.Status.NOT_FOUND).entity("livro nao encontrado").type(MediaType.TEXT_PLAIN).build();
        }
        if (status == 409) {
            return Response.status(Response.Status.CONFLICT).build();
        }
        return unavailable();
    }

    private void releaseBook(Long bookId) {
        try {
            bookCatalog.markAsReturned(bookId);
        } catch (RuntimeException e) {
            LOG.errorf("Nao foi possivel liberar o livro %d", bookId);
        }
    }

    private Loan toLoan(LoanEntity loan) {
        return new Loan(loan.id, loan.bookId, loan.borrower, loan.loanDate, loan.returnDate, loan.returned);
    }
}
