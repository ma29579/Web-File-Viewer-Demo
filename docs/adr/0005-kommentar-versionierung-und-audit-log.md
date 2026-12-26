# ADR-0005: Kollaborative Kommentare mit unveränderlichem Änderungsprotokoll (Audit-Log)

- **Status:** Akzeptiert
- **Datum:** 2026-12-26
- **Bezug:** `user-02`

## Kontext

Anwender:innen möchten Kommentare zu angezeigten Dokumenten und Videos erfassen, gemeinsam einsehen sowie Kommentare anderer Nutzer:innen bearbeiten und löschen können. Dabei muss **jede Kommentaränderung protokolliert und lückenlos nachvollziehbar** sein (`user-02`, Kriterium 3) – auch dann, wenn ein Kommentar mehrfach editiert oder endgültig gelöscht wurde.

## Entscheidung

1. **Zwei getrennte PostgreSQL-Tabellen:**
   - `comments`: Aktueller Bestand sichtbarer Kommentare zu einem `media_object` (inkl. `author`, `content`, optionalem Seiten- bzw. Zeitstempel-Bezug, `created_at`, `updated_at`).
   - `comment_audit_entries`: Unveränderliches Append-Only-Protokoll (`comment_id`, `media_object_id`, `action` ∈ `{CREATED, UPDATED, DELETED}`, `actor`, `previous_content`, `new_content`, `occurred_at`).
2. **Transaktionale Protokollierung:**
   - Jede schreibende Operation im `CommentService` (`create`, `update`, `delete`) speichert innerhalb derselben `@Transactional`-Methode sowohl die Bestandsänderung als auch den zugehörigen `CommentAuditEntry`.
   - `comment_id` in `comment_audit_entries` besitzt bewusst keinen `ON DELETE CASCADE`-Fremdschlüssel auf `comments`, damit die komplette Historie eines gelöschten Kommentars dauerhaft erhalten bleibt.
3. **REST-Endpunkte & UI-Transparenz:**
   - `GET /api/v1/media/{mediaId}/comments` liefert die aktiven Kommentare.
   - `GET /api/v1/media/{mediaId}/comments/audit` sowie `GET /api/v1/media/{mediaId}/comments/{commentId}/audit` liefern das vollständige Änderungsprotokoll mit Vorher-/Nachher-Werten, Zeitstempel und handelnder Person (`actor`).

## Konsequenzen

- **Positiv:** 100 % Nachvollziehbarkeit aller Erstellungen, Textänderungen und Löschungen inklusive Diff-Darstellung im Frontend; schlanke Abfragen für den aktuellen Kommentarbestand.
