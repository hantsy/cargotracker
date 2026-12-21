package org.eclipse.cargotracker.application;

public class InvalidItineraryException extends IllegalArgumentException {

    public InvalidItineraryException(String trackingId) {
        super("Itinerary does not satisfy the route specification for cargo " + trackingId);
    }
}
