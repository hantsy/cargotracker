package org.eclipse.cargotracker.domain.model.cargo;

import org.eclipse.cargotracker.domain.model.handling.HandlingEvent;
import org.eclipse.cargotracker.domain.model.handling.HandlingHistory;
import org.eclipse.cargotracker.domain.model.location.Location;
import org.eclipse.cargotracker.domain.model.location.SampleLocations;
import org.eclipse.cargotracker.domain.model.voyage.SampleVoyages;
import org.eclipse.cargotracker.domain.model.voyage.Voyage;
import org.eclipse.cargotracker.domain.model.voyage.VoyageNumber;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

public class CargoTest {

    private final List<HandlingEvent> events = new ArrayList<>();
    private final Voyage voyage =
            new Voyage.Builder(new VoyageNumber("0123"), SampleLocations.STOCKHOLM)
                    .addMovement(SampleLocations.HAMBURG, LocalDateTime.now(), LocalDateTime.now())
                    .addMovement(SampleLocations.HONGKONG, LocalDateTime.now(), LocalDateTime.now())
                    .addMovement(SampleLocations.MELBOURNE, LocalDateTime.now(), LocalDateTime.now())
                    .build();

    @Test
    public void testConstruction() {
        TrackingId trackingId = new TrackingId("XYZ");
        LocalDate arrivalDeadline = LocalDate.now().minusYears(1).plusMonths(3).plusDays(3);
        RouteSpecification routeSpecification = RouteSpecification.of(SampleLocations.STOCKHOLM, SampleLocations.MELBOURNE, arrivalDeadline);

        Cargo cargo = new Cargo(trackingId, routeSpecification);

        assertThat(cargo.getDelivery().routingStatus()).isEqualTo(RoutingStatus.NOT_ROUTED);
        assertThat(cargo.getDelivery().transportStatus()).isEqualTo(TransportStatus.NOT_RECEIVED);
        assertThat(cargo.getDelivery().lastKnownLocation()).isEqualTo(Location.UNKNOWN);
        assertThat(cargo.getDelivery().currentVoyage()).isEqualTo(Voyage.NONE);
    }

    @Test
    public void testRoutingStatus() {
        LocalDate arrivalDeadline = LocalDate.now().plusDays(10);
        Cargo cargo = new Cargo(
                new TrackingId("XYZ"),
                RouteSpecification.of(
                        SampleLocations.STOCKHOLM,
                        SampleLocations.MELBOURNE,
                        arrivalDeadline
                )
        );

        // Initially, cargo has no itinerary, so it's NOT_ROUTED
        assertThat(cargo.getDelivery().routingStatus()).isEqualTo(RoutingStatus.NOT_ROUTED);

        // Create a valid itinerary that satisfies the route specification
        Itinerary validItinerary = new Itinerary(
                Arrays.asList(
                        new Leg(
                                voyage,
                                SampleLocations.STOCKHOLM,
                                SampleLocations.HAMBURG,
                                LocalDateTime.now().plusDays(1),
                                LocalDateTime.now().plusDays(2)),
                        new Leg(
                                voyage,
                                SampleLocations.HAMBURG,
                                SampleLocations.MELBOURNE,
                                LocalDateTime.now().plusDays(3),
                                LocalDateTime.now().plusDays(5))
                )
        );

        // Assign valid route - should be ROUTED
        cargo.assignToRoute(validItinerary);
        assertThat(cargo.getDelivery().routingStatus()).isEqualTo(RoutingStatus.ROUTED);

        // Create an invalid itinerary (wrong destination)
        Itinerary invalidItinerary = new Itinerary(
                Arrays.asList(
                        new Leg(
                                voyage,
                                SampleLocations.STOCKHOLM,
                                SampleLocations.HAMBURG,
                                LocalDateTime.now().plusDays(1),
                                LocalDateTime.now().plusDays(2)),
                        new Leg(
                                voyage,
                                SampleLocations.HAMBURG,
                                SampleLocations.HONGKONG,
                                LocalDateTime.now().plusDays(3),
                                LocalDateTime.now().plusDays(5))
                )
        );

        // Assign invalid route - should be MISROUTED
        cargo.assignToRoute(invalidItinerary);
        assertThat(cargo.getDelivery().routingStatus()).isEqualTo(RoutingStatus.MISROUTED);
    }

