package org.eclipse.cargotracker.interfaces.handling.mobile;

import jakarta.faces.model.SelectItem;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.eclipse.cargotracker.application.ApplicationEvents;
import org.eclipse.cargotracker.domain.model.cargo.Cargo;
import org.eclipse.cargotracker.domain.model.cargo.CargoRepository;
import org.eclipse.cargotracker.domain.model.cargo.TrackingId;
import org.eclipse.cargotracker.domain.model.cargo.TransportStatus;
import org.eclipse.cargotracker.domain.model.handling.HandlingEvent;
import org.eclipse.cargotracker.domain.model.location.Location;
import org.eclipse.cargotracker.domain.model.location.LocationRepository;
import org.eclipse.cargotracker.domain.model.location.UnLocode;
import org.eclipse.cargotracker.domain.model.voyage.Voyage;
import org.eclipse.cargotracker.domain.model.voyage.VoyageNumber;
import org.eclipse.cargotracker.domain.model.voyage.VoyageRepository;
import org.eclipse.cargotracker.interfaces.handling.HandlingEventRegistrationAttempt;
import org.omnifaces.util.Messages;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Named
@ViewScoped
public class EventLogger implements Serializable {

    private static final long serialVersionUID = 1L;

    @Inject
    private CargoRepository cargoRepository;

    @Inject
    private LocationRepository locationRepository;

    @Inject
    private VoyageRepository voyageRepository;

    @Inject
    private ApplicationEvents applicationEvents;

    private List<SelectItem> trackingIds;
    private List<SelectItem> locations;
    private List<SelectItem> voyages;

    private String trackingId;
    private String location;
    private String eventType;
    private String voyageNumber;
    private LocalDateTime completionTime;

    public String getTrackingId() {
        return trackingId;
    }

    public void setTrackingId(String trackingId) {
        this.trackingId = trackingId;
    }

    public List<SelectItem> getTrackingIds() {
        return trackingIds;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public List<SelectItem> getLocations() {
        return locations;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getVoyageNumber() {
        return voyageNumber;
    }

    public void setVoyageNumber(String voyageNumber) {
        this.voyageNumber = voyageNumber;
    }

    public List<SelectItem> getVoyages() {
        return voyages;
    }

    public LocalDateTime getCompletionTime() {
        return completionTime;
    }

    public void setCompletionTime(LocalDateTime completionTime) {
        this.completionTime = completionTime;
    }

    public void init() {
        List<Cargo> cargos = cargoRepository.findAll();

        trackingIds = new ArrayList<>(cargos.size());
        for (Cargo cargo : cargos) {
            // List only routed cargo that is not claimed yet.
            if (!cargo.getItinerary().legs().isEmpty()
                    && !(cargo.getDelivery().transportStatus().sameValueAs(TransportStatus.CLAIMED))) {
                String trackingId = cargo.getTrackingId().id();
                trackingIds.add(new SelectItem(trackingId, trackingId));
            }
        }

        List<Location> locations = locationRepository.findAll();

        this.locations = new ArrayList<>(locations.size());
        for (Location location : locations) {
            String locationCode = location.getUnLocode().unlocode();
            this.locations.add(
                    new SelectItem(locationCode, location.getName() + " (" + locationCode + ")"));
        }

        List<Voyage> voyages = voyageRepository.findAll();

        this.voyages = new ArrayList<>(voyages.size());
        for (Voyage voyage : voyages) {
            this.voyages.add(
                    new SelectItem(
                            voyage.getVoyageNumber().number(),
                            voyage.getVoyageNumber().number()
                    )
            );
        }
    }

    public void submit() {
        HandlingEvent.Type type = HandlingEvent.Type.valueOf(eventType);
        if (type.requiresVoyage() && (voyageNumber == null || voyageNumber.isBlank())) {
            Messages.addGlobalError("Select a voyage for LOAD and UNLOAD events.");
            return;
        }

        HandlingEventRegistrationAttempt attempt = new HandlingEventRegistrationAttempt(
                LocalDateTime.now(),
                completionTime,
                new TrackingId(trackingId),
                type.requiresVoyage() ? new VoyageNumber(voyageNumber) : null,
                type,
                new UnLocode(location)
        );

        applicationEvents.receivedHandlingEventRegistrationAttempt(attempt);

        Messages.addGlobalInfo("Event submitted");
    }
}
