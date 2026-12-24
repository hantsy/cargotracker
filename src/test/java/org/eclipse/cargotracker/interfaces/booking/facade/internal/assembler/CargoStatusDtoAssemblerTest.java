package org.eclipse.cargotracker.interfaces.booking.facade.internal.assembler;

import org.eclipse.cargotracker.application.util.DateUtil;
import org.eclipse.cargotracker.domain.model.cargo.Cargo;
import org.eclipse.cargotracker.domain.model.cargo.Itinerary;
import org.eclipse.cargotracker.domain.model.cargo.Leg;
import org.eclipse.cargotracker.domain.model.cargo.RouteSpecification;
import org.eclipse.cargotracker.domain.model.cargo.TrackingId;
import org.eclipse.cargotracker.domain.model.handling.HandlingEvent;
import org.eclipse.cargotracker.domain.model.handling.HandlingHistory;
import org.eclipse.cargotracker.domain.model.location.SampleLocations;
import org.eclipse.cargotracker.domain.model.voyage.SampleVoyages;
import org.eclipse.cargotracker.interfaces.booking.facade.dto.CargoStatusDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

public class CargoStatusDtoAssemblerTest {

    private final CargoStatusDtoAssembler assembler = new CargoStatusDtoAssembler();
    private final LocalDateTime loadTime = LocalDateTime.now().plusDays(1).withNano(0);
    private Cargo cargo;
    private Itinerary itinerary;

    @BeforeEach
    public void setUp() {
        cargo =
                new Cargo(
                        new TrackingId("XYZ"),
                        RouteSpecification.of(
                                SampleLocations.STOCKHOLM,
                                SampleLocations.MELBOURNE,
                                LocalDate.now().plusDays(10)));
        itinerary =
                new Itinerary(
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

    @Test
    public void testNotReceivedCargo() {
        CargoStatusDto dto = assembler.toDto(cargo, List.of());

        assertThat(dto.destination()).isEqualTo("Melbourne");
        assertThat(dto.statusText()).isEqualTo("Not received");
        assertThat(dto.misdirected()).isFalse();
        assertThat(dto.eta()).isEqualTo("?");
        assertThat(dto.nextExpectedActivity()).isEmpty();
        assertThat(dto.events()).isEmpty();
    }

    @Test
    public void testRoutedCargoExpectsReceive() {
        cargo.assignToRoute(itinerary);

        CargoStatusDto dto = assembler.toDto(cargo, List.of());

        assertThat(dto.statusText()).isEqualTo("Not received");
        assertThat(dto.eta()).isEqualTo(DateUtil.toString(cargo.getDelivery().estimatedTimeOfArrival()));
        assertThat(dto.nextExpectedActivity())
                .isEqualTo("Next expected activity is to receive cargo in Stockholm");
    }

    @Test
    public void testReceivedCargoIsInPort() {
        cargo.assignToRoute(itinerary);
        HandlingEvent received = receiveEvent();
        cargo.deriveDeliveryProgress(new HandlingHistory(List.of(received)));

        CargoStatusDto dto = assembler.toDto(cargo, List.of(received));

        assertThat(dto.statusText()).isEqualTo("In port Stockholm");
        assertThat(dto.nextExpectedActivity())
                .isEqualTo(
                        "Next expected activity is to load cargo onto voyage VoyageNumber[number=CM001] in Stockholm");
        assertThat(dto.events()).hasSize(1);
        assertThat(dto.events().getFirst().description()).isEqualTo("Received in Stockholm");
    }

    @Test
    public void testLoadedCargoIsOnboard() {
        cargo.assignToRoute(itinerary);
        HandlingEvent loaded =
                new HandlingEvent(
                        cargo,
                        loadTime,
                        loadTime.plusHours(1),
                        HandlingEvent.Type.LOAD,
                        SampleLocations.STOCKHOLM,
                        SampleVoyages.CM001);
        cargo.deriveDeliveryProgress(new HandlingHistory(List.of(receiveEvent(), loaded)));

        CargoStatusDto dto = assembler.toDto(cargo, List.of(loaded));

        assertThat(dto.statusText()).isEqualTo("Onboard voyage CM001");
        assertThat(dto.nextExpectedActivity())
                .isEqualTo(
                        "Next expected activity is to unload cargo off of VoyageNumber[number=CM001] in Hamburg");
    }

    @Test
    public void testClaimedCargo() {
        cargo.assignToRoute(itinerary);
        HandlingEvent claimed =
                new HandlingEvent(
                        cargo,
                        loadTime.plusDays(5),
                        loadTime.plusDays(5).plusHours(1),
                        HandlingEvent.Type.CLAIM,
                        SampleLocations.MELBOURNE);
        cargo.deriveDeliveryProgress(new HandlingHistory(List.of(claimed)));

        CargoStatusDto dto = assembler.toDto(cargo, List.of(claimed));

        assertThat(dto.statusText()).isEqualTo("Claimed");
        assertThat(dto.nextExpectedActivity()).isEmpty();
    }

    @Test
    public void testMisdirectedCargo() {
        cargo.assignToRoute(itinerary);
        HandlingEvent unexpected =
                new HandlingEvent(
                        cargo,
                        loadTime,
                        loadTime.plusHours(1),
                        HandlingEvent.Type.RECEIVE,
                        SampleLocations.TOKYO);
        cargo.deriveDeliveryProgress(new HandlingHistory(List.of(unexpected)));

        CargoStatusDto dto = assembler.toDto(cargo, List.of(unexpected));

        assertThat(dto.misdirected()).isTrue();
        assertThat(dto.statusText()).isEqualTo("In port Tokyo");
        assertThat(dto.nextExpectedActivity()).isEmpty();
        assertThat(dto.events().getFirst().expected()).isFalse();
    }

    private HandlingEvent receiveEvent() {
        return new HandlingEvent(
                cargo,
                loadTime.minusHours(2),
                loadTime.minusHours(1),
                HandlingEvent.Type.RECEIVE,
                SampleLocations.STOCKHOLM);
    }
}
