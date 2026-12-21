package org.eclipse.cargotracker.interfaces.booking.web;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.eclipse.cargotracker.application.CargoNotFoundException;
import org.eclipse.cargotracker.interfaces.booking.facade.BookingServiceFacade;
import org.eclipse.cargotracker.interfaces.booking.facade.dto.CargoRouteDto;
import org.omnifaces.util.Messages;

/**
 * Handles viewing cargo details. Operates against a dedicated service facade, and could easily be
 * rewritten as a thick Swing client. Completely separated from the domain layer, unlike the
 * tracking user interface.
 *
 * <p>In order to successfully keep the domain model shielded from user interface considerations,
 * this approach is generally preferred to the one taken in the tracking controller. However, there
 * is never any one perfect solution for all situations, so we've chosen to demonstrate two
 * polarized ways to build user interfaces.
 */
@Named
@RequestScoped
public class CargoDetails {

    private String trackingId;
    private CargoRouteDto cargo;
    @Inject
    private BookingServiceFacade bookingServiceFacade;

    public String getTrackingId() {
        return trackingId;
    }

    public void setTrackingId(String trackingId) {
        this.trackingId = trackingId;
    }

    public CargoRouteDto getCargo() {
        return cargo;
    }

    public String load() {
        try {
            cargo = bookingServiceFacade.loadCargoForRouting(trackingId);
            return null;
        } catch (CargoNotFoundException e) {
            return cargoNotFound(trackingId);
        }
    }

    static String cargoNotFound(String trackingId) {
        Messages.addFlashGlobalError("Cargo with tracking ID: {0} not found.", trackingId);
        return "dashboard.xhtml?faces-redirect=true";
    }
}
