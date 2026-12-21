package org.eclipse.cargotracker.interfaces.booking.facade.internal;

import org.eclipse.cargotracker.application.CargoNotFoundException;
import org.eclipse.cargotracker.domain.model.cargo.CargoRepository;
import org.eclipse.cargotracker.domain.model.cargo.TrackingId;
import org.eclipse.cargotracker.domain.model.handling.HandlingEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultBookingServiceFacadeTest {
    @Mock
    CargoRepository cargos;
    @Mock
    HandlingEventRepository events;
    @InjectMocks
    DefaultBookingServiceFacade facade;

    @Test
    void missingCargoFailsBeforeLoadingHistoryOrBuildingDtos() {
        var id = new TrackingId("UNKNOWN");
        when(cargos.find(id)).thenReturn(Optional.empty());

        assertThatExceptionOfType(CargoNotFoundException.class)
                .isThrownBy(() -> facade.loadCargoForTracking(id.id()))
                .withMessageContaining(id.id());
        assertThatExceptionOfType(CargoNotFoundException.class)
                .isThrownBy(() -> facade.loadCargoForRouting(id.id()))
                .withMessageContaining(id.id());
        verifyNoInteractions(events);
    }
}
