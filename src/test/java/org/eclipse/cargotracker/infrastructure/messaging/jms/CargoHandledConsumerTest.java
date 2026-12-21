package org.eclipse.cargotracker.infrastructure.messaging.jms;

import jakarta.jms.JMSException;
import jakarta.jms.TextMessage;
import org.eclipse.cargotracker.application.CargoInspectionService;
import org.eclipse.cargotracker.application.CargoNotFoundException;
import org.eclipse.cargotracker.domain.model.cargo.TrackingId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CargoHandledConsumerTest {
    @Mock
    CargoInspectionService inspections;
    @InjectMocks
    CargoHandledConsumer consumer;

    @Test
    void skipsMissingCargoButPropagatesOtherInspectionFailures() throws JMSException {
        var message = mock(TextMessage.class);
        var id = new TrackingId("ABC123");
        when(message.getText()).thenReturn(id.id());
        var failure = new IllegalStateException("Database unavailable");
        doThrow(new CargoNotFoundException(id.id()), failure).when(inspections).inspectCargo(id);

        consumer.onMessage(message);
        assertThatThrownBy(() -> consumer.onMessage(message)).isSameAs(failure);
    }
}
