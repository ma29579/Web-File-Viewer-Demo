import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute } from '@angular/router';
import { BehaviorSubject, catchError, combineLatest, forkJoin, map, of, switchMap } from 'rxjs';
import { FormsModule } from '@angular/forms';
import { MediaObject } from '../../core/models/media.model';
import { MediaApiService } from '../../core/services/media-api.service';
import { WorkspaceStateService } from '../../core/services/workspace-state.service';
import { CommentsPanelComponent } from '../comments-panel/comments-panel.component';
import { PdfViewerComponent } from '../pdf-viewer/pdf-viewer.component';
import { VideoViewerComponent } from '../video-viewer/video-viewer.component';

@Component({
  selector: 'app-viewer-shell',
  standalone: true,
  imports: [FormsModule, PdfViewerComponent, VideoViewerComponent, CommentsPanelComponent],
  templateUrl: './viewer-shell.component.html',
  styleUrl: './viewer-shell.component.scss'
})
export class ViewerShellComponent {
  private readonly mediaApi = inject(MediaApiService);
  readonly reload = new BehaviorSubject<void>(undefined);
  readonly state = inject(WorkspaceStateService);

  readonly loadingCatalog = signal<boolean>(true);
  readonly catalogError = signal<string | null>(null);
  readonly searchQuery = signal<string>('');
  readonly catalogFilter = signal<'ALL' | 'DOCUMENT' | 'VIDEO'>('ALL');
  readonly showCommentsSidebar = signal<boolean>(true);

  // Benutzerwechsel (für user-02 Mehrbenutzer-Tests)
  readonly customUserInput = signal<string>('');
  readonly editingUser = signal<boolean>(false);

  // Video-Sprungziel aus Kommentar-Zeitstempel
  readonly videoJumpTarget = signal<{ seconds: number; token: number } | null>(null);

  readonly filteredDocuments = computed(() => {
    if (this.catalogFilter() === 'VIDEO') {
      return [];
    }
    const q = this.searchQuery().trim().toLowerCase();
    return this.state
      .documents()
      .filter(
        (doc) =>
          !q ||
          doc.title.toLowerCase().includes(q) ||
          (doc.description ?? '').toLowerCase().includes(q)
      );
  });

  readonly filteredVideos = computed(() => {
    if (this.catalogFilter() === 'DOCUMENT') {
      return [];
    }
    const q = this.searchQuery().trim().toLowerCase();
    return this.state
      .videos()
      .filter(
        (vid) =>
          !q ||
          vid.title.toLowerCase().includes(q) ||
          (vid.description ?? '').toLowerCase().includes(q)
      );
  });

  readonly visibleDocumentsInStage = computed(() => {
    const open = this.state.openDocuments();
    if (this.state.documentLayout() === 'FOCUS') {
      const activeId = this.state.activeDocumentId();
      const match = open.find((d) => d.id === activeId) ?? open[0];
      return match ? [match] : [];
    }
    return open;
  });

  readonly activeDocumentPage = computed(() => {
    const active = this.state.activeContextMedia();
    if (!active || active.mediaType !== 'DOCUMENT') {
      return null;
    }
    return this.state.documentPageMap()[active.id] ?? 1;
  });

  constructor() {
    combineLatest([inject(ActivatedRoute).queryParamMap, this.reload]).pipe(
      switchMap(([params]) => {
        this.state.setMediaCatalog([]);
        this.searchQuery.set('');
        this.catalogFilter.set('ALL');
        this.videoJumpTarget.set(null);
        this.catalogError.set(null);
        this.loadingCatalog.set(true);

        const requested = [...new Set(params.getAll('mediaId').map(id => id.toLowerCase()))];
        const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
        const requests = requested.filter(id => uuid.test(id)).map(id =>
          this.mediaApi.getMediaById(id).pipe(catchError(() => of(null)))
        );
        const result = requests.length ? forkJoin(requests) : of([]);
        return result.pipe(map(results => ({ requested, items: results.filter(item => item !== null) })));
      }),
      takeUntilDestroyed()
    ).subscribe(({ requested, items }) => {
        this.state.setMediaCatalog(items);
        this.loadingCatalog.set(false);
        if (items.length < requested.length) {
          this.catalogError.set('Eine oder mehrere Medien-IDs sind ungültig oder nicht abrufbar.');
        }
    });
  }

  isDocumentOpen(docId: string): boolean {
    return this.state.mode() === 'DOCUMENTS' && this.state.openDocumentIds().includes(docId);
  }

  isDocumentRemembered(docId: string): boolean {
    return this.state.openDocumentIds().includes(docId);
  }

  selectPresetUser(name: string): void {
    this.state.setCurrentUser(name);
    this.editingUser.set(false);
  }

  applyCustomUser(): void {
    const val = this.customUserInput().trim();
    if (val) {
      this.state.setCurrentUser(val);
      this.customUserInput.set('');
      this.editingUser.set(false);
    }
  }

  handleVideoJump(seconds: number): void {
    this.videoJumpTarget.set({ seconds, token: Date.now() });
  }

  formatSize(bytes: number): string {
    if (bytes < 1024) {
      return `${bytes} B`;
    }
    if (bytes < 1024 * 1024) {
      return `${(bytes / 1024).toFixed(0)} KB`;
    }
    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
  }

  trackById(_: number, item: MediaObject): string {
    return item.id;
  }
}
