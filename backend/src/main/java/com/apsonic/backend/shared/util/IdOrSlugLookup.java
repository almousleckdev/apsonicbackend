package com.apsonic.backend.shared.util;

import com.apsonic.backend.shared.exception.ResourceNotFoundException;

import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Resolves a public identifier that is either a numeric database id or a slug, the pattern every "get by id or
 * slug" repository lookup in this codebase follows. Callers decide how each form is looked up (including any
 * case-normalisation of the slug) and only need to supply the two lookup functions.
 */
public final class IdOrSlugLookup {

    private static final Pattern NUMERIC = Pattern.compile("\\d+");

    private IdOrSlugLookup() {
    }

    public static <T> T resolve(String idOrSlug, String resourceName,
                                 Function<Long, Optional<T>> byId,
                                 Function<String, Optional<T>> bySlug) {
        if (idOrSlug == null || idOrSlug.trim().isEmpty()) {
            throw new ResourceNotFoundException(resourceName, "identifier", "empty");
        }
        String clean = idOrSlug.trim();
        if (NUMERIC.matcher(clean).matches()) {
            Long id = Long.parseLong(clean);
            return byId.apply(id).orElseThrow(() -> new ResourceNotFoundException(resourceName, "id", clean));
        }
        return bySlug.apply(clean).orElseThrow(() -> new ResourceNotFoundException(resourceName, "slug", clean));
    }
}
