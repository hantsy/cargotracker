package org.eclipse.cargotracker.interfaces.booking.facade.internal.assembler;

import org.eclipse.cargotracker.application.util.DateUtil;
import org.eclipse.cargotracker.domain.model.cargo.Cargo;
import org.eclipse.cargotracker.domain.model.handling.HandlingEvent;
import org.eclipse.cargotracker.interfaces.booking.facade.dto.TrackingEventsDto;
import org.eclipse.cargotracker.interfaces.tracking.TrackingText;

public class TrackingEventsDtoAssembler {

    public TrackingEventsDto toDto(Cargo cargo, HandlingEvent handlingEvent) {
        return new TrackingEventsDto(
                cargo.getItinerary().isExpected(handlingEvent),
                TrackingText.description(handlingEvent),
                DateUtil.toString(handlingEvent.getCompletionTime()));
    }
}
