package org.eclipse.cargotracker.application;

public class VoyageNotFoundException extends IllegalArgumentException {

    public VoyageNotFoundException(String voyageNumber) {
        super("Unknown voyage: " + voyageNumber);
    }
}
