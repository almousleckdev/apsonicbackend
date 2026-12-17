package com.apsonic.backend.shared.upload;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class UploadContentValidatorTest {

    private final UploadContentValidator validator = new UploadContentValidator();

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R'};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1, 1, 0, 0, 1};
    private static final byte[] GIF = "GIF89a\u0001\u0000\u0001\u0000\u0000\u0000\u0000\u0000".getBytes(StandardCharsets.ISO_8859_1);
    private static final byte[] WEBP = "RIFF$\u0000\u0000\u0000WEBPVP8 ".getBytes(StandardCharsets.ISO_8859_1);
    private static final byte[] AVI = "RIFF$\u0000\u0000\u0000AVI LIST".getBytes(StandardCharsets.ISO_8859_1);
    private static final byte[] MP4 = {0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'm', 'p', '4', '2', 0, 0, 0, 0};
    private static final byte[] WEBM = {0x1A, 0x45, (byte) 0xDF, (byte) 0xA3, (byte) 0x9F, 0x42, (byte) 0x86, (byte) 0x81, 1, 0x42, (byte) 0xF7, (byte) 0x81, 1, 0x42, (byte) 0xF2, (byte) 0x81};
    private static final byte[] PDF = "%PDF-1.7\n%âãÏÓ\n".getBytes(StandardCharsets.ISO_8859_1);
    private static final byte[] SVG_XSS = "<svg xmlns=\"http://www.w3.org/2000/svg\" onload=\"alert(document.domain)\"/>".getBytes(StandardCharsets.UTF_8);
    private static final byte[] HTML = "<html><script>fetch('/steal')</script></html>".getBytes(StandardCharsets.UTF_8);

    private static final byte[] HEIC = {0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'h', 'e', 'i', 'c', 0, 0, 0, 0};
    private static final byte[] AVIF = {0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'a', 'v', 'i', 'f', 0, 0, 0, 0};

    private UploadContentValidator.Result check(byte[] bytes) throws Exception {
        return validator.validate(new ByteArrayInputStream(bytes));
    }

    @Test
    void acceptsEachSupportedFormatFromItsContentAlone() throws Exception {
        assertThat(check(PNG).type()).isEqualTo(UploadFileType.PNG);
        assertThat(check(JPEG).type()).isEqualTo(UploadFileType.JPEG);
        assertThat(check(GIF).type()).isEqualTo(UploadFileType.GIF);
        assertThat(check(WEBP).type()).isEqualTo(UploadFileType.WEBP);
        assertThat(check(MP4).type()).isEqualTo(UploadFileType.MP4);
        assertThat(check(WEBM).type()).isEqualTo(UploadFileType.WEBM);
        assertThat(check(PDF).type()).isEqualTo(UploadFileType.PDF);
    }

    @Test
    void rejectsSvgBecauseItCanCarryScript() throws Exception {
        assertThat(check(SVG_XSS).accepted()).isFalse();
    }

    @Test
    void rejectsHtmlAndScriptDisguisedAsImages() throws Exception {
        assertThat(check(HTML).accepted()).isFalse();
        assertThat(check(new byte[0]).accepted()).isFalse();
    }

    @Test
    void acceptsContentRegardlessOfWhatTheClientNamedOrDeclaredIt() throws Exception {
        // The stored file always takes the extension of the sniffed type (see MediaUploadController), so a
        // mismatched name or Content-Type from the client - a browser "Save Image As" that keeps a .png name
        // on what is actually a WEBP, for example - is no longer a reason to reject.
        assertThat(check(PNG).accepted()).isTrue();
        assertThat(check(JPEG).accepted()).isTrue();
    }

    @Test
    void riffContainerThatIsNotWebpIsRejected() throws Exception {
        assertThat(check(AVI).accepted()).isFalse();
    }

    @Test
    void heicAndAvifImagesAreNotMistakenForMp4Video() throws Exception {
        // Both are ISO base media files with the same "ftyp" box MP4 uses, just a different major brand.
        // Misreading one as MP4 would hand a still image to the video optimizer.
        assertThat(check(HEIC).accepted()).isFalse();
        assertThat(check(AVIF).accepted()).isFalse();
    }
}
