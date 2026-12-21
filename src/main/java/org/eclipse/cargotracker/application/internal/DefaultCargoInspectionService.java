package org.eclipse.cargotracker.application.internal;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.cargotracker.application.ApplicationEvents;
import org.eclipse.cargotracker.application.CargoInspectionService;
import org.eclipse.cargotracker.application.CargoNotFoundException;
import org.eclipse.cargotracker.domain.model.cargo.Cargo;
import org.eclipse.cargotracker.domain.model.cargo.CargoRepository;
import org.eclipse.cargotracker.domain.model.cargo.TrackingId;
import org.eclipse.cargotracker.domain.model.handling.HandlingEventRepository;
import org.eclipse.cargotracker.domain.model.handling.HandlingHistory;
import org.eclipse.cargotracker.infrastructure.events.cdi.CargoInspected;

@ApplicationScoped
// Allow the JMS consumer to acknowledge stale notifications for missing cargo.
@Transactional(dontRollbackOn = CargoNotFoundException.class)
public class DefaultCargoInspectionService implements CargoInspectionService {

    private ApplicationEvents applicationEvents;
    private CargoRepository cargoRepository;
    private HandlingEventRepository handlingEventRepository;
    private Event<Cargo> cargoInspected;

    // No-arg constructor required by CDI
    public DefaultCargoInspectionService() {
    }

    @Inject
    public DefaultCargoInspectionService(
            ApplicationEvents applicationEvents,
            CargoRepository cargoRepository,
            HandlingEventRepository handlingEventRepository,
            @CargoInspected Event<Cargo> cargoInspected
    ) {
        this.applicationEvents = applicationEvents;
        this.cargoRepository = cargoRepository;
        this.handlingEventRepository = handlingEventRepository;
        this.cargoInspected = cargoInspected;
    }

    @Override
    public void inspectCargo(TrackingId trackingId) {
        Cargo cargo = cargoRepository.find(trackingId)
                .orElseThrow(() -> new CargoNotFoundException(trackingId.id()));
        HandlingHistory handlingHistory = handlingEventRepository.lookupHandlingHistoryOfCargo(trackingId);

        cargo.deriveDeliveryProgress(handlingHistory);

        if (cargo.getDelivery().misdirected()) {
            applicationEvents.cargoWasMisdirected(cargo);
        }

        if (cargo.getDelivery().unloadedAtDestination()) {
            applicationEvents.cargoHasArrived(cargo);
        }

        cargoRepository.store(cargo);

        cargoInspected.fire(cargo);
    }
}