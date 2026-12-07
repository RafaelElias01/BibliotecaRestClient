package edu.ifrs;

import org.jboss.logging.Logger;

import edu.ifrs.entity.UserEntity;
import edu.ifrs.model.User;
import io.smallrye.jwt.build.Jwt;
import jakarta.annotation.security.PermitAll;
import jakarta.transaction.Transactional;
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

    @POST
    @Path("/users")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Transactional
    public synchronized Response addUser(User user) {
        if (user == null || isBlank(user.name()) || isBlank(user.email()) || isBlank(user.password())) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("name, email e password sao obrigatorios").type(MediaType.TEXT_PLAIN).build();
        }
        String email = user.email().trim();
        UserEntity existing = UserEntity.find("lower(email) = ?1", email.toLowerCase()).firstResult();
        if (existing != null) {
            return Response.status(Response.Status.CONFLICT).entity("e-mail ja cadastrado").type(MediaType.TEXT_PLAIN).build();
        }

        UserEntity newUser = new UserEntity();
        newUser.name = user.name().trim();
        newUser.email = email;
        newUser.password = user.password();
        newUser.persist();
        LOG.infof("Usuario cadastrado: %d", newUser.id);
        return Response.status(Response.Status.CREATED).entity(toUser(newUser)).build();
    }

    @POST
    @Path("/auth/login")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.TEXT_PLAIN)
    public Response login(User credentials) {
        if (credentials == null || isBlank(credentials.email()) || isBlank(credentials.password())) {
            return Response.status(Response.Status.BAD_REQUEST).entity("email e password sao obrigatorios").type(MediaType.TEXT_PLAIN).build();
        }
        String email = credentials.email().trim();
        UserEntity user = UserEntity.find("lower(email) = ?1", email.toLowerCase()).firstResult();
        if (user != null && user.password.equals(credentials.password())) {
            String token = Jwt.issuer(ISSUER)
                    .upn(user.email)
                    .groups("User")
                    .sign();
            LOG.infof("Login realizado: usuario %d", user.id);
            return Response.ok(token).build();
        }
        LOG.warn("Login negado");
        return Response.status(Response.Status.UNAUTHORIZED).build();
    }

    private User toUser(UserEntity user) {
        return new User(user.id, user.name, user.email, user.password);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
