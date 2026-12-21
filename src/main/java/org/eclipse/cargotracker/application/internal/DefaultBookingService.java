package org.eclipse.cargotracker.application.internal;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.cargotracker.application.BookingService;
import org.eclipse.cargotracker.application.CargoNotFoundException;
import org.eclipse.cargotracker.application.InvalidItineraryException;
import org.eclipse.cargotracker.application.LocationNotFoundException;
import org.eclipse.cargotracker.domain.model.cargo.Cargo;
import org.eclipse.cargotracker.domain.model.cargo.CargoRepository;
import org.eclipse.cargotracker.domain.model.cargo.Itinerary;
import org.eclipse.cargotracker.domain.model.cargo.RouteSpecification;
import org.eclipse.cargotracker.domain.model.cargo.TrackingId;
import org.eclipse.cargotracker.domain.model.location.Location;
import org.eclipse.cargotracker.domain.model.location.LocationRepository;
import org.eclipse.cargotracker.domain.model.location.UnLocode;
import org.eclipse.cargotracker.domain.service.RoutingService;

import java.time.LocalDate;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

@ApplicationScoped
@Transactional
public class DefaultBookingService implements BookingService {

    private static final Logger LOGGER = Logger.getLogger(DefaultBookingService.class.getName());

    private CargoRepository cargoRepository;
    private LocationRepository locationRepository;
    private RoutingService routingService;

    // No-arg constructor required by CDI
    public DefaultBookingService() {
    }

    @Inject
    public DefaultBookingService(
            CargoRepository cargoRepository,
            LocationRepository locationRepository,
            RoutingService routingService) {
        this.cargoRepository = cargoRepository;
        this.locationRepository = locationRepository;
        this.routingService = routingService;
    }

    @Override
    public TrackingId bookNewCargo(
            UnLocode originUnLocode, UnLocode destinationUnLocode, LocalDate arrivalDeadline) {
        TrackingId trackingId = cargoRepository.nextTrackingId();
        Location origin = requireLocation(originUnLocode);
        Location destination = requireLocation(destinationUnLocode);
        RouteSpecification routeSpecification = RouteSpecification.of(origin, destination, arrivalDeadline);

        Cargo cargo = new Cargo(trackingId, routeSpecification);

        cargoRepository.store(cargo);
        LOGGER.log(
                Level.INFO,
                "Booked new cargo with tracking ID {0}",
                cargo.getTrackingId().id());

        return cargo.getTrackingId();
    }

    @Override
    public List<Itinerary> requestPossibleRoutesForCargo(TrackingId trackingId) {
        return cargoRepository.find(trackingId)
                .map(Cargo::getRouteSpecification)
                .map(routingService::fetchRoutesForSpecification)
                .orElseGet(List::of);
    }

    @Override
    public void assignCargoToRoute(Itinerary itinerary, TrackingId trackingId) {
        Cargo cargo = requireCargo(trackingId);
        if (!cargo.getRouteSpecification().isSatisfiedBy(itinerary)) {
            throw new InvalidItineraryException(trackingId.id());
        }

        cargo.assignToRoute(itinerary);
        cargoRepository.store(cargo);

        LOGGER.log(Level.INFO, "Assigned cargo {0} to new route", trackingId);
    }

    @Override
    public void changeDestination(TrackingId trackingId, UnLocode unLocode) {
        Cargo cargo = requireCargo(trackingId);
        Location newDestination = requireLocation(unLocode);

        RouteSpecification routeSpecification = RouteSpecification.of(
                cargo.getOrigin(),
                newDestination,
                cargo.getRouteSpecification().arrivalDeadline()
        );

        cargo.specifyNewRoute(routeSpecification);

        cargoRepository.store(cargo);

        LOGGER.log(
                Level.INFO,
                "Changed destination for cargo {0} to {1}",
                new Object[]{trackingId, routeSpecification.destination()});
    }

    @Override
    public void changeDeadline(TrackingId trackingId, LocalDate newDeadline) {
        Cargo cargo = requireCargo(trackingId);

        RouteSpecification routeSpecification = RouteSpecification.of(
                cargo.getOrigin(),
                cargo.getRouteSpecification().destination(),
                newDeadline
        );
        cargo.specifyNewRoute(routeSpecification);

        cargoRepository.store(cargo);

        LOGGER.log(
                Level.INFO,
                "Changed deadline for cargo {0} to {1}",
                new Object[]{trackingId, newDeadline});
    }

    private Cargo requireCargo(TrackingId trackingId) {
        return cargoRepository.find(trackingId)
                .orElseThrow(() -> new CargoNotFoundException(trackingId.id()));
    }

    private Location requireLocation(UnLocode code) {
        return locationRepository.find(code)
                .orElseThrow(() -> new LocationNotFoundException(code.unlocode()));
    }
}