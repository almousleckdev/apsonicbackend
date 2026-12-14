package com.apsonic.backend.shared.upload;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deletes a managed upload's file from disk once nothing in the entity being saved references it any more, so
 * replacing an image (hero picture, a colour swatch, a spec banner, ...) does not leave the old file behind
 * forever. Only files this app itself stored under {@link #UPLOAD_PREFIX} are ever touched — a seeded static
 * asset path (e.g. "/products/details/hero.jpg") is left alone.
 */
@Slf4j
@Service
public class UploadedFileCleanupService {

    private static final String UPLOAD_PREFIX = "/uploads/";
    // Matches a managed upload path wherever it appears in a raw JSON blob, e.g. "/uploads/<uuid>.jpg".
    private static final Pattern UPLOAD_URL_IN_TEXT = Pattern.compile("/uploads/[A-Za-z0-9._-]+");
    private final Path rootUploadDir = Paths.get("uploads").toAbsolutePath().normalize();

    /**
     * Deletes every URL in {@code oldUrls} that is a managed upload and is no longer present in
     * {@code newUrls} (an unchanged field keeps the same URL in both sets, so it is never touched).
     */
    public void deleteReplaced(Collection<String> oldUrls, Collection<String> newUrls) {
        Set<String> stillReferenced = new HashSet<>(newUrls);
        for (String oldUrl : new HashSet<>(oldUrls)) {
            if (oldUrl != null && !stillReferenced.contains(oldUrl)) {
                deleteIfManaged(oldUrl);
            }
        }
    }

    /** Single-field convenience: deletes {@code oldUrl} only when it actually changed. */
    public void deleteReplaced(String oldUrl, String newUrl) {
        if (oldUrl != null && !oldUrl.equals(newUrl)) {
            deleteIfManaged(oldUrl);
        }
    }

    /**
     * For content stored as an opaque JSON blob (the homepage config, a navigation menu, ...): scans the raw old
     * and new text for managed upload paths wherever they appear, at any nesting depth, and deletes whichever ones
     * dropped out — without needing to know the JSON's shape.
     */
    public void deleteOrphanedFromText(String oldText, String newText) {
        if (oldText == null) return;
        deleteReplaced(extractUploadUrls(oldText), extractUploadUrls(newText));
    }

    private Set<String> extractUploadUrls(String text) {
        Set<String> urls = new HashSet<>();
        if (text == null) return urls;
        Matcher m = UPLOAD_URL_IN_TEXT.matcher(text);
        while (m.find()) {
            urls.add(m.group());
        }
        return urls;
    }

    private void deleteIfManaged(String url) {
        if (url == null || !url.startsWith(UPLOAD_PREFIX)) {
            return;
        }
        String filename = url.substring(UPLOAD_PREFIX.length());
        Path target = rootUploadDir.resolve(filename).normalize();
        if (!target.startsWith(rootUploadDir)) {
            log.warn("Refused to delete upload outside the uploads directory: {}", url);
            return;
        }
        try {
            boolean deleted = Files.deleteIfExists(target);
            if (deleted) {
                log.info("Deleted replaced upload: {}", url);
            }
        } catch (IOException e) {
            // Best-effort: a stale file left on disk is not worth failing the save over.
            log.warn("Could not delete replaced upload {}: {}", url, e.getMessage());
        }
    }
}
