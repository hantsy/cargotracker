package org.eclipse.cargotracker.domain.model.location;

import java.util.List;
import java.util.Optional;

public interface LocationRepository {

    Optional<Location> find(UnLocode unLocode);

    List<Location> findAll();
}
