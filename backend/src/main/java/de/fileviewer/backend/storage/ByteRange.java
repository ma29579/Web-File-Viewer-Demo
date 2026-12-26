package de.fileviewer.backend.storage;

import java.util.Optional;

/**
 * Repräsentiert einen validierten HTTP-Byte-Range gemäß RFC 9110 (inklusives Start- und End-Byte).
 */
public record ByteRange(long start, long end, long totalLength) {

    public long contentLength() {
        return (end - start) + 1;
    }

    public String toContentRangeHeader() {
        return "bytes " + start + "-" + end + "/" + totalLength;
    }

    public String toS3RangeHeader() {
        return "bytes=" + start + "-" + end;
    }

    public static Optional<ByteRange> parse(String rangeHeader, long totalLength) {
        if (rangeHeader == null || rangeHeader.isBlank()) {
            return Optional.empty();
        }
        if (totalLength <= 0) {
            throw new InvalidByteRangeException("Leere Datei unterstützt keine Byte-Ranges.", totalLength);
        }

        String trimmed = rangeHeader.trim();
        if (!trimmed.startsWith("bytes=")) {
            throw new InvalidByteRangeException("Nur 'bytes'-Ranges werden unterstützt.", totalLength);
        }

        String spec = trimmed.substring("bytes=".length()).trim();
        // Bei Multi-Range-Anfragen bedienen wir den ersten angeforderten Bereich oder lehnen ungültige Syntax ab
        int commaIdx = spec.indexOf(',');
        if (commaIdx >= 0) {
            spec = spec.substring(0, commaIdx).trim();
        }

        int dashIdx = spec.indexOf('-');
        if (dashIdx < 0) {
            throw new InvalidByteRangeException("Ungültiges Range-Format: '-' fehlt.", totalLength);
        }

        String startPart = spec.substring(0, dashIdx).trim();
        String endPart = spec.substring(dashIdx + 1).trim();

        try {
            long start;
            long end;
            if (startPart.isEmpty()) {
                // Suffix-Range: bytes=-500 (letzte N Bytes)
                if (endPart.isEmpty()) {
                    throw new InvalidByteRangeException("Leerer Range-Ausdruck.", totalLength);
                }
                long suffixLength = Long.parseLong(endPart);
                if (suffixLength <= 0) {
                    throw new InvalidByteRangeException("Suffix-Länge muss größer als 0 sein.", totalLength);
                }
                start = Math.max(0, totalLength - suffixLength);
                end = totalLength - 1;
            } else {
                start = Long.parseLong(startPart);
                if (start < 0 || start >= totalLength) {
                    throw new InvalidByteRangeException(
                            "Range-Start liegt außerhalb der Dateigröße (" + totalLength + " Bytes).",
                            totalLength
                    );
                }
                if (endPart.isEmpty()) {
                    end = totalLength - 1;
                } else {
                    end = Long.parseLong(endPart);
                    if (end < start) {
                        throw new InvalidByteRangeException("Range-Ende darf nicht kleiner als Range-Start sein.", totalLength);
                    }
                    end = Math.min(end, totalLength - 1);
                }
            }
            return Optional.of(new ByteRange(start, end, totalLength));
        } catch (NumberFormatException ex) {
            throw new InvalidByteRangeException("Nicht-numerische Byte-Angabe im Range-Header.", totalLength);
        }
    }
}