    @Test
    public void testLastKnownLocationUnknownWhenNoEvents() {
        Cargo cargo = new Cargo(
                new TrackingId("XYZ"),
                RouteSpecification.of(
                        SampleLocations.STOCKHOLM,
                        SampleLocations.MELBOURNE,
                        LocalDate.now()
                )
        );

        assertThat(cargo.getDelivery().lastKnownLocation()).isEqualTo(Location.UNKNOWN);
    }

    @Test
    public void testLastKnownLocationReceived() throws Exception {
        Cargo cargo = populateCargoReceivedStockholm();

        assertThat(cargo.getDelivery().lastKnownLocation()).isEqualTo(SampleLocations.STOCKHOLM);
    }

    @Test
    public void testLastKnownLocationClaimed() throws Exception {
        Cargo cargo = populateCargoClaimedMelbourne();

        assertThat(cargo.getDelivery().lastKnownLocation()).isEqualTo(SampleLocations.MELBOURNE);
    }

    @Test
    public void testLastKnownLocationUnloaded() throws Exception {
        Cargo cargo = populateCargoOffHongKong();

        assertThat(cargo.getDelivery().lastKnownLocation()).isEqualTo(SampleLocations.HONGKONG);
    }

    @Test
    public void testLastKnownLocationloaded() throws Exception {
        Cargo cargo = populateCargoOnHamburg();

        assertThat(cargo.getDelivery().lastKnownLocation()).isEqualTo(SampleLocations.HAMBURG);
    }

