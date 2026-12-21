package org.eclipse.cargotracker.application;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import org.eclipse.cargotracker.domain.model.cargo.Itinerary;
import org.eclipse.cargotracker.domain.model.cargo.TrackingId;
import org.eclipse.cargotracker.domain.model.location.UnLocode;

import java.time.LocalDate;
import java.util.List;

/**
 * Cargo booking service.
 */
public interface BookingService {

    /**
     * Registers a new cargo in the tracking system, not yet routed.
     *
     * @throws LocationNotFoundException if the origin or destination is unknown
     */
    TrackingId bookNewCargo(
            @NotNull(message = "Origin is required")
            @Valid
            UnLocode origin,

            @NotNull(message = "Destination is required")
            @Valid
            UnLocode destination,

            @NotNull(message = "Deadline is required")
            @Future(message = "Deadline must be in the future")
            LocalDate arrivalDeadline
    );

    /**
     * Requests a list of itineraries describing possible routes for this cargo.
     *
     * @param trackingId Cargo tracking ID
     * @return possible itineraries, or an empty list if no routes match
     * @throws CargoNotFoundException if the tracking ID is unknown
     */
    List<Itinerary> requestPossibleRoutesForCargo(
            @NotNull(message = "Tracking ID is required")
            @Valid
            TrackingId trackingId
    );

    /**
     * Assigns an itinerary that satisfies the cargo's current route specification.
     *
     * @throws CargoNotFoundException if the tracking ID is unknown
     * @throws InvalidItineraryException if the itinerary does not satisfy the specification
     */
    void assignCargoToRoute(
            @NotNull(message = "Itinerary is required")
            @Valid
            Itinerary itinerary,
            @NotNull(message = "Tracking ID is required")
            @Valid
            TrackingId trackingId
    );

    /**
     * @throws CargoNotFoundException if the tracking ID is unknown
     * @throws LocationNotFoundException if the new destination is unknown
     */
    void changeDestination(
            @NotNull(message = "Tracking ID is required")
            @Valid
            TrackingId trackingId,

            @NotNull(message = "Destination is required")
            @Valid
            UnLocode unLocode
    );

    /** @throws CargoNotFoundException if the tracking ID is unknown */
    void changeDeadline(
            @NotNull(message = "Tracking ID is required")
            @Valid
            TrackingId trackingId,

            @NotNull(message = "Deadline is required")
            @Future(message = "Deadline must be in the future")
            LocalDate deadline
    );
}
