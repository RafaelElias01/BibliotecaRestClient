package edu.ifrs;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.eclipse.microprofile.faulttolerance.CircuitBreaker;
import org.eclipse.microprofile.faulttolerance.Fallback;
import org.eclipse.microprofile.faulttolerance.Retry;
import org.eclipse.microprofile.faulttolerance.Timeout;
import org.eclipse.microprofile.faulttolerance.exceptions.CircuitBreakerOpenException;
import org.eclipse.microprofile.faulttolerance.exceptions.TimeoutException;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.jboss.logging.Logger;

import edu.ifrs.client.IBookCatalog;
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

@Path("/loans")
@RolesAllowed("User")
public class LoanResource {

    private static final Logger LOG = Logger.getLogger(LoanResource.class);

    @Inject
    @RestClient
    IBookCatalog bookCatalog;

    private Map<Long, Loan> loans = new ConcurrentHashMap<>();
    private AtomicLong idGenerator = new AtomicLong(1);

    @GET
    @Path("/books")
    @Produces(MediaType.APPLICATION_JSON)
    @Retry(maxRetries = 2, delay = 500, retryOn = ProcessingException.class)
    @Timeout(3000)
    @CircuitBreaker(requestVolumeThreshold = 4, failureRatio = 0.5, delay = 10000, failOn = { ProcessingException.class, TimeoutException.class })
    @Fallback(fallbackMethod = "recoverListBooks", applyOn = { ProcessingException.class, TimeoutException.class,
            CircuitBreakerOpenException.class })
    public Response listBooks() {
        try {
            return Response.ok(bookCatalog.listBooks()).build();
        } catch (WebApplicationException e) {
            LOG.warnf("Catalog respondeu %d ao listar os livros", e.getResponse().getStatus());
            return unavailable();
        }
    }

    // Plano B: sem o catalog, avisa que o servico esta indisponivel
    public Response recoverListBooks() {
        LOG.error("Catalog indisponivel: nao foi possivel listar os livros");
        return unavailable();
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public List<Loan> listLoans(@QueryParam("borrower") String borrower) {
        List<Loan> result = new ArrayList<>();
        for (Loan loan : loans.values()) {
            if (borrower == null || loan.borrower().equalsIgnoreCase(borrower)) {
                result.add(loan);
            }
        }
        return result;
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    // newLoan faz ate 3 chamadas ao catalog (getBook, markAsLoaned e, se preciso, desfazer a reserva)
    @Timeout(10000)
    @CircuitBreaker(requestVolumeThreshold = 4, failureRatio = 0.5, delay = 10000, failOn = { ProcessingException.class, TimeoutException.class })
    @Fallback(fallbackMethod = "recoverNewLoan", applyOn = { ProcessingException.class, TimeoutException.class,
            CircuitBreakerOpenException.class })
    public Response newLoan(LoanRequest request) {
        if (request == null || request.bookId() == null
                || request.borrower() == null || request.borrower().isBlank()) {
            LOG.warn("Emprestimo rejeitado: bookId e borrower sao obrigatorios");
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
            LOG.warnf("Emprestimo negado: livro %d ja esta emprestado", request.bookId());
            return Response.status(Response.Status.CONFLICT).build();
        }

        try {
            bookCatalog.markAsLoaned(request.bookId());
        } catch (WebApplicationException e) {
            return catalogError(e, request.bookId());
        } catch (ProcessingException e) {
            // a resposta pode ter se perdido depois do catalog marcar o livro: desfaz a reserva
            releaseBook(request.bookId());
            throw e;
        }

        Long id = idGenerator.getAndIncrement();
        Loan loan = new Loan(id, request.bookId(), request.borrower(), false);
        loans.put(id, loan);
        LOG.infof("Emprestimo criado: id=%d, livro=%d", id, request.bookId());

        return Response.status(Response.Status.CREATED).entity(loan).build();
    }

    // Plano B: sem o catalog, avisa que o servico esta indisponivel
    public Response recoverNewLoan(LoanRequest request) {
        LOG.error("Catalog indisponivel: nao foi possivel criar o emprestimo");
        return unavailable();
    }

    @PUT
    @Path("/{id}/return")
    @Produces(MediaType.APPLICATION_JSON)
    @Timeout(3000)
    @CircuitBreaker(requestVolumeThreshold = 4, failureRatio = 0.5, delay = 10000, failOn = { ProcessingException.class, TimeoutException.class })
    @Fallback(fallbackMethod = "recoverReturnLoan", applyOn = { ProcessingException.class, TimeoutException.class,
            CircuitBreakerOpenException.class })
    public Response returnLoan(@PathParam("id") Long id) {
        Loan loan = loans.get(id);
        if (loan == null) {
            LOG.warnf("Devolucao negada: emprestimo %d nao existe", id);
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        if (loan.returned()) {
            LOG.warnf("Devolucao negada: emprestimo %d ja foi devolvido", id);
            return Response.status(Response.Status.CONFLICT).build();
        }

        try {
            bookCatalog.markAsReturned(loan.bookId());
        } catch (WebApplicationException e) {
            return catalogError(e, loan.bookId());
        }

        Loan updated = new Loan(loan.id(), loan.bookId(), loan.borrower(), true);
        loans.put(id, updated);
        LOG.infof("Emprestimo %d devolvido", id);

        return Response.ok(updated).build();
    }

    // Plano B: sem o catalog, o livro nao pode ser liberado agora
    public Response recoverReturnLoan(Long id) {
        LOG.errorf("Catalog indisponivel: nao foi possivel devolver o emprestimo %d", id);
        return unavailable();
    }

    private Response unavailable() {
        return Response.status(Response.Status.SERVICE_UNAVAILABLE)
                .entity("catalog indisponivel, tente novamente mais tarde").type(MediaType.TEXT_PLAIN).build();
    }

    // Traduz o erro HTTP devolvido pelo catalog: 404 e 409 seguem, o resto vira 503
    private Response catalogError(WebApplicationException e, Long bookId) {
        int status = e.getResponse().getStatus();
        LOG.warnf("Catalog respondeu %d para o livro %d", status, bookId);
        if (status == 404) {
            return Response.status(Response.Status.NOT_FOUND).entity("livro nao encontrado").type(MediaType.TEXT_PLAIN).build();
        }
        if (status == 409) {
            return Response.status(Response.Status.CONFLICT).build();
        }
        return unavailable();
    }

    // Tentativa de desfazer a reserva; se o catalog continuar fora, apenas registra
    private void releaseBook(Long bookId) {
        try {
            bookCatalog.markAsReturned(bookId);
            LOG.warnf("Reserva do livro %d desfeita apos falha de comunicacao", bookId);
        } catch (RuntimeException e) {
            LOG.errorf("Nao foi possivel desfazer a reserva do livro %d", bookId);
        }
    }
}
