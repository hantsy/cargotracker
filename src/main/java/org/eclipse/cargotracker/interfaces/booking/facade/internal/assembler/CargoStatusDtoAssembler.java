package org.eclipse.cargotracker.interfaces.booking.facade.internal.assembler;

import org.eclipse.cargotracker.domain.model.cargo.Cargo;
import org.eclipse.cargotracker.domain.model.handling.HandlingEvent;
import org.eclipse.cargotracker.interfaces.booking.facade.dto.CargoStatusDto;
import org.eclipse.cargotracker.interfaces.booking.facade.dto.TrackingEventsDto;
import org.eclipse.cargotracker.interfaces.tracking.TrackingText;

import java.util.List;

public class CargoStatusDtoAssembler {

    public CargoStatusDto toDto(Cargo cargo, List<HandlingEvent> handlingEvents) {
        TrackingEventsDtoAssembler assembler = new TrackingEventsDtoAssembler();
        List<TrackingEventsDto> trackingEvents = handlingEvents.stream()
                .map(event -> assembler.toDto(cargo, event))
                .toList();
        var delivery = cargo.getDelivery();
        return new CargoStatusDto(
                cargo.getRouteSpecification().destination().getName(),
                TrackingText.status(delivery),
                delivery.misdirected(),
                TrackingText.eta(delivery),
                TrackingText.nextActivity(delivery.nextExpectedActivity()),
                trackingEvents);
    }
}
