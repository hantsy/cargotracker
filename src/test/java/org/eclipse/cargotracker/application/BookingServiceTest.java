package org.eclipse.cargotracker.application;

import org.eclipse.cargotracker.application.internal.DefaultBookingService;
import org.eclipse.cargotracker.domain.model.cargo.Cargo;
import org.eclipse.cargotracker.domain.model.cargo.CargoRepository;
import org.eclipse.cargotracker.domain.model.cargo.Itinerary;
import org.eclipse.cargotracker.domain.model.cargo.Leg;
import org.eclipse.cargotracker.domain.model.cargo.RouteSpecification;
import org.eclipse.cargotracker.domain.model.cargo.TrackingId;
import org.eclipse.cargotracker.domain.model.location.SampleLocations;
import org.eclipse.cargotracker.domain.model.voyage.SampleVoyages;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BookingServiceTest {
    @Test
    void rechecksTheDeadlineBeforeAssigningAPreviouslyOfferedRoute() {
        var repository = mock(CargoRepository.class);
        var service = new DefaultBookingService(repository, null, null);
        var id = new TrackingId("ABC123");
        var from = SampleLocations.STOCKHOLM;
        var to = SampleLocations.HAMBURG;
        var arrival = LocalDate.now().plusDays(5);
        var cargo = new Cargo(id, RouteSpecification.of(from, to, arrival.plusDays(1)));
        when(repository.find(id)).thenReturn(cargo);
        var candidate = Itinerary.of(List.of(new Leg(SampleVoyages.CM001, from, to,
                arrival.minusDays(2).atStartOfDay(), arrival.atStartOfDay())));

        cargo.specifyNewRoute(RouteSpecification.of(from, to, arrival.minusDays(1)));
        assertThat(service.assignCargoToRoute(candidate, id)).isFalse();
        assertThat(cargo.getItinerary()).isEqualTo(Itinerary.EMPTY);
        verify(repository, never()).store(cargo);

        cargo.specifyNewRoute(RouteSpecification.of(from, to, arrival.plusDays(1)));
        assertThat(service.assignCargoToRoute(candidate, id)).isTrue();
        assertThat(cargo.getItinerary()).isEqualTo(candidate);
        verify(repository).store(cargo);
    }
}
