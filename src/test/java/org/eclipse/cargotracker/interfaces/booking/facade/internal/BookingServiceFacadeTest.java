package org.eclipse.cargotracker.interfaces.booking.facade.internal;

import org.eclipse.cargotracker.application.BookingService;
import org.eclipse.cargotracker.domain.model.cargo.Cargo;
import org.eclipse.cargotracker.domain.model.cargo.CargoRepository;
import org.eclipse.cargotracker.domain.model.cargo.Itinerary;
import org.eclipse.cargotracker.domain.model.cargo.Leg;
import org.eclipse.cargotracker.domain.model.cargo.RouteSpecification;
import org.eclipse.cargotracker.domain.model.cargo.TrackingId;
import org.eclipse.cargotracker.domain.model.handling.HandlingEvent;
import org.eclipse.cargotracker.domain.model.handling.HandlingEventRepository;
import org.eclipse.cargotracker.domain.model.handling.HandlingHistory;
import org.eclipse.cargotracker.domain.model.location.LocationRepository;
import org.eclipse.cargotracker.domain.model.location.SampleLocations;
import org.eclipse.cargotracker.domain.model.location.UnLocode;
import org.eclipse.cargotracker.domain.model.voyage.SampleVoyages;
import org.eclipse.cargotracker.domain.model.voyage.VoyageNumber;
import org.eclipse.cargotracker.domain.model.voyage.VoyageRepository;
import org.eclipse.cargotracker.interfaces.booking.facade.dto.CargoRouteDto;
import org.eclipse.cargotracker.interfaces.booking.facade.dto.CargoStatusDto;
import org.eclipse.cargotracker.interfaces.booking.facade.dto.LegDto;
import org.eclipse.cargotracker.interfaces.booking.facade.dto.LocationDto;
import org.eclipse.cargotracker.interfaces.booking.facade.dto.RouteCandidateDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class BookingServiceFacadeTest {

    private final BookingService bookingService = mock(BookingService.class);
    private final LocationRepository locationRepository = mock(LocationRepository.class);
    private final CargoRepository cargoRepository = mock(CargoRepository.class);
    private final VoyageRepository voyageRepository = mock(VoyageRepository.class);
    private final HandlingEventRepository handlingEventRepository =
            mock(HandlingEventRepository.class);
    private final TrackingId trackingId = new TrackingId("XYZ");
    private final LocalDate deadline = LocalDate.now().plusDays(12);
    private DefaultBookingServiceFacade facade;
    private Cargo cargo;

    @BeforeEach
    public void setUp() {
        facade =
                new DefaultBookingServiceFacade(
                        bookingService,
                        locationRepository,
                        cargoRepository,
                        voyageRepository,
                        handlingEventRepository);
        cargo =
                new Cargo(
                        trackingId,
                        RouteSpecification.of(
                                SampleLocations.STOCKHOLM, SampleLocations.MELBOURNE, deadline));
    }

    @Test
    public void testListShippingLocations() {
        when(locationRepository.findAll())
                .thenReturn(List.of(SampleLocations.MELBOURNE, SampleLocations.STOCKHOLM));

        List<LocationDto> locations = facade.listShippingLocations();

        assertThat(locations)
                .extracting(LocationDto::code)
                .containsExactly("AUMEL", "SESTO");
    }

    @Test
    public void testBookNewCargo() {
        when(bookingService.bookNewCargo(
                        SampleLocations.STOCKHOLM.getUnLocode(),
                        SampleLocations.MELBOURNE.getUnLocode(),
                        deadline))
                .thenReturn(trackingId);

        String booked = facade.bookNewCargo("SESTO", "AUMEL", deadline);

        assertThat(booked).isEqualTo("XYZ");
    }

    @Test
    public void testLoadCargoForRouting() {
        when(cargoRepository.find(trackingId)).thenReturn(cargo);

        CargoRouteDto dto = facade.loadCargoForRouting("XYZ");

        assertThat(dto.trackingId()).isEqualTo("XYZ");
        assertThat(dto.origin().code()).isEqualTo("SESTO");
        assertThat(dto.finalDestination().code()).isEqualTo("AUMEL");
        assertThat(dto.legs()).isEmpty();
    }

    @Test
    public void testAssignCargoToRoute() {
        LocalDateTime loadTime = LocalDateTime.now().plusDays(1).withNano(0);
        LocalDateTime unloadTime = loadTime.plusDays(2);
        RouteCandidateDto candidate =
                new RouteCandidateDto(
                        List.of(
                                new LegDto(
                                        "CM001",
                                        new LocationDto("SESTO", "Stockholm"),
                                        new LocationDto("AUMEL", "Melbourne"),
                                        loadTime,
                                        unloadTime)));
        when(voyageRepository.find(new VoyageNumber("CM001"))).thenReturn(SampleVoyages.CM001);
        when(locationRepository.find(new UnLocode("SESTO"))).thenReturn(SampleLocations.STOCKHOLM);
        when(locationRepository.find(new UnLocode("AUMEL"))).thenReturn(SampleLocations.MELBOURNE);

        facade.assignCargoToRoute("XYZ", candidate);

        ArgumentCaptor<Itinerary> itinerary = ArgumentCaptor.forClass(Itinerary.class);
        verify(bookingService).assignCargoToRoute(itinerary.capture(), eq(trackingId));
        assertThat(itinerary.getValue().legs()).hasSize(1);
        assertThat(itinerary.getValue().legs().getFirst().getLoadLocation())
                .isEqualTo(SampleLocations.STOCKHOLM);
        assertThat(itinerary.getValue().legs().getFirst().getUnloadLocation())
                .isEqualTo(SampleLocations.MELBOURNE);
    }

    @Test
    public void testChangeDestination() {
        facade.changeDestination("XYZ", "JNTKO");

        verify(bookingService).changeDestination(trackingId, new UnLocode("JNTKO"));
    }

    @Test
    public void testChangeDeadline() {
        facade.changeDeadline("XYZ", deadline);

        verify(bookingService).changeDeadline(trackingId, deadline);
    }

    @Test
    public void testListAllCargos() {
        when(cargoRepository.findAll()).thenReturn(List.of(cargo));

        List<CargoRouteDto> cargos = facade.listAllCargos();

        assertThat(cargos).hasSize(1);
        assertThat(cargos.getFirst().trackingId()).isEqualTo("XYZ");
    }

    @Test
    public void testListAllTrackingIds() {
        when(cargoRepository.findAll()).thenReturn(List.of(cargo));

        assertThat(facade.listAllTrackingIds()).containsExactly("XYZ");
    }

    @Test
    public void testLoadCargoForTrackingWhenCargoIsMissing() {
        when(cargoRepository.find(trackingId)).thenReturn(null);

        assertThat(facade.loadCargoForTracking("XYZ")).isNull();
    }

    @Test
    public void testLoadCargoForTracking() {
        HandlingEvent event =
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusDays(1),
                        LocalDateTime.now(),
                        HandlingEvent.Type.RECEIVE,
                        SampleLocations.STOCKHOLM);
        when(cargoRepository.find(trackingId)).thenReturn(cargo);
        when(handlingEventRepository.lookupHandlingHistoryOfCargo(trackingId))
                .thenReturn(new HandlingHistory(List.of(event)));

        CargoStatusDto status = facade.loadCargoForTracking("XYZ");

        assertThat(status.destination()).isEqualTo("Melbourne");
        assertThat(status.statusText()).isEqualTo("Not received");
        assertThat(status.events()).hasSize(1);
        assertThat(status.events().getFirst().description()).isEqualTo("Received in Stockholm");
    }

    @Test
    public void testRequestPossibleRoutesForCargo() {
        Itinerary itinerary =
                new Itinerary(
                        List.of(
                                new Leg(
                                        SampleVoyages.CM001,
                                        SampleLocations.STOCKHOLM,
                                        SampleLocations.MELBOURNE,
                                        LocalDateTime.now().plusDays(1),
                                        LocalDateTime.now().plusDays(3))));
        when(bookingService.requestPossibleRoutesForCargo(trackingId)).thenReturn(List.of(itinerary));

        List<RouteCandidateDto> routes = facade.requestPossibleRoutesForCargo("XYZ");

        assertThat(routes).hasSize(1);
        assertThat(routes.getFirst().legs()).hasSize(1);
        assertThat(routes.getFirst().legs().getFirst().voyageNumber()).isEqualTo("CM001");
        verify(bookingService).requestPossibleRoutesForCargo(any(TrackingId.class));
    }
}
