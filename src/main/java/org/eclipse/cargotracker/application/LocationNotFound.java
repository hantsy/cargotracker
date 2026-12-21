package org.eclipse.cargotracker.application;

public class LocationNotFound extends IllegalArgumentException {

    public LocationNotFound(String unLocode) {
        super("Unknown location: " + unLocode);
    }
}
