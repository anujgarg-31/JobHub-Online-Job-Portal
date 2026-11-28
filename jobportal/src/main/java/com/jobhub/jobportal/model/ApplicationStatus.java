package com.jobhub.jobportal.model;

import java.util.Arrays;
import java.util.Optional;

/** The only statuses an application may have. */
public enum ApplicationStatus {
    APPLIED("Applied"),
    SHORTLISTED("Shortlisted"),
    REJECTED("Rejected");

    private final String label;

    ApplicationStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** Case-insensitive lookup by label, e.g. "shortlisted" -> SHORTLISTED. */
    public static Optional<ApplicationStatus> fromLabel(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String trimmed = value.trim();
        return Arrays.stream(values())
                .filter(s -> s.label.equalsIgnoreCase(trimmed))
                .findFirst();
    }
}
