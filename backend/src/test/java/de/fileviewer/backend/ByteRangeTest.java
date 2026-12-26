package de.fileviewer.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.fileviewer.backend.storage.ByteRange;
import de.fileviewer.backend.storage.InvalidByteRangeException;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ByteRangeTest {

    @Test
    void parsesExplicitStartAndEndRange() {
        Optional<ByteRange> parsed = ByteRange.parse("bytes=0-1023", 10_000);
        assertThat(parsed).isPresent();
        assertThat(parsed.get().start()).isZero();
        assertThat(parsed.get().end()).isEqualTo(1023);
        assertThat(parsed.get().contentLength()).isEqualTo(1024);
        assertThat(parsed.get().toContentRangeHeader()).isEqualTo("bytes 0-1023/10000");
        assertThat(parsed.get().toS3RangeHeader()).isEqualTo("bytes=0-1023");
    }

    @Test
    void parsesOpenEndedRangeAndClampsEndBeyondTotalSize() {
        ByteRange openEnded = ByteRange.parse("bytes=9000-", 10_000).orElseThrow();
        assertThat(openEnded.start()).isEqualTo(9000);
        assertThat(openEnded.end()).isEqualTo(9999);
        assertThat(openEnded.contentLength()).isEqualTo(1000);

        ByteRange clamped = ByteRange.parse("bytes=9500-99999", 10_000).orElseThrow();
        assertThat(clamped.end()).isEqualTo(9999);
        assertThat(clamped.contentLength()).isEqualTo(500);
    }

    @Test
    void parsesSuffixRange() {
        ByteRange suffix = ByteRange.parse("bytes=-256", 1000).orElseThrow();
        assertThat(suffix.start()).isEqualTo(744);
        assertThat(suffix.end()).isEqualTo(999);
        assertThat(suffix.contentLength()).isEqualTo(256);
    }

    @Test
    void returnsEmptyWhenNoRangeHeaderProvided() {
        assertThat(ByteRange.parse(null, 5000)).isEmpty();
        assertThat(ByteRange.parse("   ", 5000)).isEmpty();
    }

    @Test
    void rejectsOutOfBoundsOrMalformedRanges() {
        assertThatThrownBy(() -> ByteRange.parse("bytes=10000-10500", 10_000))
                .isInstanceOf(InvalidByteRangeException.class);
        assertThatThrownBy(() -> ByteRange.parse("bytes=500-200", 10_000))
                .isInstanceOf(InvalidByteRangeException.class);
        assertThatThrownBy(() -> ByteRange.parse("items=0-10", 10_000))
                .isInstanceOf(InvalidByteRangeException.class);
    }
}
