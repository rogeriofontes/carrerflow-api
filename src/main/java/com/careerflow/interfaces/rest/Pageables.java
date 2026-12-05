package com.careerflow.interfaces.rest;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

final class Pageables {

    private Pageables() {
    }

    /** Adds `id` as a final tie-breaker so offset pages never repeat or skip rows with equal sort keys. */
    static Pageable stable(Pageable pageable) {
        if (pageable.isUnpaged() || pageable.getSort().getOrderFor("id") != null) {
            return pageable;
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), pageable.getSort().and(Sort.by("id")));
    }
}
