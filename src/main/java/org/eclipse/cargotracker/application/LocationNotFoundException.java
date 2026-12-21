package org.eclipse.cargotracker.application;

public class LocationNotFoundException extends IllegalArgumentException {

    public LocationNotFoundException(String unLocode) {
        super("Unknown location: " + unLocode);
    }
}
