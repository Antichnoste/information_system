package org.example.lab.controller;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.FormParam;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.EntityPart;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.example.lab.dto.ImportHistoryPageResponse;
import org.example.lab.exception.GlobalExceptionHandler;
import org.example.lab.model.ImportHistory;
import org.example.lab.service.ImportService;

@Path("imports")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class ImportController {
    @Context
    HttpServletRequest request;
    @Inject
    ImportService imports;

    @GET
    public ImportHistoryPageResponse history(
            @DefaultValue("0") @QueryParam("page") int page,
            @DefaultValue("10") @QueryParam("size") int size) {
        return imports.history(username(), page, size);
    }

    @GET
    @Path("{id}/file")
    public Response download(@PathParam("id") int id) throws Exception {
        ImportService.Download file = imports.download(username(), id);
        String filename = URLEncoder.encode(file.filename(), StandardCharsets.UTF_8)
                .replace("+", "%20")
                .replace("*", "%2A");
        return Response.ok(file.bytes(), MediaType.APPLICATION_JSON)
                .header(
                    "Content-Disposition",
                    "attachment; filename*=UTF-8''" + filename)
                .build();
    }

    @POST
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    public Response upload(@FormParam("file") EntityPart file) throws Exception {
        String username = username();
        String filename = file == null ? null : file.getFileName().orElse("import.json");
        ImportHistory history = imports.upload(username, filename, file == null ? null : file.getContent());
        return Response.status(201)
                .entity(Map.of("id", history.id, "addedCount", history.addedCount))
                .build();
    }

    private String username() {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute("username") instanceof String username)) {
            throw new WebApplicationException(GlobalExceptionHandler.response(401, "Войдите в систему"));
        }
        return username;
    }
}
