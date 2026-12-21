package org.eclipse.cargotracker.domain.model.cargo;

import java.util.List;
import java.util.Optional;

public interface CargoRepository {

    Optional<Cargo> find(TrackingId trackingId);

    List<Cargo> findAll();

    void store(Cargo cargo);

    TrackingId nextTrackingId();
}
