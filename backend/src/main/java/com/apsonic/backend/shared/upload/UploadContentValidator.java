package com.apsonic.backend.shared.upload;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;
import java.util.Set;

/**
 * Decides what an uploaded file really is from its leading bytes. That sniffed type, never the client's
 * filename or declared Content-Type, is what gets stored (see MediaUploadController), so a mismatched
 * extension (a browser "Save Image As" that keeps a .png name on what is actually a WEBP, say) is harmless
 * and is no longer rejected. Active-content formats (SVG, HTML, XML) are still never accepted because they
 * can carry script and would execute on the site origin, and anything whose bytes don't match a known-safe
 * signature is still rejected outright.
 */
@Component
public class UploadContentValidator {

    private static final int HEADER_BYTES = 16;

    public record Result(boolean accepted, UploadFileType type, String reason) {
        static Result ok(UploadFileType type) {
            return new Result(true, type, null);
        }

        static Result reject(String reason) {
            return new Result(false, null, reason);
        }
    }

    public Result validate(InputStream content) throws IOException {
        byte[] header = content.readNBytes(HEADER_BYTES);
        Optional<UploadFileType> detected = detect(header);
        if (detected.isEmpty()) {
            return Result.reject("Unsupported or unrecognised file content. Allowed: JPG, PNG, GIF, WEBP, MP4, WEBM, PDF");
        }
        return Result.ok(detected.get());
    }

    static Optional<UploadFileType> detect(byte[] h) {
        if (startsWith(h, 0xFF, 0xD8, 0xFF)) {
            return Optional.of(UploadFileType.JPEG);
        }
        if (startsWith(h, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
            return Optional.of(UploadFileType.PNG);
        }
        if (startsWithAscii(h, 0, "GIF87a") || startsWithAscii(h, 0, "GIF89a")) {
            return Optional.of(UploadFileType.GIF);
        }
        if (startsWithAscii(h, 0, "RIFF") && startsWithAscii(h, 8, "WEBP")) {
            return Optional.of(UploadFileType.WEBP);
        }
        if (startsWithAscii(h, 4, "ftyp") && isMp4Brand(h)) {
            return Optional.of(UploadFileType.MP4);
        }
        if (startsWith(h, 0x1A, 0x45, 0xDF, 0xA3)) {
            return Optional.of(UploadFileType.WEBM);
        }
        if (startsWithAscii(h, 0, "%PDF-")) {
            return Optional.of(UploadFileType.PDF);
        }
        return Optional.empty();
    }

    private static boolean startsWith(byte[] h, int... expected) {
        if (h.length < expected.length) {
            return false;
        }
        for (int i = 0; i < expected.length; i++) {
            if ((h[i] & 0xFF) != expected[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean startsWithAscii(byte[] h, int offset, String ascii) {
        if (h.length < offset + ascii.length()) {
            return false;
        }
        for (int i = 0; i < ascii.length(); i++) {
            if (h[offset + i] != (byte) ascii.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    // "ftyp"-based containers aren't all MP4: HEIC and AVIF images use the same ISO base media box with a
    // different major brand at bytes 8-11. Treating every one of them as video would hand a still image to
    // the video optimizer below.
    private static final Set<String> MP4_BRANDS = Set.of(
            "isom", "iso2", "iso4", "iso5", "iso6", "mp41", "mp42", "mp71",
            "M4V ", "M4A ", "M4P ", "M4B ", "qt  ", "3gp4", "3gp5", "3g2a", "avc1", "dash");

    private static boolean isMp4Brand(byte[] h) {
        if (h.length < 12) {
            return false;
        }
        String brand = new String(h, 8, 4, java.nio.charset.StandardCharsets.US_ASCII);
        return MP4_BRANDS.contains(brand);
    }
}
