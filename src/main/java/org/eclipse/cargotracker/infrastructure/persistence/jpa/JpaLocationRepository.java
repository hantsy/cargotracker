package org.eclipse.cargotracker.infrastructure.persistence.jpa;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.eclipse.cargotracker.domain.model.location.Location;
import org.eclipse.cargotracker.domain.model.location.LocationRepository;
import org.eclipse.cargotracker.domain.model.location.UnLocode;

import java.io.Serializable;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
@Transactional
public class JpaLocationRepository implements LocationRepository, Serializable {

    private static final long serialVersionUID = 1L;

    private EntityManager entityManager;

    // No-arg constructor required by CDI
    public JpaLocationRepository() {
    }

    @Inject
    public JpaLocationRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public Optional<Location> find(UnLocode unLocode) {
        return Optional.ofNullable(entityManager
                .createNamedQuery("Location.findByUnLocode", Location.class)
                .setParameter("unLocode", unLocode)
                .getSingleResultOrNull());
    }

    @Override
    public List<Location> findAll() {
        return entityManager.createNamedQuery("Location.findAll", Location.class).getResultList();
    }
}