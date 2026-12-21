package org.eclipse.cargotracker.infrastructure.routing;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.cargotracker.application.LocationNotFoundException;
import org.eclipse.cargotracker.application.VoyageNotFoundException;
import org.eclipse.cargotracker.domain.model.cargo.Itinerary;
import org.eclipse.cargotracker.domain.model.cargo.Leg;
import org.eclipse.cargotracker.domain.model.cargo.RouteSpecification;
import org.eclipse.cargotracker.domain.model.location.LocationRepository;
import org.eclipse.cargotracker.domain.model.location.UnLocode;
import org.eclipse.cargotracker.domain.model.voyage.VoyageNumber;
import org.eclipse.cargotracker.domain.model.voyage.VoyageRepository;
import org.eclipse.cargotracker.domain.service.RoutingService;
import org.eclipse.cargotracker.infrastructure.routing.client.GraphTraversalResourceClient;
import org.eclipse.pathfinder.api.TransitEdge;
import org.eclipse.pathfinder.api.TransitPath;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Our end of the routing service. This is basically a data model translation layer between our
 * domain model and the API put forward by the routing team, which operates in a different context
 * from us.
 */
@ApplicationScoped
@Transactional
public class ExternalRoutingService implements RoutingService {

    private static final Logger LOGGER = Logger.getLogger(ExternalRoutingService.class.getName());

    private LocationRepository locationRepository;
    private VoyageRepository voyageRepository;
    private GraphTraversalResourceClient graphTraversalResource;

    // reserved by CDI.
    public ExternalRoutingService() {
    }

    @Inject
    public ExternalRoutingService(
            LocationRepository locationRepository,
            VoyageRepository voyageRepository,
            GraphTraversalResourceClient graphTraversalResource) {
        this.locationRepository = locationRepository;
        this.voyageRepository = voyageRepository;
        this.graphTraversalResource = graphTraversalResource;
    }


    @Override
    public List<Itinerary> fetchRoutesForSpecification(RouteSpecification routeSpecification) {
        // The RouteSpecification is picked apart and adapted to the external API.
        String origin = routeSpecification.origin().getUnLocode().unlocode();
        String destination = routeSpecification.destination().getUnLocode().unlocode();

        List<TransitPath> transitPaths = this.graphTraversalResource.findShortestPath(origin, destination);

        // The returned result is then translated back into our domain model.
        List<Itinerary> itineraries = new ArrayList<>();

        // Use the specification to safe-guard against invalid itineraries
        transitPaths.stream()
                .map(this::toItinerary)
                .forEach(
                        itinerary -> {
                            if (routeSpecification.isSatisfiedBy(itinerary)) {
                                itineraries.add(itinerary);
                            } else {
                                LOGGER.log(
                                        Level.FINE,
                                        "Received itinerary that did not satisfy the route specification: {0}",
                                        itinerary);
                            }
                        });

        return itineraries;
    }

    private Itinerary toItinerary(TransitPath transitPath) {
        List<Leg> legs =
                transitPath.transitEdges().stream()
                        .map(this::toLeg)
                        .toList();
        return new Itinerary(legs);
    }

    private Leg toLeg(TransitEdge edge) {
        return new Leg(
                voyageRepository.find(new VoyageNumber(edge.voyageNumber()))
                        .orElseThrow(() -> new VoyageNotFoundException(edge.voyageNumber())),
                locationRepository.find(new UnLocode(edge.fromUnLocode()))
                        .orElseThrow(() -> new LocationNotFoundException(edge.fromUnLocode())),
                locationRepository.find(new UnLocode(edge.toUnLocode()))
                        .orElseThrow(() -> new LocationNotFoundException(edge.toUnLocode())),
                edge.fromDate(),
                edge.toDate());
    }
}