    @Test
    public void testIsUnloadedAtFinalDestination() {
        Cargo cargo = setUpCargoWithItinerary(
                SampleLocations.HANGZOU,
                SampleLocations.TOKYO,
                SampleLocations.NEWYORK
        );
        assertThat(cargo.getDelivery().unloadedAtDestination()).isFalse();

        // Adding an event unrelated to unloading at final destination
        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusDays(40),
                        LocalDateTime.now(),
                        HandlingEvent.Type.RECEIVE,
                        SampleLocations.HANGZOU
                )
        );
        cargo.deriveDeliveryProgress(new HandlingHistory(events));
        assertThat(cargo.getDelivery().unloadedAtDestination()).isFalse();

        Voyage voyage = new Voyage.Builder(new VoyageNumber("0123"), SampleLocations.HANGZOU)
                .addMovement(SampleLocations.NEWYORK, LocalDateTime.now(), LocalDateTime.now())
                .build();

        // Adding an unload event, but not at the final destination
        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusDays(30),
                        LocalDateTime.now(),
                        HandlingEvent.Type.UNLOAD,
                        SampleLocations.TOKYO,
                        voyage
                )
        );
        cargo.deriveDeliveryProgress(new HandlingHistory(events));
        assertThat(cargo.getDelivery().unloadedAtDestination()).isFalse();

        // Adding an event in the final destination, but not unload
        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusDays(20),
                        LocalDateTime.now(),
                        HandlingEvent.Type.CUSTOMS,
                        SampleLocations.NEWYORK
                )
        );
        cargo.deriveDeliveryProgress(new HandlingHistory(events));
        assertThat(cargo.getDelivery().unloadedAtDestination()).isFalse();

        // Finally, cargo is unloaded at final destination
        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusDays(10),
                        LocalDateTime.now(),
                        HandlingEvent.Type.UNLOAD,
                        SampleLocations.NEWYORK,
                        voyage
                )
        );
        cargo.deriveDeliveryProgress(new HandlingHistory(events));
        assertThat(cargo.getDelivery().unloadedAtDestination()).isTrue();
    }

    // TODO [TDD] Generate test data some better way
    private Cargo populateCargoReceivedStockholm() throws Exception {
        Cargo cargo = new Cargo(
                new TrackingId("XYZ"),
                RouteSpecification.of(
                        SampleLocations.STOCKHOLM,
                        SampleLocations.MELBOURNE,
                        LocalDate.now()
                )
        );

        HandlingEvent event = new HandlingEvent(
                cargo,
                LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(1),
                LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(1),
                HandlingEvent.Type.RECEIVE,
                SampleLocations.STOCKHOLM
        );
        events.add(event);
        cargo.deriveDeliveryProgress(new HandlingHistory(events));

        return cargo;
    }

    private Cargo populateCargoClaimedMelbourne() throws Exception {
        Cargo cargo = populateCargoOffMelbourne();

        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(9),
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(9),
                        HandlingEvent.Type.CLAIM,
                        SampleLocations.MELBOURNE
                )
        );
        cargo.deriveDeliveryProgress(new HandlingHistory(events));

        return cargo;
    }

    private Cargo populateCargoOffHongKong() throws Exception {
        Cargo cargo = new Cargo(
                new TrackingId("XYZ"),
                RouteSpecification.of(
                        SampleLocations.STOCKHOLM,
                        SampleLocations.MELBOURNE,
                        LocalDate.now()
                )
        );

        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(1),
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(1),
                        HandlingEvent.Type.LOAD,
                        SampleLocations.STOCKHOLM,
                        voyage)
        );
        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(2),
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(2),
                        HandlingEvent.Type.UNLOAD,
                        SampleLocations.HAMBURG,
                        voyage)
        );

        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(3),
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(3),
                        HandlingEvent.Type.LOAD,
                        SampleLocations.HAMBURG,
                        voyage)
        );
        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(4),
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(4),
                        HandlingEvent.Type.UNLOAD,
                        SampleLocations.HONGKONG,
                        voyage)
        );

        cargo.deriveDeliveryProgress(new HandlingHistory(events));

        return cargo;
    }

    private Cargo populateCargoOnHamburg() throws Exception {
        Cargo cargo = new Cargo(
                new TrackingId("XYZ"),
                RouteSpecification.of(
                        SampleLocations.STOCKHOLM,
                        SampleLocations.MELBOURNE,
                        LocalDate.now())
        );

        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(1),
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(1),
                        HandlingEvent.Type.LOAD,
                        SampleLocations.STOCKHOLM,
                        voyage)
        );
        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(2),
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(2),
                        HandlingEvent.Type.UNLOAD,
                        SampleLocations.HAMBURG,
                        voyage)
        );
        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(3),
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(3),
                        HandlingEvent.Type.LOAD,
                        SampleLocations.HAMBURG,
                        voyage)
        );

        cargo.deriveDeliveryProgress(new HandlingHistory(events));

        return cargo;
    }

    private Cargo populateCargoOffMelbourne() throws Exception {
        Cargo cargo = new Cargo(
                new TrackingId("XYZ"),
                RouteSpecification.of(
                        SampleLocations.STOCKHOLM,
                        SampleLocations.MELBOURNE,
                        LocalDate.now())
        );

        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(1),
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(1),
                        HandlingEvent.Type.LOAD,
                        SampleLocations.STOCKHOLM,
                        voyage)
        );
        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(2),
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(2),
                        HandlingEvent.Type.UNLOAD,
                        SampleLocations.HAMBURG,
                        voyage)
        );

        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(3),
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(3),
                        HandlingEvent.Type.LOAD,
                        SampleLocations.HAMBURG,
                        voyage)
        );
        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(4),
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(4),
                        HandlingEvent.Type.UNLOAD,
                        SampleLocations.HONGKONG,
                        voyage)
        );

        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(5),
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(5),
                        HandlingEvent.Type.LOAD,
                        SampleLocations.HONGKONG,
                        voyage)
        );
        events.add(
                new HandlingEvent(
                        cargo,
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(7),
                        LocalDateTime.now().minusYears(1).plusMonths(12).plusDays(7),
                        HandlingEvent.Type.UNLOAD,
                        SampleLocations.MELBOURNE,
                        voyage)
        );

        cargo.deriveDeliveryProgress(new HandlingHistory(events));

        return cargo;
    }

    @Test
    public void followsExpectedHandlingInCompletionOrder() {
        Cargo cargo = setUpCargoWithItinerary(SampleLocations.SHANGHAI, SampleLocations.ROTTERDAM, SampleLocations.GOTHENBURG);
        var start = LocalDateTime.of(2026, 1, 1, 10, 0);
        var registered = start.plusDays(1);
        var journey = List.of(
                new HandlingEvent(cargo, start, registered, HandlingEvent.Type.RECEIVE, SampleLocations.SHANGHAI),
                new HandlingEvent(cargo, start.plusHours(1), registered, HandlingEvent.Type.LOAD, SampleLocations.SHANGHAI, voyage),
                new HandlingEvent(cargo, start.plusHours(2), registered, HandlingEvent.Type.UNLOAD, SampleLocations.ROTTERDAM, voyage),
                new HandlingEvent(cargo, start.plusHours(3), registered, HandlingEvent.Type.LOAD, SampleLocations.ROTTERDAM, voyage),
                new HandlingEvent(cargo, start.plusHours(4), registered, HandlingEvent.Type.UNLOAD, SampleLocations.GOTHENBURG, voyage),
                new HandlingEvent(cargo, start.plusHours(5), registered, HandlingEvent.Type.CUSTOMS, SampleLocations.GOTHENBURG),
                new HandlingEvent(cargo, start.plusHours(6), registered, HandlingEvent.Type.CLAIM, SampleLocations.GOTHENBURG));

        assertThat(cargo.getDelivery().misdirected()).isFalse();
        for (HandlingEvent event : journey) {
            events.add(event);
            cargo.deriveDeliveryProgress(new HandlingHistory(events));
            assertThat(cargo.getDelivery().lastEvent()).isEqualTo(event);
            assertThat(cargo.getDelivery().misdirected()).isFalse();
        }
    }

    @Test
    public void detectsUnexpectedHandlingIndependently() {
        Cargo cargo = setUpCargoWithItinerary(SampleLocations.SHANGHAI, SampleLocations.ROTTERDAM, SampleLocations.GOTHENBURG);
        var now = LocalDateTime.now();
        var unexpected = List.of(
                new HandlingEvent(cargo, now, now, HandlingEvent.Type.RECEIVE, SampleLocations.HANGZOU),
                new HandlingEvent(cargo, now, now, HandlingEvent.Type.LOAD, SampleLocations.ROTTERDAM, SampleVoyages.CM001),
                new HandlingEvent(cargo, now, now, HandlingEvent.Type.CLAIM, SampleLocations.ROTTERDAM));

        for (HandlingEvent event : unexpected) {
            cargo.deriveDeliveryProgress(new HandlingHistory(List.of(event)));
            assertThat(cargo.getDelivery().lastEvent()).isEqualTo(event);
            assertThat(cargo.getDelivery().misdirected()).isTrue();
        }
    }

    private Cargo setUpCargoWithItinerary(Location origin, Location midpoint, Location destination) {
        Cargo cargo = new Cargo(
                new TrackingId("CARGO1"),
                RouteSpecification.of(origin, destination, LocalDate.now().plusDays(1))
        );

        Itinerary itinerary = new Itinerary(
                Arrays.asList(
                        new Leg(
                                voyage,
                                origin,
                                midpoint,
                                LocalDateTime.now(),
                                LocalDateTime.now()),
                        new Leg(
                                voyage,
                                midpoint,
                                destination,
                                LocalDateTime.now(),
                                LocalDateTime.now())
                )
        );

        cargo.assignToRoute(itinerary);
        return cargo;
    }
}
