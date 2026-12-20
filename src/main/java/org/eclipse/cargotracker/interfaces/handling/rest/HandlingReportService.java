package org.eclipse.cargotracker.interfaces.handling.rest;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;
import org.eclipse.cargotracker.application.ApplicationEvents;
import org.eclipse.cargotracker.interfaces.handling.HandlingEventRegistrationAttempt;

import java.time.format.DateTimeParseException;
import java.util.Map;

import static jakarta.ws.rs.core.Response.accepted;
import static jakarta.ws.rs.core.Response.status;

/**
 * This REST end-point implementation performs basic validation and parsing of incoming data, and in
 * case of a valid registration attempt, sends an asynchronous message with the information to the
 * handling event registration system for proper registration.
 */
@RequestScoped
@Path("handling")
public class HandlingReportService {
    private ApplicationEvents applicationEvents;

    // No-arg constructor required by CDI
    public HandlingReportService() {
    }

    @Inject
    public HandlingReportService(ApplicationEvents applicationEvents) {
        this.applicationEvents = applicationEvents;
    }

    @POST
    @Path("reports")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response submitReport(@NotNull @Valid HandlingReport handlingReport) {
        HandlingEventRegistrationAttempt attempt;
        try {
            attempt = HandlingEventRegistrationAttempt.parse(
                    handlingReport.completionTime(), handlingReport.trackingId(),
                    handlingReport.voyageNumber(), handlingReport.unLocode(), handlingReport.eventType());
        } catch (IllegalArgumentException | DateTimeParseException e) {
            return status(Status.BAD_REQUEST)
                    .type(MediaType.APPLICATION_JSON_TYPE)
                    .entity(Map.of("error", "Invalid completion time, tracking ID, location, event type or voyage."))
                    .build();
        }

        applicationEvents.receivedHandlingEventRegistrationAttempt(attempt);
        return accepted().build();
    }
}
