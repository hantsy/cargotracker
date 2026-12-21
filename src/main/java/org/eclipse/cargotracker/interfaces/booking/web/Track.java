package org.eclipse.cargotracker.interfaces.booking.web;

import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.eclipse.cargotracker.application.CargoNotFoundException;
import org.eclipse.cargotracker.interfaces.booking.facade.BookingServiceFacade;
import org.eclipse.cargotracker.interfaces.booking.facade.dto.CargoStatusDto;
import org.omnifaces.util.Messages;

import java.io.Serializable;

/**
 * Handles tracking cargo. Operates against a dedicated service facade, and could easily be
 * rewritten as a thick Swing client. Completely separated from the domain layer, unlike the public
 * tracking user interface.
 *
 * <p>In order to successfully keep the domain model shielded from user interface considerations,
 * this approach is generally preferred to the one taken in the public tracking controller. However,
 * there is never any one perfect solution for all situations, so we've chosen to demonstrate two
 * polarized ways to build user interfaces.
 */
@Named("adminTrack")
@ViewScoped
public class Track implements Serializable {

    private static final long serialVersionUID = 1L;

    @Inject
    private BookingServiceFacade bookingServiceFacade;

    private String trackingId;
    private CargoStatusDto cargo;

    public String getTrackingId() {
        return trackingId;
    }

    public void setTrackingId(String trackingId) {
        this.trackingId = trackingId;
    }

    public CargoStatusDto getCargo() {
        return this.cargo;
    }

    public void onTrackById() {
        try {
            cargo = bookingServiceFacade.loadCargoForTracking(trackingId);
        } catch (CargoNotFoundException e) {
            cargo = null;
            Messages.addGlobalError("Cargo with tracking ID: {0} not found.", trackingId);
        }
    }
}
