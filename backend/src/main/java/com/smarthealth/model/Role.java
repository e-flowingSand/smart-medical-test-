package com.smarthealth.model;

public enum Role {
    PATIENT("/patient"),
    DOCTOR("/doctor"),
    PHARMACIST("/pharmacy"),
    PHARMACY_STAFF("/pharmacy"),
    ADMIN("/admin");

    private final String defaultRoute;

    Role(String defaultRoute) {
        this.defaultRoute = defaultRoute;
    }

    public String getDefaultRoute() {
        return defaultRoute;
    }
}
