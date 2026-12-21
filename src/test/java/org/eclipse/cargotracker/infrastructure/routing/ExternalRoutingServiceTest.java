package org.eclipse.cargotracker.infrastructure.routing;

import org.eclipse.cargotracker.application.LocationNotFoundException;
import org.eclipse.cargotracker.application.VoyageNotFoundException;
import org.eclipse.cargotracker.domain.model.cargo.Cargo;
import org.eclipse.cargotracker.domain.model.cargo.Itinerary;
import org.eclipse.cargotracker.domain.model.cargo.Leg;
import org.eclipse.cargotracker.domain.model.cargo.RouteSpecification;
import org.eclipse.cargotracker.domain.model.cargo.TrackingId;
import org.eclipse.cargotracker.domain.model.location.Location;
import org.eclipse.cargotracker.domain.model.location.LocationRepository;
import org.eclipse.cargotracker.domain.model.location.SampleLocations;
import org.eclipse.cargotracker.domain.model.location.UnLocode;
import org.eclipse.cargotracker.domain.model.voyage.SampleVoyages;
import org.eclipse.cargotracker.domain.model.voyage.VoyageNumber;
import org.eclipse.cargotracker.domain.model.voyage.VoyageRepository;
import org.eclipse.cargotracker.infrastructure.routing.client.GraphTraversalResourceClient;
import org.eclipse.pathfinder.api.TransitEdge;
import org.eclipse.pathfinder.api.TransitPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

public class ExternalRoutingServiceTest {

    private final VoyageRepository voyageRepository = mock(VoyageRepository.class);
    private final LocationRepository locationRepository = mock(LocationRepository.class);
    private final GraphTraversalResourceClient graphTraversalResourceClient =
            mock(GraphTraversalResourceClient.class);
    private ExternalRoutingService externalRoutingService;

    @BeforeEach
    public void setUp() {
        this.externalRoutingService =
                new ExternalRoutingService(
                        locationRepository, voyageRepository, graphTraversalResourceClient);
    }

    @Test
    void reportsUnknownReferencesReturnedByThePathfinder() {
        var start = LocalDateTime.now();
        var spec = RouteSpecification.of(SampleLocations.HONGKONG, SampleLocations.HELSINKI,
                start.toLocalDate().plusDays(5));
        var edge = new TransitEdge("CM002", "CNHKG", "FIHEL", start, start.plusDays(1));
        when(graphTraversalResourceClient.findShortestPath(anyString(), anyString()))
                .thenReturn(List.of(new TransitPath(List.of(edge))));

        assertThatExceptionOfType(VoyageNotFoundException.class)
                .isThrownBy(() -> externalRoutingService.fetchRoutesForSpecification(spec))
                .withMessageContaining("CM002");

        when(voyageRepository.find(new VoyageNumber("CM002"))).thenReturn(Optional.of(SampleVoyages.CM002));
        when(locationRepository.find(new UnLocode("CNHKG"))).thenReturn(Optional.of(SampleLocations.HONGKONG));
        assertThatExceptionOfType(LocationNotFoundException.class)
                .isThrownBy(() -> externalRoutingService.fetchRoutesForSpecification(spec))
                .withMessageContaining("FIHEL");
    }

    @Test
    public void testCalculatePossibleRoutes() {
        TrackingId trackingId = new TrackingId("ABC");
        RouteSpecification routeSpecification =
                RouteSpecification.of(
                        SampleLocations.HONGKONG, SampleLocations.HELSINKI, LocalDate.now());
        Cargo cargo = new Cargo(trackingId, routeSpecification);

        when(voyageRepository.find(any(VoyageNumber.class))).thenReturn(Optional.of(SampleVoyages.CM002));
        when(locationRepository.find(SampleLocations.HONGKONG.getUnLocode()))
                .thenReturn(Optional.of(SampleLocations.HONGKONG));
        when(locationRepository.find(SampleLocations.CHICAGO.getUnLocode()))
                .thenReturn(Optional.of(SampleLocations.CHICAGO));
        when(locationRepository.find(SampleLocations.HELSINKI.getUnLocode()))
                .thenReturn(Optional.of(SampleLocations.HELSINKI));
        when(graphTraversalResourceClient.findShortestPath(anyString(), anyString()))
                .thenReturn(
                        List.of(
                                new TransitPath(
                                        List.of(
                                                new TransitEdge(
                                                        "CM002",
                                                        SampleLocations.HONGKONG
                                                                .getUnLocode()
                                                                .unlocode(),
                                                        SampleLocations.CHICAGO
                                                                .getUnLocode()
                                                                .unlocode(),
                                                        LocalDateTime.now().plusDays(1),
                                                        LocalDateTime.now().plusDays(10)),
                                                new TransitEdge(
                                                        "CM002",
                                                        SampleLocations.CHICAGO
                                                                .getUnLocode()
                                                                .unlocode(),
                                                        SampleLocations.HELSINKI
                                                                .getUnLocode()
                                                                .unlocode(),
                                                        LocalDateTime.now().plusDays(11),
                                                        LocalDateTime.now().plusDays(30))))));

        List<Itinerary> candidates =
                externalRoutingService.fetchRoutesForSpecification(routeSpecification);
        assertThat(candidates).isNotNull();

        for (Itinerary itinerary : candidates) {
            List<Leg> legs = itinerary.legs();
            assertThat(legs).isNotNull();
            assertThat(legs).isNotEmpty();

            // Cargo origin and start of first leg should match
            assertThat(legs.get(0).getLoadLocation()).isEqualTo(cargo.getOrigin());

            // Cargo final destination and last leg stop should match
            Location lastLegStop = legs.get(legs.size() - 1).getUnloadLocation();
            assertThat(lastLegStop).isEqualTo(cargo.getRouteSpecification().destination());

            // Assert that all legs are connected
            for (int i = 0; i < legs.size() - 1; i++) {
                assertThat(legs.get(i + 1).getLoadLocation()).isEqualTo(legs.get(i).getUnloadLocation());
            }
        }

        verify(graphTraversalResourceClient, times(1)).findShortestPath(anyString(), anyString());
        verify(voyageRepository, atLeastOnce()).find(any(VoyageNumber.class));
        verify(locationRepository, atLeastOnce()).find(any(UnLocode.class));

        verifyNoMoreInteractions(
                voyageRepository, locationRepository, graphTraversalResourceClient);
    }
}
