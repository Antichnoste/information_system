package org.example.lab.controller;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.core.Context;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import org.example.lab.dto.CarRequest;
import org.example.lab.dto.CarResponse;
import org.example.lab.service.CarService;

@Path("cars")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CarController {
    @Inject
    CarService carService;

    @GET
    public List<CarResponse> cars() {
        return carService.list();
    }

    @GET
    @Path("{id}")
    public CarResponse car(@PathParam("id") long id) {
        return carService.get(id);
    }

    @PUT
    @Path("cache-logging")
    @Consumes(MediaType.WILDCARD) // нам пофиг на тело запроса
    public void setCacheLogging(@Context HttpServletRequest request, @QueryParam("enabled") boolean enabled) {
        String username = (String) request.getSession(false)
                                          .getAttribute("username");
                                          
        carService.setCacheLogging(username, enabled);
    }

    @POST
    public Response createCar(@NotNull(message = "Тело запроса обязательно") @Valid CarRequest input) {
        return Response.status(201)
                .entity(carService.create(input))
                .build();
    }

    @PUT
    @Path("{id}")
    public CarResponse updateCar( 
            @PathParam("id") long id, 
            @NotNull(message = "Тело запроса обязательно") @Valid CarRequest input) {

        return carService.update(id, input);
    }

    @DELETE
    @Path("{id}")
    public void deleteCar(
            @PathParam("id") long id,
            @QueryParam("replacementId") Long replacement,
            @QueryParam("version") Long version) {

        carService.delete(id, replacement, version);
    }
}
