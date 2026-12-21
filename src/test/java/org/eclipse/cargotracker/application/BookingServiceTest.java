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
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class BookingServiceTest {
    @Test
    void missingCargoCannotBeRoutedOrUpdated() {
        var repository = mock(CargoRepository.class);
        var routing = mock(RoutingService.class);
        var service = new DefaultBookingService(repository, null, routing);
        var id = new TrackingId("UNKNOWN");
        when(repository.find(id)).thenReturn(Optional.empty());

        assertThatExceptionOfType(CargoNotFoundException.class)
                .isThrownBy(() -> service.requestPossibleRoutesForCargo(id))
                .withMessageContaining(id.id());
        assertThatExceptionOfType(CargoNotFoundException.class)
                .isThrownBy(() -> service.assignCargoToRoute(Itinerary.EMPTY, id))
                .withMessageContaining(id.id());
        assertThatExceptionOfType(CargoNotFoundException.class)
                .isThrownBy(() -> service.changeDeadline(id, LocalDate.now()))
                .withMessageContaining(id.id());
        verifyNoInteractions(routing);
        verify(repository, never()).store(any());
    }

    @Test
    void knownCargoCanHaveNoMatchingRoutes() {
        var repository = mock(CargoRepository.class);
        var routing = mock(RoutingService.class);
        var service = new DefaultBookingService(repository, null, routing);
        var id = new TrackingId("ABC123");
        var spec = RouteSpecification.of(SampleLocations.STOCKHOLM, SampleLocations.HAMBURG, LocalDate.now().plusDays(5));
        when(repository.find(id)).thenReturn(Optional.of(new Cargo(id, spec)));
        when(routing.fetchRoutesForSpecification(spec)).thenReturn(List.of());

        assertThat(service.requestPossibleRoutesForCargo(id)).isEmpty();
        verify(routing).fetchRoutesForSpecification(spec);
    }

    @Test
    void rejectsMissingDestinationBeforeStoringABooking() {
        var repository = mock(CargoRepository.class);
        var locations = mock(LocationRepository.class);
        var service = new DefaultBookingService(repository, locations, null);
        var origin = SampleLocations.STOCKHOLM;
        var destination = SampleLocations.HAMBURG.getUnLocode();
        when(locations.find(origin.getUnLocode())).thenReturn(Optional.of(origin));
        when(locations.find(destination)).thenReturn(Optional.empty());

        assertThatExceptionOfType(LocationNotFoundException.class)
                .isThrownBy(() -> service.bookNewCargo(origin.getUnLocode(), destination, LocalDate.now().plusDays(5)))
                .withMessageContaining(destination.unlocode());
        verify(repository, never()).store(any());
    }

    @Test
    void unknownDestinationLeavesExistingBookingUnchanged() {
        var repository = mock(CargoRepository.class);
        var locations = mock(LocationRepository.class);
        var service = new DefaultBookingService(repository, locations, null);
        var id = new TrackingId("ABC123");
        var spec = RouteSpecification.of(SampleLocations.STOCKHOLM, SampleLocations.HAMBURG, LocalDate.now().plusDays(5));
        var cargo = new Cargo(id, spec);
        var destination = SampleLocations.HELSINKI.getUnLocode();
        when(repository.find(id)).thenReturn(Optional.of(cargo));
        when(locations.find(destination)).thenReturn(Optional.empty());

        assertThatExceptionOfType(LocationNotFoundException.class)
                .isThrownBy(() -> service.changeDestination(id, destination))
                .withMessageContaining(destination.unlocode());
        assertThat(cargo.getRouteSpecification()).isSameAs(spec);
        verify(repository, never()).store(any());
    }

    @Test
    void rechecksTheDeadlineBeforeAssigningAPreviouslyOfferedRoute() {
        var repository = mock(CargoRepository.class);
        var service = new DefaultBookingService(repository, null, null);
        var id = new TrackingId("ABC123");
        var from = SampleLocations.STOCKHOLM;
        var to = SampleLocations.HAMBURG;
        var arrival = LocalDate.now().plusDays(5);
        var cargo = new Cargo(id, RouteSpecification.of(from, to, arrival.plusDays(1)));
        when(repository.find(id)).thenReturn(Optional.of(cargo));
        var candidate = Itinerary.of(List.of(new Leg(SampleVoyages.CM001, from, to,
                arrival.minusDays(2).atStartOfDay(), arrival.atStartOfDay())));

        cargo.specifyNewRoute(RouteSpecification.of(from, to, arrival.minusDays(1)));
        var delivery = cargo.getDelivery();
        assertThatExceptionOfType(InvalidItineraryException.class)
                .isThrownBy(() -> service.assignCargoToRoute(candidate, id))
                .withMessageContaining(id.id());
        assertThat(cargo.getItinerary()).isEqualTo(Itinerary.EMPTY);
        assertThat(cargo.getDelivery()).isSameAs(delivery);
        verify(repository, never()).store(cargo);

        cargo.specifyNewRoute(RouteSpecification.of(from, to, arrival.plusDays(1)));
        service.assignCargoToRoute(candidate, id);
        assertThat(cargo.getItinerary()).isEqualTo(candidate);
        verify(repository).store(cargo);
    }
}
