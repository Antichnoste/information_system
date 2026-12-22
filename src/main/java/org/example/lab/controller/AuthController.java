package org.example.lab.controller;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.example.lab.dto.AuthRequest;
import org.example.lab.dto.AuthResponse;
import org.example.lab.model.UserRole;
import org.example.lab.service.AuthService;

@Path("auth")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AuthController {
    @Context
    HttpServletRequest request;
    @Inject
    AuthService authService;

    @POST
    @Path("register")
    public Response register(@NotNull(message = "Укажите логин и пароль") @Valid AuthRequest input) {
        return Response.status(Response.Status.CREATED)
                        .entity(authService.register(input))
                        .build();
    }

    @POST
    @Path("login")
    public AuthResponse login(@NotNull(message = "Укажите логин и пароль") @Valid AuthRequest input) {
        AuthResponse user = authService.authenticate(input);
        HttpSession session = request.getSession(true);
        session.setAttribute("username", user.getUsername());
        session.setAttribute("role", user.getRole());
        return user;
    }

    @GET
    @Path("session")
    public AuthResponse session() {
        HttpSession session = request.getSession(false);
        return new AuthResponse((String) session.getAttribute("username"), (UserRole) session.getAttribute("role"));
    }

    @POST
    @Path("logout")
    public void logout() {
        request.getSession(false).invalidate();
    }
}
