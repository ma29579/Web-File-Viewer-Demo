import { Injectable, computed, signal } from '@angular/core';
import { MediaObject } from '../models/media.model';

export type WorkspaceMode = 'EMPTY' | 'DOCUMENTS' | 'VIDEO';
export type DocumentLayoutMode = 'SPLIT' | 'FOCUS';

@Injectable({ providedIn: 'root' })
export class WorkspaceStateService {
  readonly presetUsers = ['Anna Müller', 'Markus Weber', 'Sabine Klein', 'Lukas Hoffmann'];

  readonly mediaItems = signal<MediaObject[]>([]);
  readonly mode = signal<WorkspaceMode>('EMPTY');
  readonly documentLayout = signal<DocumentLayoutMode>('SPLIT');

  /** Geordnete Liste aller aktuell gleichzeitig geöffneten PDF-Dokumente (user-03, user-04). */
  readonly openDocumentIds = signal<string[]>([]);
  /** Aktuell fokussiertes Dokument innerhalb der geöffneten Dokumente (Navigation & Kommentare). */
  readonly activeDocumentId = signal<string | null>(null);
  /** Exklusiv geöffnetes Video – Videos dürfen niemals gleichzeitig angezeigt werden (user-03, user-04). */
  readonly activeVideoId = signal<string | null>(null);

  readonly currentUser = signal<string>('Anna Müller');
  readonly documentPageMap = signal<Record<string, number>>({});
  readonly currentVideoSeconds = signal<number>(0);

  readonly documents = computed(() =>
    this.mediaItems().filter((item) => item.mediaType === 'DOCUMENT')
  );

  readonly videos = computed(() =>
    this.mediaItems().filter((item) => item.mediaType === 'VIDEO')
  );

  readonly openDocuments = computed(() => {
    const map = new Map(this.documents().map((d) => [d.id, d]));
    return this.openDocumentIds()
      .map((id) => map.get(id))
      .filter((doc): doc is MediaObject => !!doc);
  });

  readonly activeVideo = computed(() => {
    const id = this.activeVideoId();
    if (!id) {
      return null;
    }
    return this.videos().find((v) => v.id === id) ?? null;
  });

  /** Das aktuell für das Kommentar-Panel ausgewählte Medienobjekt (fokussiertes Dokument oder aktives Video). */
  readonly activeContextMedia = computed<MediaObject | null>(() => {
    if (this.mode() === 'VIDEO') {
      return this.activeVideo();
    }
    if (this.mode() === 'DOCUMENTS') {
      const activeId = this.activeDocumentId();
      const openDocs = this.openDocuments();
      return openDocs.find((d) => d.id === activeId) ?? openDocs[0] ?? null;
    }
    return null;
  });

  setMediaCatalog(items: MediaObject[]): void {
    this.mediaItems.set(items);
    this.openDocumentIds.set([]);
    this.activeDocumentId.set(null);
    this.activeVideoId.set(null);
    this.mode.set('EMPTY');
    this.documentPageMap.set({});
    this.currentVideoSeconds.set(0);
    const first = items[0];
    if (first?.mediaType === 'DOCUMENT') {
      this.selectDocument(first.id);
    } else if (first) {
      this.openVideoExclusive(first.id);
    }
  }

  /**
   * Wählt ein Dokument aus: Ist es bereits in der Mehrfachansicht geöffnet, wird es fokussiert;
   * andernfalls wird in den Dokumentenmodus gewechselt und das Dokument angezeigt.
   */
  selectDocument(docId: string): void {
    const doc = this.documents().find((d) => d.id === docId);
    if (!doc) {
      return;
    }
    this.activeVideoId.set(null);
    this.mode.set('DOCUMENTS');

    const currentOpen = this.openDocumentIds();
    if (currentOpen.includes(docId)) {
      this.activeDocumentId.set(docId);
    } else if (currentOpen.length === 0) {
      this.openDocumentIds.set([docId]);
      this.activeDocumentId.set(docId);
    } else {
      // Wenn im Einzelfokus oder nur 1 Dokument offen war, ersetzen wir es beim einfachen Klick;
      // bei aktiver Mehrfachansicht (>1 Dokumente) fügen wir es hinzu oder fokussieren es.
      if (currentOpen.length === 1) {
        this.openDocumentIds.set([docId]);
      } else {
        this.openDocumentIds.set([...currentOpen, docId]);
      }
      this.activeDocumentId.set(docId);
    }
  }

  /**
   * Fügt ein PDF-Dokument gezielt zur parallelen Mehrfachansicht hinzu oder entfernt es daraus (user-03, user-04).
   */
  toggleDocumentParallel(docId: string): void {
    const doc = this.documents().find((d) => d.id === docId);
    if (!doc) {
      return;
    }
    this.activeVideoId.set(null);
    this.mode.set('DOCUMENTS');
    this.documentLayout.set('SPLIT');

    const currentOpen = this.openDocumentIds();
    if (currentOpen.includes(docId)) {
      this.closeDocument(docId);
    } else {
      this.openDocumentIds.set([...currentOpen, docId]);
      this.activeDocumentId.set(docId);
    }
  }

  focusDocument(docId: string): void {
    if (!this.openDocumentIds().includes(docId)) {
      return;
    }
    this.activeVideoId.set(null);
    this.mode.set('DOCUMENTS');
    this.activeDocumentId.set(docId);
  }

  closeDocument(docId: string): void {
    const remaining = this.openDocumentIds().filter((id) => id !== docId);
    this.openDocumentIds.set(remaining);

    if (remaining.length === 0) {
      this.activeDocumentId.set(null);
      if (this.mode() === 'DOCUMENTS') {
        this.mode.set('EMPTY');
      }
      return;
    }

    if (this.activeDocumentId() === docId) {
      this.activeDocumentId.set(remaining[remaining.length - 1]);
    }
  }

  /**
   * Öffnet ein Video strikt exklusiv (user-03, user-04: Videos werden niemals gleichzeitig angezeigt).
   * Zuvor geöffnete Dokument-IDs bleiben im Hintergrund gemerkt, sodass man über die Navigation
   * direkt zurückwechseln kann, werden aber während der Videowiedergabe nicht gleichzeitig angezeigt.
   */
  openVideoExclusive(videoId: string): void {
    const video = this.videos().find((v) => v.id === videoId);
    if (!video) {
      return;
    }
    this.mode.set('VIDEO');
    this.activeVideoId.set(videoId);
    this.currentVideoSeconds.set(0);
  }

  returnToOpenDocuments(): void {
    if (this.openDocumentIds().length === 0) {
      return;
    }
    this.activeVideoId.set(null);
    this.mode.set('DOCUMENTS');
    if (!this.activeDocumentId()) {
      this.activeDocumentId.set(this.openDocumentIds()[0]);
    }
  }

  setDocumentLayout(layout: DocumentLayoutMode): void {
    this.documentLayout.set(layout);
  }

  setCurrentUser(name: string): void {
    const trimmed = name.trim();
    if (trimmed) {
      this.currentUser.set(trimmed);
    }
  }

  updateDocumentPage(docId: string, page: number): void {
    this.documentPageMap.update((prev) => ({ ...prev, [docId]: page }));
  }

  updateCommentCount(mediaId: string, count: number): void {
    this.mediaItems.update((items) => {
      const media = items.find((item) => item.id === mediaId);
      if (!media || media.commentCount === count) return items;
      return items.map((item) => item === media ? { ...media, commentCount: count } : item);
    });
  }
}
