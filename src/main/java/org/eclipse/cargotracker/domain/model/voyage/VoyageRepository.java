package org.eclipse.cargotracker.domain.model.voyage;

import java.util.List;
import java.util.Optional;

public interface VoyageRepository {

    Optional<Voyage> find(VoyageNumber voyageNumber);

    List<Voyage> findAll();
}
