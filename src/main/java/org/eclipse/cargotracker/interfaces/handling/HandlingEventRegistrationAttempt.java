package org.eclipse.cargotracker.interfaces.handling;

import org.eclipse.cargotracker.application.util.DateUtil;
import org.eclipse.cargotracker.domain.model.cargo.TrackingId;
import org.eclipse.cargotracker.domain.model.handling.HandlingEvent;
import org.eclipse.cargotracker.domain.model.location.UnLocode;
import org.eclipse.cargotracker.domain.model.voyage.VoyageNumber;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * This is a simple transfer object for passing incoming handling event registration attempts to the
 * proper registration procedure.
 *
 * <p>It is used as a message queue element.
 */
public record HandlingEventRegistrationAttempt(LocalDateTime registrationTime,
                                               LocalDateTime completionTime,
                                               TrackingId trackingId,
                                               VoyageNumber voyageNumber,
                                               HandlingEvent.Type type,
                                               UnLocode unLocode) implements Serializable {

    /** Parse the fields shared by the REST and CSV adapters before submitting to JMS. */
    public static HandlingEventRegistrationAttempt parse(String completionTime, String trackingId,
                                                          String voyageNumber, String unLocode, String eventType) {
        var type = HandlingEvent.Type.valueOf(eventType);
        boolean hasVoyage = voyageNumber != null && !voyageNumber.isBlank();
        if (type.requiresVoyage() != hasVoyage) {
            throw new IllegalArgumentException("A voyage must be provided only for LOAD and UNLOAD");
        }

        return new HandlingEventRegistrationAttempt(
                LocalDateTime.now(),
                DateUtil.toDateTime(completionTime),
                new TrackingId(trackingId),
                hasVoyage ? new VoyageNumber(voyageNumber) : null,
                type,
                new UnLocode(unLocode));
    }
}
