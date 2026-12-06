package edu.ifrs;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.jboss.logging.Logger;

import edu.ifrs.model.User;
import io.smallrye.jwt.build.Jwt;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/")
@PermitAll
public class UserResource {

    private static final Logger LOG = Logger.getLogger(UserResource.class);

    private static final String ISSUER = "http://localhost:9081";

    private Map<Long, User> users = new ConcurrentHashMap<>();
    private AtomicLong idGenerator = new AtomicLong(1);

    @POST
    @Path("/users")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public synchronized Response addUser(User user) {
        if (user == null || isBlank(user.name()) || isBlank(user.email()) || isBlank(user.password())) {
            LOG.warn("Cadastro de usuario rejeitado: name, email e password sao obrigatorios");
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("name, email e password sao obrigatorios").type(MediaType.TEXT_PLAIN).build();
        }
        for (User existing : users.values()) {
            if (existing.email().equalsIgnoreCase(user.email().trim())) {
                LOG.warn("Cadastro de usuario rejeitado: e-mail ja cadastrado");
                return Response.status(Response.Status.CONFLICT).entity("e-mail ja cadastrado").type(MediaType.TEXT_PLAIN).build();
            }
        }
        Long id = idGenerator.getAndIncrement();
        User newUser = new User(id, user.name().trim(), user.email().trim(), user.password());
        users.put(id, newUser);
        LOG.infof("Usuario cadastrado: id=%d", id);
        return Response.status(Response.Status.CREATED).entity(newUser).build();
    }

    @POST
    @Path("/auth/login")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.TEXT_PLAIN)
    public Response login(User credentials) {
        if (credentials == null || isBlank(credentials.email()) || isBlank(credentials.password())) {
            LOG.warn("Login rejeitado: email e password sao obrigatorios");
            return Response.status(Response.Status.BAD_REQUEST).entity("email e password sao obrigatorios").type(MediaType.TEXT_PLAIN).build();
        }
        for (User user : users.values()) {
            if (user.email().equalsIgnoreCase(credentials.email().trim()) && user.password().equals(credentials.password())) {
                String token = Jwt.issuer(ISSUER)
                        .upn(user.email())
                        .groups("User")
                        .sign();
                LOG.infof("Login realizado: usuario id=%d", user.id());
                return Response.ok(token).build();
            }
        }
        LOG.warn("Login negado: credenciais invalidas");
        return Response.status(Response.Status.UNAUTHORIZED).build();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
