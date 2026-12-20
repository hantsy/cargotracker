package org.eclipse.cargotracker.interfaces.tracking;

import org.eclipse.cargotracker.application.util.DateUtil;
import org.eclipse.cargotracker.domain.model.cargo.Delivery;
import org.eclipse.cargotracker.domain.model.cargo.HandlingActivity;
import org.eclipse.cargotracker.domain.model.handling.HandlingEvent;

/**
 * Display text shared by the booking facade and the public tracking view.
 */
public final class TrackingText {
    private TrackingText() {
    }

    public static String status(Delivery delivery) {
        return switch (delivery.transportStatus()) {
            case IN_PORT -> "In port " + delivery.lastKnownLocation().getName();
            case ONBOARD_CARRIER -> "Onboard voyage " + delivery.currentVoyage().getVoyageNumber().number();
            case CLAIMED -> "Claimed";
            case NOT_RECEIVED -> "Not received";
            case UNKNOWN -> "Unknown";
        };
    }

    public static String eta(Delivery delivery) {
        var eta = delivery.estimatedTimeOfArrival();
        return eta == null ? "?" : DateUtil.toString(eta);
    }

    public static String nextActivity(HandlingActivity activity) {
        if (activity.isEmpty()) {
            return "";
        }

        String action = switch (activity.type()) {
            case LOAD -> "load cargo onto voyage " + activity.voyage().getVoyageNumber().number();
            case UNLOAD -> "unload cargo off of " + activity.voyage().getVoyageNumber().number();
            case RECEIVE -> "receive cargo";
            case CLAIM -> "claim cargo";
            case CUSTOMS -> "clear customs";
        };
        return "Next expected activity is to " + action + " in " + activity.location().getName();
    }

    public static String description(HandlingEvent event) {
        String action = switch (event.getType()) {
            case LOAD -> "Loaded onto voyage " + event.getVoyage().getVoyageNumber().number();
            case UNLOAD -> "Unloaded off voyage " + event.getVoyage().getVoyageNumber().number();
            case RECEIVE -> "Received";
            case CLAIM -> "Claimed";
            case CUSTOMS -> "Cleared customs";
        };
        return action + " in " + event.getLocation().getName();
    }
}
