package org.eclipse.cargotracker.interfaces.tracking.web;

import org.eclipse.cargotracker.application.util.DateUtil;
import org.eclipse.cargotracker.domain.model.cargo.Cargo;
import org.eclipse.cargotracker.domain.model.handling.HandlingEvent;
import org.eclipse.cargotracker.interfaces.tracking.TrackingText;

import java.util.List;

/**
 * View adapter for displaying a cargo in a tracking context.
 */
public class CargoTrackingViewAdapter {

    private final Cargo cargo;
    private final List<HandlingEventViewAdapter> events;

    public CargoTrackingViewAdapter(Cargo cargo, List<HandlingEvent> handlingEvents) {
        this.cargo = cargo;
        this.events = handlingEvents.stream().map(HandlingEventViewAdapter::new).toList();
    }

    public String getTrackingId() {
        return cargo.getTrackingId().id();
    }

    public String getOriginName() {
        return cargo.getRouteSpecification().origin().getName();
    }

    public String getOriginCode() {
        return cargo.getRouteSpecification().origin().getUnLocode().unlocode();
    }

    public String getDestinationName() {
        return cargo.getRouteSpecification().destination().getName();
    }

    public String getDestinationCode() {
        return cargo.getRouteSpecification().destination().getUnLocode().unlocode();
    }

    public String getLastKnownLocationName() {
        return cargo.getDelivery()
                .lastKnownLocation()
                .getUnLocode()
                .unlocode()
                .equals("XXXXX")
                ? "Unknown"
                : cargo.getDelivery().lastKnownLocation().getName();
    }

    public String getLastKnownLocationCode() {
        return cargo.getDelivery().lastKnownLocation().getUnLocode().unlocode();
    }

    public String getStatusCode() {
        if (cargo.getItinerary().legs().isEmpty()) {
            return "NOT_ROUTED";
        }

        if (cargo.getDelivery().unloadedAtDestination()) {
            return "AT_DESTINATION";
        }

        if (cargo.getDelivery().misdirected()) {
            return "MISDIRECTED";
        }

        return cargo.getDelivery().transportStatus().name();
    }

    /**
     * @return A readable string describing the cargo status.
     */
    public String getStatusText() {
        return TrackingText.status(cargo.getDelivery());
    }

    public boolean isMisdirected() {
        return cargo.getDelivery().misdirected();
    }

    public String getEta() {
        return TrackingText.eta(cargo.getDelivery());
    }

    public String getNextExpectedActivity() {
        return TrackingText.nextActivity(cargo.getDelivery().nextExpectedActivity());
    }

    public List<HandlingEventViewAdapter> getEvents() {
        return events;
    }

    /**
     * Handling event view adapter component.
     */
    public class HandlingEventViewAdapter {

        private final HandlingEvent handlingEvent;

        private final boolean expected;

        public HandlingEventViewAdapter(HandlingEvent handlingEvent) {
            this.handlingEvent = handlingEvent;
            // Evaluate while the itinerary's lazy legs are still available.
            this.expected = cargo.getItinerary().isExpected(handlingEvent);
        }

        public String getTime() {
            return DateUtil.toString(handlingEvent.getCompletionTime());
        }

        public boolean isExpected() {
            return expected;
        }

        public String getDescription() {
            return TrackingText.description(handlingEvent);
        }
    }
}
