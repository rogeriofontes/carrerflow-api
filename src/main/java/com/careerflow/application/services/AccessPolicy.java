package com.careerflow.application.services;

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

    /** Non-admins may only act on their own behalf; returns the effective user id. */
    static UUID resolveTargetUser(User actor, UUID requestedUserId) {
        if (requestedUserId == null) {
            return actor.getId();
        }
        requireAdminOr(actor, requestedUserId);
        return requestedUserId;
    }
}
