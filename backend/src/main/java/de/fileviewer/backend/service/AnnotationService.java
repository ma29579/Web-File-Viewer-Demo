package de.fileviewer.backend.service;

import de.fileviewer.backend.domain.MediaObject;
import de.fileviewer.backend.domain.MediaType;
import de.fileviewer.backend.repository.MediaObjectRepository;
import de.fileviewer.backend.storage.ObjectStoragePort;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

@Service
public class AnnotationService {
    public static final String CONTENT_TYPE = "application/vnd.adobe.xfdf";
    private static final String NS = "http://ns.adobe.com/xfdf/";
    private static final DateTimeFormatter PDF_DATE = DateTimeFormatter.ofPattern("'D:'yyyyMMddHHmmssX", java.util.Locale.ROOT).withZone(ZoneOffset.UTC);
    private static final byte[] EMPTY = ("<xfdf xmlns=\"" + NS + "\" xml:space=\"preserve\"><annots/></xfdf>").getBytes(StandardCharsets.UTF_8);

    public enum Kind { STAMP, ARROW }
    public record Point(@NotNull Double x, @NotNull Double y) {
        boolean finite() { return Double.isFinite(x) && Double.isFinite(y); }
        String coordinates() { return x + "," + y; }
    }
    /** Zero-based page; start/end are PDF user-space coordinates (opposite corners for stamps). */
    public record Mark(@NotNull Kind kind, @NotNull @PositiveOrZero Integer page,
                       @Valid @NotNull Point start, @Valid @NotNull Point end, @Size(max = 120) String actor) {}

    public record SavedAnnotation(UUID annotationId, Kind kind, int pageNumber, String actor, Instant occurredAt) {}

    private final MediaObjectRepository media;
    private final ObjectStoragePort storage;

    public AnnotationService(MediaObjectRepository media, ObjectStoragePort storage) {
        this.media = media;
        this.storage = storage;
    }

    public byte[] get(UUID id) throws IOException {
        requireDocument(media.findById(id).orElseThrow(() -> new ResourceNotFoundException("Medium nicht gefunden.")));
        return read(key(id));
    }

    public List<SavedAnnotation> audit(UUID id) throws IOException {
        var xml = parse(get(id));
        var nodes = xml.getElementsByTagNameNS(NS, "annots").item(0).getChildNodes();
        var events = new ArrayList<SavedAnnotation>();
        for (int i = 0; i < nodes.getLength(); i++) {
            // Earlier XFDF files contain geometry only. Do not invent a historical save time.
            if (nodes.item(i) instanceof Element mark && mark.hasAttribute("creationdate")) {
                events.add(new SavedAnnotation(UUID.fromString(mark.getAttribute("name")),
                        mark.getLocalName().equals("stamp") ? Kind.STAMP : Kind.ARROW,
                        Integer.parseInt(mark.getAttribute("page")) + 1, mark.getAttribute("title"),
                        PDF_DATE.parse(mark.getAttribute("creationdate"), Instant::from)));
            }
        }
        return events.reversed();
    }

    private static Document parse(byte[] bytes) throws IOException {
        try {
            var factory = DocumentBuilderFactory.newNSInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            return factory.newDocumentBuilder().parse(new ByteArrayInputStream(bytes));
        } catch (javax.xml.parsers.ParserConfigurationException | org.xml.sax.SAXException ex) {
            throw new IOException("XFDF-Dokument konnte nicht gelesen werden.", ex);
        }
    }

    @Transactional
    public byte[] save(UUID id, UUID annotationId, Mark mark) throws IOException {
        // Serialize read–append–replace across backend instances, including the first save.
        var document = media.lockForAnnotationUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Medium nicht gefunden."));
        requireDocument(document);
        Point a = mark.start(), b = mark.end();
        if ((document.getPageCount() != null && mark.page() >= document.getPageCount()) ||
                !a.finite() || !b.finite() || a.equals(b) ||
                (mark.kind() == Kind.STAMP && (a.x().equals(b.x()) || a.y().equals(b.y())))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ungültige Seite oder Koordinaten.");
        }
        String key = key(id);
        byte[] previous = read(key);
        try {
            Document xml = parse(previous);
            Element annotations = (Element) xml.getElementsByTagNameNS(NS, "annots").item(0);
            Element entry = xml.createElementNS(NS, mark.kind() == Kind.STAMP ? "stamp" : "line");
            entry.setAttribute("name", annotationId.toString());
            entry.setAttribute("page", mark.page().toString());
            entry.setAttribute("rect", Math.min(a.x(), b.x()) + "," + Math.min(a.y(), b.y()) + "," + Math.max(a.x(), b.x()) + "," + Math.max(a.y(), b.y()));
            entry.setAttribute("color", "#B42318");
            if (mark.kind() == Kind.STAMP) {
                entry.setAttribute("icon", "Approved");
            } else {
                entry.setAttribute("start", a.coordinates());
                entry.setAttribute("end", b.coordinates());
                entry.setAttribute("tail", "ClosedArrow");
            }
            for (var node = annotations.getFirstChild(); node != null; node = node.getNextSibling()) {
                if (node instanceof Element existing && existing.getAttribute("name").equals(annotationId.toString())) {
                    if (sameMark(existing, entry)) return previous;
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Annotations-ID ist bereits vergeben.");
                }
            }
            // Both facts become visible in the same atomic XFDF write. A retry retains the original attribution.
            entry.setAttribute("creationdate", PDF_DATE.format(Instant.now()));
            entry.setAttribute("title", mark.actor() == null || mark.actor().isBlank() ? "Unbekannt" : mark.actor().strip());
            annotations.appendChild(entry);
            var output = new ByteArrayOutputStream();
            TransformerFactory.newInstance().newTransformer().transform(new DOMSource(xml), new StreamResult(output));
            byte[] bytes = output.toByteArray();
            storage.putObject(key, CONTENT_TYPE, bytes.length, new ByteArrayInputStream(bytes));
            return bytes;
        } catch (javax.xml.transform.TransformerException ex) {
            throw new IOException("XFDF-Dokument konnte nicht verarbeitet werden.", ex);
        }
    }

    private static String key(UUID id) { return "annotations/" + id + ".xfdf"; }

    private static boolean sameMark(Element existing, Element entry) {
        if (!existing.getLocalName().equals(entry.getLocalName())) return false;
        var attributes = entry.getAttributes();
        for (int i = 0; i < attributes.getLength(); i++) {
            var attribute = attributes.item(i);
            if (!attribute.getNodeValue().equals(existing.getAttribute(attribute.getNodeName()))) return false;
        }
        return true;
    }

    private static void requireDocument(MediaObject media) {
        if (media.getMediaType() != MediaType.DOCUMENT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Annotationen sind nur für PDFs verfügbar.");
        }
    }

    private byte[] read(String key) throws IOException {
        var existing = storage.openIfPresent(key);
        if (existing.isEmpty()) return EMPTY;
        try (var in = existing.get().inputStream()) {
            return in.readAllBytes();
        }
    }
}
