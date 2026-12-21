package org.eclipse.cargotracker.interfaces.booking.web;

import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.eclipse.cargotracker.application.CargoNotFoundException;
import org.eclipse.cargotracker.application.InvalidItineraryException;
import org.eclipse.cargotracker.application.LocationNotFoundException;
import org.eclipse.cargotracker.application.VoyageNotFoundException;
import org.eclipse.cargotracker.interfaces.booking.facade.BookingServiceFacade;
import org.eclipse.cargotracker.interfaces.booking.facade.dto.RouteCandidateDto;
import org.omnifaces.util.Messages;

import java.io.Serializable;
import java.util.List;

/**
 * Handles itinerary selection. Operates against a dedicated service facade, and could easily be
 * rewritten as a thick Swing client. Completely separated from the domain layer, unlike the
 * tracking user interface.
 *
 * <p>In order to successfully keep the domain model shielded from user interface considerations,
 * this approach is generally preferred to the one taken in the tracking controller. However, there
 * is never any one perfect solution for all situations, so we've chosen to demonstrate two
 * polarized ways to build user interfaces.
 */
@Named
@ViewScoped
public class ItinerarySelection implements Serializable {

    private static final long serialVersionUID = 1L;
    private List<RouteCandidateDto> routeCandidates;
    private String trackingId;
    @Inject
    private BookingServiceFacade bookingServiceFacade;

    public List<RouteCandidateDto> getRouteCandidates() {
        return routeCandidates;
    }

    public String getTrackingId() {
        return trackingId;
    }

    public void setTrackingId(String trackingId) {
        this.trackingId = trackingId;
    }

    public String load() {
        try {
            routeCandidates = bookingServiceFacade.requestPossibleRoutesForCargo(trackingId);
            return null;
        } catch (CargoNotFoundException e) {
            return CargoDetails.cargoNotFound(trackingId);
        } catch (LocationNotFoundException | VoyageNotFoundException e) {
            Messages.addFlashGlobalError("Cannot load routes. {0}", e.getMessage());
            return "show.xhtml?faces-redirect=true&trackingId=" + trackingId;
        }
    }

    public String assignItinerary(int routeIndex) {
        RouteCandidateDto route = routeCandidates.get(routeIndex);
        try {
            bookingServiceFacade.assignCargoToRoute(trackingId, route);
        } catch (CargoNotFoundException e) {
            return CargoDetails.cargoNotFound(trackingId);
        } catch (InvalidItineraryException | LocationNotFoundException | VoyageNotFoundException e) {
            Messages.addGlobalWarn("This route is no longer valid. Review the updated options.");
            return load();
        }

        return "show.xhtml?faces-redirect=true&trackingId=" + trackingId;
    }
}
