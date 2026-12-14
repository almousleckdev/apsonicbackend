package com.apsonic.backend.shared.api;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** Builds a bounded {@link Pageable} from raw query params, so a caller can't request an unbounded result set. */
public final class PageRequests {

    public static final int MAX_SIZE = 100;

    private PageRequests() {
    }

    public static Pageable of(int page, int size) {
        return PageRequest.of(Math.max(page, 0), clamp(size));
    }

    public static Pageable of(int page, int size, Sort sort) {
        return PageRequest.of(Math.max(page, 0), clamp(size), sort);
    }

    private static int clamp(int size) {
        return Math.min(Math.max(size, 1), MAX_SIZE);
    }
}
