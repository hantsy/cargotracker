package org.eclipse.cargotracker.interfaces.tracking.web;

import org.eclipse.cargotracker.domain.model.cargo.Cargo;
import org.eclipse.cargotracker.domain.model.cargo.Itinerary;
import org.eclipse.cargotracker.domain.model.cargo.Leg;
import org.eclipse.cargotracker.domain.model.cargo.RouteSpecification;
import org.eclipse.cargotracker.domain.model.cargo.TrackingId;
import org.eclipse.cargotracker.domain.model.handling.HandlingEvent;
import org.eclipse.cargotracker.domain.model.handling.HandlingHistory;
import org.eclipse.cargotracker.domain.model.location.SampleLocations;
import org.eclipse.cargotracker.domain.model.voyage.SampleVoyages;
import org.eclipse.cargotracker.interfaces.booking.facade.dto.TrackingEventsDto;
import org.eclipse.cargotracker.interfaces.booking.facade.internal.assembler.CargoStatusDtoAssembler;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

public class CargoTrackingViewAdapterTest {
    @Test
    public void testCreate() {
        Cargo cargo =
                new Cargo(
                        new TrackingId("XYZ"),
                        RouteSpecification.of(
                                SampleLocations.HANGZOU,
                                SampleLocations.HELSINKI,
                                LocalDate.now()));

        List<HandlingEvent> events = new ArrayList<>();
        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusDays(9),
                        LocalDateTime.now().minusDays(10),
                        HandlingEvent.Type.RECEIVE,
                        SampleLocations.HANGZOU));

        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusDays(6),
                        LocalDateTime.now().minusDays(7),
                        HandlingEvent.Type.LOAD,
                        SampleLocations.HANGZOU,
                        SampleVoyages.CM001));
        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusDays(3),
                        LocalDateTime.now().minusDays(5),
                        HandlingEvent.Type.UNLOAD,
                        SampleLocations.HELSINKI,
                        SampleVoyages.CM001));

        cargo.deriveDeliveryProgress(new HandlingHistory(events));

        CargoTrackingViewAdapter adapter = new CargoTrackingViewAdapter(cargo, events);

        assertThat(adapter.getTrackingId()).isEqualTo("XYZ");
        assertThat(adapter.getOriginName()).isEqualTo("Hangzhou");
        assertThat(adapter.getDestinationName()).isEqualTo("Helsinki");
        assertThat(adapter.getStatusText()).isEqualTo("In port Helsinki");

        assertThat(adapter.getEvents()).allMatch(CargoTrackingViewAdapter.HandlingEventViewAdapter::isExpected)
                .extracting(CargoTrackingViewAdapter.HandlingEventViewAdapter::getDescription)
                .containsExactly("Received in Hangzhou", "Loaded onto voyage CM001 in Hangzhou",
                        "Unloaded off voyage CM001 in Helsinki");

        var status = new CargoStatusDtoAssembler().toDto(cargo, events);
        assertThat(status.statusText()).isEqualTo(adapter.getStatusText());
        assertThat(status.events()).extracting(TrackingEventsDto::description)
                .containsExactlyElementsOf(adapter.getEvents().stream()
                        .map(CargoTrackingViewAdapter.HandlingEventViewAdapter::getDescription).toList());
    }

    @Test
    void bothViewsShowActivitiesWithAndWithoutAVoyage() {
        var start = LocalDateTime.of(2026, 1, 1, 10, 0);
        var origin = SampleLocations.STOCKHOLM;
        var destination = SampleLocations.HAMBURG;
        var voyage = SampleVoyages.CM001;
        var cargo = new Cargo(new TrackingId("XYZ"),
                RouteSpecification.of(origin, destination, start.toLocalDate().plusDays(2)));
        cargo.assignToRoute(Itinerary.of(List.of(new Leg(voyage, origin, destination, start, start.plusDays(1)))));
        var events = new ArrayList<HandlingEvent>();
        assertNextActivity(cargo, events, "receive cargo in Stockholm");

        events.add(new HandlingEvent(cargo, start, start, HandlingEvent.Type.RECEIVE, origin));
        assertNextActivity(cargo, events, "load cargo onto voyage CM001 in Stockholm");
        events.add(new HandlingEvent(cargo, start.plusHours(1), start.plusHours(1), HandlingEvent.Type.LOAD, origin, voyage));
        assertNextActivity(cargo, events, "unload cargo off of CM001 in Hamburg");
        events.add(new HandlingEvent(cargo, start.plusDays(1), start.plusDays(1), HandlingEvent.Type.UNLOAD, destination, voyage));
        assertNextActivity(cargo, events, "claim cargo in Hamburg");
    }

    private void assertNextActivity(Cargo cargo, List<HandlingEvent> events, String action) {
        cargo.deriveDeliveryProgress(new HandlingHistory(events));
        var expected = "Next expected activity is to " + action;
        assertThat(new CargoTrackingViewAdapter(cargo, events).getNextExpectedActivity()).isEqualTo(expected);
        assertThat(new CargoStatusDtoAssembler().toDto(cargo, events).nextExpectedActivity()).isEqualTo(expected);
    }
}
