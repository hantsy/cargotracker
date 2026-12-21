package org.eclipse.cargotracker.application;

public class CargoNotFoundException extends IllegalArgumentException {

    public CargoNotFoundException(String trackingId) {
        super("Unknown cargo: " + trackingId);
    }
}
