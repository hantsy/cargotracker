package org.eclipse.cargotracker.application;

import org.eclipse.cargotracker.application.internal.DefaultBookingService;
import org.eclipse.cargotracker.domain.model.cargo.Cargo;
import org.eclipse.cargotracker.domain.model.cargo.CargoRepository;
import org.eclipse.cargotracker.domain.model.cargo.Itinerary;
import org.eclipse.cargotracker.domain.model.cargo.Leg;
import org.eclipse.cargotracker.domain.model.cargo.RouteSpecification;
import org.eclipse.cargotracker.domain.model.cargo.TrackingId;
import org.eclipse.cargotracker.domain.model.location.LocationRepository;
import org.eclipse.cargotracker.domain.model.location.SampleLocations;
import org.eclipse.cargotracker.domain.model.voyage.SampleVoyages;
import org.eclipse.cargotracker.domain.service.RoutingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class BookingServiceTest {

    private final CargoRepository cargoRepository = mock(CargoRepository.class);
    private final LocationRepository locationRepository = mock(LocationRepository.class);
    private final RoutingService routingService = mock(RoutingService.class);
    private final TrackingId trackingId = new TrackingId("ABC123");
    private final LocalDate deadline = LocalDate.now().plusDays(10);
    private DefaultBookingService service;
    private Cargo cargo;

    @BeforeEach
    public void setUp() {
        service = new DefaultBookingService(cargoRepository, locationRepository, routingService);
        cargo =
                new Cargo(
                        trackingId,
                        RouteSpecification.of(
                                SampleLocations.STOCKHOLM, SampleLocations.MELBOURNE, deadline));
    }

    @Test
    public void testBookNewCargo() {
        when(cargoRepository.nextTrackingId()).thenReturn(trackingId);
        when(locationRepository.find(SampleLocations.STOCKHOLM.getUnLocode()))
                .thenReturn(SampleLocations.STOCKHOLM);
        when(locationRepository.find(SampleLocations.MELBOURNE.getUnLocode()))
                .thenReturn(SampleLocations.MELBOURNE);

        TrackingId booked =
                service.bookNewCargo(
                        SampleLocations.STOCKHOLM.getUnLocode(),
                        SampleLocations.MELBOURNE.getUnLocode(),
                        deadline);

        ArgumentCaptor<Cargo> stored = ArgumentCaptor.forClass(Cargo.class);
        verify(cargoRepository).store(stored.capture());

        assertThat(booked).isEqualTo(trackingId);
        assertThat(stored.getValue().getTrackingId()).isEqualTo(trackingId);
        assertThat(stored.getValue().getOrigin()).isEqualTo(SampleLocations.STOCKHOLM);
        assertThat(stored.getValue().getRouteSpecification().destination())
                .isEqualTo(SampleLocations.MELBOURNE);
        assertThat(stored.getValue().getRouteSpecification().arrivalDeadline()).isEqualTo(deadline);
    }

    @Test
    public void testRequestPossibleRoutesForMissingCargo() {
        when(cargoRepository.find(trackingId)).thenReturn(null);

        List<Itinerary> routes = service.requestPossibleRoutesForCargo(trackingId);

        assertThat(routes).isEmpty();
        verify(routingService, never()).fetchRoutesForSpecification(any());
    }

    @Test
    public void testRequestPossibleRoutesForCargo() {
        Itinerary itinerary = itinerary();
        when(cargoRepository.find(trackingId)).thenReturn(cargo);
        when(routingService.fetchRoutesForSpecification(cargo.getRouteSpecification()))
                .thenReturn(List.of(itinerary));

        List<Itinerary> routes = service.requestPossibleRoutesForCargo(trackingId);

        assertThat(routes).containsExactly(itinerary);
    }

    @Test
    public void testAssignCargoToRoute() {
        Itinerary itinerary = itinerary();
        when(cargoRepository.find(trackingId)).thenReturn(cargo);

        service.assignCargoToRoute(itinerary, trackingId);

        assertThat(cargo.getItinerary()).isEqualTo(itinerary);
        verify(cargoRepository).store(cargo);
    }

    @Test
    public void testChangeDestination() {
        when(cargoRepository.find(trackingId)).thenReturn(cargo);
        when(locationRepository.find(SampleLocations.TOKYO.getUnLocode()))
                .thenReturn(SampleLocations.TOKYO);

        service.changeDestination(trackingId, SampleLocations.TOKYO.getUnLocode());

        assertThat(cargo.getRouteSpecification().destination()).isEqualTo(SampleLocations.TOKYO);
        assertThat(cargo.getRouteSpecification().arrivalDeadline()).isEqualTo(deadline);
        verify(cargoRepository).store(cargo);
    }

    @Test
    public void testChangeDeadline() {
        LocalDate newDeadline = deadline.plusDays(5);
        when(cargoRepository.find(trackingId)).thenReturn(cargo);

        service.changeDeadline(trackingId, newDeadline);

        assertThat(cargo.getRouteSpecification().arrivalDeadline()).isEqualTo(newDeadline);
        assertThat(cargo.getRouteSpecification().destination()).isEqualTo(SampleLocations.MELBOURNE);
        verify(cargoRepository).store(cargo);
    }

    private Itinerary itinerary() {
        LocalDateTime loadTime = LocalDateTime.now().plusDays(1);
        return new Itinerary(
                List.of(
                        new Leg(
                                SampleVoyages.CM001,
                                SampleLocations.STOCKHOLM,
                                SampleLocations.HAMBURG,
                                loadTime,
                                loadTime.plusDays(1)),
                        new Leg(
                                SampleVoyages.CM001,
                                SampleLocations.HAMBURG,
                                SampleLocations.MELBOURNE,
                                loadTime.plusDays(2),
                                loadTime.plusDays(4))));
    }
}
