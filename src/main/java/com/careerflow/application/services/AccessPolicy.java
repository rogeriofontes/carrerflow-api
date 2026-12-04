package com.careerflow.application.services;

import com.careerflow.domain.entities.Company;
import com.careerflow.domain.entities.Submission;
import com.careerflow.domain.entities.User;
import com.careerflow.domain.valueobjects.Role;

import java.util.Objects;
import java.util.UUID;

final class AccessPolicy {

    private AccessPolicy() {
    }

    static boolean isAdmin(User actor) {
        return actor.getRole() == Role.ADMIN;
    }

    static boolean isAdminOr(User actor, UUID... allowedUserIds) {
        if (isAdmin(actor)) {
            return true;
        }
        for (UUID allowed : allowedUserIds) {
            if (Objects.equals(actor.getId(), allowed)) {
                return true;
            }
        }
        return false;
    }

    static void requireAdminOr(User actor, UUID... allowedUserIds) {
        if (!isAdminOr(actor, allowedUserIds)) {
            throw new SecurityException("Access denied");
        }
    }

    /** Admins and institutions see every submission. */
    static boolean canReadAllSubmissions(User actor) {
        return isAdmin(actor) || actor.getRole() == Role.INSTITUTION;
    }

    /** Submission author, the company that owns the challenge, admins and institutions. */
    static void requireCanReadSubmission(User actor, Submission submission) {
        if (canReadAllSubmissions(actor)) {
            return;
        }
        Company company = submission.getChallenge().getCompany();
        requireAdminOr(actor,
                submission.getStudent().getUser().getId(),
                company != null ? company.getUser().getId() : null);
    }

    /** Non-admins may only act on their own behalf; returns the effective user id. */
    static UUID resolveTargetUser(User actor, UUID requestedUserId) {
        if (requestedUserId == null) {
            return actor.getId();
        }
        requireAdminOr(actor, requestedUserId);
        return requestedUserId;
    }
}
