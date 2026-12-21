package org.eclipse.cargotracker.infrastructure.persistence.jpa;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.eclipse.cargotracker.domain.model.cargo.Cargo;
import org.eclipse.cargotracker.domain.model.cargo.CargoRepository;
import org.eclipse.cargotracker.domain.model.cargo.TrackingId;

import java.io.Serializable;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@Transactional
public class JpaCargoRepository implements CargoRepository, Serializable {

    private static final long serialVersionUID = 1L;

    private EntityManager entityManager;

    // No-arg constructor required by CDI
    public JpaCargoRepository() {
    }

    @Inject
    public JpaCargoRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public Optional<Cargo> find(TrackingId trackingId) {
        return Optional.ofNullable(entityManager
                .createNamedQuery("Cargo.findByTrackingId", Cargo.class)
                .setParameter("trackingId", trackingId)
                .getSingleResultOrNull());
    }

    @Override
    public void store(Cargo cargo) {
        // EclipseLink 5.0.2+ (record support) cascades the itinerary's legs on
        // persist(cargo); explicitly persisting the legs re-INSERTs already-managed
        // Legs and fails with a duplicate-key violation on legs_pkey.

        entityManager.persist(cargo);

        // Hibernate issue:
        // Delete-orphan does not seem to work correctly when the parent is a component
        this.entityManager
                .createNativeQuery("DELETE FROM legs WHERE cargo_id IS NULL")
                .executeUpdate();
    }

    @Override
    public TrackingId nextTrackingId() {
        String random = UUID.randomUUID().toString().toUpperCase();

        return new TrackingId(random.substring(0, random.indexOf("-")));
    }

    @Override
    public List<Cargo> findAll() {
        return entityManager.createNamedQuery("Cargo.findAll", Cargo.class).getResultList();
    }
}