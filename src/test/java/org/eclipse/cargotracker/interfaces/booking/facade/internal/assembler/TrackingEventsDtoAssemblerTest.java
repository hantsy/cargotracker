package org.eclipse.cargotracker.interfaces.booking.facade.internal.assembler;

import org.eclipse.cargotracker.application.util.DateUtil;
import org.eclipse.cargotracker.domain.model.cargo.Cargo;
import org.eclipse.cargotracker.domain.model.cargo.Itinerary;
import org.eclipse.cargotracker.domain.model.cargo.Leg;
import org.eclipse.cargotracker.domain.model.cargo.RouteSpecification;
import org.eclipse.cargotracker.domain.model.cargo.TrackingId;
import org.eclipse.cargotracker.domain.model.handling.HandlingEvent;
import org.eclipse.cargotracker.domain.model.location.SampleLocations;
import org.eclipse.cargotracker.domain.model.voyage.SampleVoyages;
import org.eclipse.cargotracker.interfaces.booking.facade.dto.TrackingEventsDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

public class TrackingEventsDtoAssemblerTest {

    private final TrackingEventsDtoAssembler assembler = new TrackingEventsDtoAssembler();
    private final LocalDateTime completionTime = LocalDateTime.of(2026, 3, 4, 15, 30);
    private Cargo cargo;

    @BeforeEach
    public void setUp() {
        cargo =
                new Cargo(
                        new TrackingId("XYZ"),
                        RouteSpecification.of(
                                SampleLocations.STOCKHOLM,
                                SampleLocations.MELBOURNE,
                                LocalDate.now().plusDays(10)));
        cargo.assignToRoute(
                new Itinerary(
                        List.of(
                                new Leg(
                                        SampleVoyages.CM001,
                                        SampleLocations.STOCKHOLM,
                                        SampleLocations.HAMBURG,
                                        completionTime.plusDays(1),
                                        completionTime.plusDays(2)),
                                new Leg(
                                        SampleVoyages.CM001,
                                        SampleLocations.HAMBURG,
                                        SampleLocations.MELBOURNE,
                                        completionTime.plusDays(3),
                                        completionTime.plusDays(5)))));
    }

    @Test
    public void testReceiveEvent() {
        HandlingEvent event =
                new HandlingEvent(
                        cargo,
                        completionTime,
                        completionTime.plusMinutes(5),
                        HandlingEvent.Type.RECEIVE,
                        SampleLocations.STOCKHOLM);

        TrackingEventsDto dto = assembler.toDto(cargo, event);

        assertThat(dto.expected()).isTrue();
        assertThat(dto.description()).isEqualTo("Received in Stockholm");
        assertThat(dto.time()).isEqualTo(DateUtil.toString(completionTime));
    }

    @Test
    public void testLoadEvent() {
        HandlingEvent event =
                new HandlingEvent(
                        cargo,
                        completionTime,
                        completionTime.plusMinutes(5),
                        HandlingEvent.Type.LOAD,
                        SampleLocations.STOCKHOLM,
                        SampleVoyages.CM001);

        TrackingEventsDto dto = assembler.toDto(cargo, event);

        assertThat(dto.expected()).isTrue();
        assertThat(dto.description()).isEqualTo("Loaded onto voyage CM001 in Stockholm");
    }

    @Test
    public void testUnloadEvent() {
        HandlingEvent event =
                new HandlingEvent(
                        cargo,
                        completionTime,
                        completionTime.plusMinutes(5),
                        HandlingEvent.Type.UNLOAD,
                        SampleLocations.HAMBURG,
                        SampleVoyages.CM001);

        TrackingEventsDto dto = assembler.toDto(cargo, event);

        assertThat(dto.expected()).isTrue();
        assertThat(dto.description()).isEqualTo("Unloaded off voyage CM001 in Hamburg");
    }

    @Test
    public void testCustomsEvent() {
        HandlingEvent event =
                new HandlingEvent(
                        cargo,
                        completionTime,
                        completionTime.plusMinutes(5),
                        HandlingEvent.Type.CUSTOMS,
                        SampleLocations.HAMBURG);

        TrackingEventsDto dto = assembler.toDto(cargo, event);

        assertThat(dto.description()).isEqualTo("Cleared customs in Hamburg");
    }

    @Test
    public void testClaimEvent() {
        HandlingEvent event =
                new HandlingEvent(
                        cargo,
                        completionTime,
                        completionTime.plusMinutes(5),
                        HandlingEvent.Type.CLAIM,
                        SampleLocations.MELBOURNE);

        TrackingEventsDto dto = assembler.toDto(cargo, event);

        assertThat(dto.expected()).isTrue();
        assertThat(dto.description()).isEqualTo("Claimed in Melbourne");
    }

    @Test
    public void testUnexpectedReceive() {
        HandlingEvent event =
                new HandlingEvent(
                        cargo,
                        completionTime,
                        completionTime.plusMinutes(5),
                        HandlingEvent.Type.RECEIVE,
                        SampleLocations.TOKYO);

        TrackingEventsDto dto = assembler.toDto(cargo, event);

        assertThat(dto.expected()).isFalse();
        assertThat(dto.description()).isEqualTo("Received in Tokyo");
    }
}
