package com.careerflow.domain.entities;

/**
 * Pipeline: APPLIED → SCREENING → INTERVIEWING → OFFER, driven by the company.
 * The company may reject at any open stage; the applicant may withdraw until the process ends.
 */
public enum ApplicationStatus {
    APPLIED,
    SCREENING,
    INTERVIEWING,
    OFFER,
    REJECTED,
    WITHDRAWN;

    public boolean isClosed() {
        return this == REJECTED || this == WITHDRAWN;
    }

    public boolean companyCanMoveTo(ApplicationStatus next) {
        return switch (this) {
            case APPLIED -> next == SCREENING || next == INTERVIEWING || next == REJECTED;
            case SCREENING -> next == INTERVIEWING || next == REJECTED;
            case INTERVIEWING -> next == OFFER || next == REJECTED;
            case OFFER -> next == REJECTED;
            case REJECTED, WITHDRAWN -> false;
        };
    }

    public boolean applicantCanMoveTo(ApplicationStatus next) {
        return next == WITHDRAWN && !isClosed();
    }
}
