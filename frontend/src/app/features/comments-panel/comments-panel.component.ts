import { DatePipe } from '@angular/common';
import { Component, DestroyRef, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { forkJoin, of, Subscription } from 'rxjs';
import { AnnotationApiService, SavedAnnotation } from '../../core/services/annotation-api.service';
import { FormsModule } from '@angular/forms';
import {
  AuditAction,
  CommentAuditEntry,
  CommentItem
} from '../../core/models/comment.model';
import { MediaObject } from '../../core/models/media.model';
import { CommentApiService } from '../../core/services/comment-api.service';

@Component({
  selector: 'app-comments-panel',
  standalone: true,
  imports: [FormsModule, DatePipe],
  templateUrl: './comments-panel.component.html',
  styleUrl: './comments-panel.component.scss'
})
export class CommentsPanelComponent {
  private readonly commentApi = inject(CommentApiService);
  private readonly annotationApi = inject(AnnotationApiService);
  private readonly destroy = inject(DestroyRef);
  private auditRequest?: Subscription;

  readonly media = input.required<MediaObject>();
  private readonly mediaId = computed(() => this.media().id);
  readonly currentUser = input.required<string>();
  readonly activePage = input<number | null>(null);
  readonly activeVideoSeconds = input<number | null>(null);

  readonly commentCountChange = output<number>();
  readonly jumpToVideoTime = output<number>();

  readonly activeTab = signal<'COMMENTS' | 'AUDIT'>('COMMENTS');
  readonly comments = signal<CommentItem[]>([]);
  readonly auditEntries = signal<(CommentAuditEntry | (SavedAnnotation & { action: 'ANNOTATION_SAVED' }))[]>([]);
  readonly loading = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);

  // Formular für neuen Kommentar
  readonly newCommentText = signal<string>('');
  readonly attachPositionRef = signal<boolean>(true);
  readonly submitting = signal<boolean>(false);

  // Inline-Bearbeitungszustand
  readonly editingCommentId = signal<string | null>(null);
  readonly editingContent = signal<string>('');

  // Einzelkommentar-Historie (aufklappbar)
  readonly expandedHistoryId = signal<string | null>(null);
  readonly singleCommentAudit = signal<Partial<Record<string, CommentAuditEntry[]>>>({});

  constructor() {
    this.annotationApi.savedMedia.pipe(takeUntilDestroyed()).subscribe(id => {
      if (id === this.mediaId()) this.loadMediaAudit(id);
    });
    effect(() => {
      this.editingCommentId.set(null);
      this.expandedHistoryId.set(null);
      this.auditEntries.set([]);
      const id = this.mediaId();
      untracked(() => this.refreshAll(id));
    });
  }

  switchTab(tab: 'COMMENTS' | 'AUDIT'): void {
    this.activeTab.set(tab);
    if (tab === 'AUDIT') {
      this.loadMediaAudit(this.media().id);
    }
  }

  submitNewComment(): void {
    const content = this.newCommentText().trim();
    if (!content || this.submitting()) {
      return;
    }

    const mediaObj = this.media();
    const attach = this.attachPositionRef();
    const pageNumber =
      attach && mediaObj.mediaType === 'DOCUMENT' ? (this.activePage() ?? 1) : null;
    const videoTimestampSeconds =
      attach && mediaObj.mediaType === 'VIDEO' ? (this.activeVideoSeconds() ?? 0) : null;

    this.submitting.set(true);
    this.errorMessage.set(null);

    this.commentApi
      .createComment(mediaObj.id, {
        author: this.currentUser(),
        content,
        pageNumber,
        videoTimestampSeconds
      })
      .subscribe({
        next: () => {
          this.newCommentText.set('');
          this.submitting.set(false);
          this.refreshAll(mediaObj.id);
        },
        error: () => {
          this.submitting.set(false);
          this.errorMessage.set('Kommentar konnte nicht gespeichert werden.');
        }
      });
  }

  startEdit(comment: CommentItem): void {
    this.editingCommentId.set(comment.id);
    this.editingContent.set(comment.content);
  }

  cancelEdit(): void {
    this.editingCommentId.set(null);
    this.editingContent.set('');
  }

  saveEdit(comment: CommentItem): void {
    const updated = this.editingContent().trim();
    if (!updated) {
      return;
    }
    const mediaId = this.media().id;
    this.commentApi
      .updateComment(mediaId, comment.id, {
        actor: this.currentUser(),
        content: updated
      })
      .subscribe({
        next: () => {
          this.editingCommentId.set(null);
          this.refreshAll(mediaId);
          if (this.expandedHistoryId() === comment.id) {
            this.loadSingleHistory(comment.id);
          }
        },
        error: () => {
          this.errorMessage.set('Änderung konnte nicht gespeichert werden.');
        }
      });
  }

  removeComment(comment: CommentItem): void {
    const mediaId = this.media().id;
    this.commentApi.deleteComment(mediaId, comment.id, this.currentUser()).subscribe({
      next: () => {
        if (this.editingCommentId() === comment.id) {
          this.cancelEdit();
        }
        this.refreshAll(mediaId);
      },
      error: () => {
        this.errorMessage.set('Kommentar konnte nicht gelöscht werden.');
      }
    });
  }

  toggleCommentHistory(commentId: string): void {
    if (this.expandedHistoryId() === commentId) {
      this.expandedHistoryId.set(null);
      return;
    }
    this.expandedHistoryId.set(commentId);
    this.loadSingleHistory(commentId);
  }

  actionLabel(action: AuditAction | 'ANNOTATION_SAVED'): string {
    switch (action) {
      case 'ANNOTATION_SAVED':
        return 'Annotation gespeichert';
      case 'CREATED':
        return 'Erstellt';
      case 'UPDATED':
        return 'Bearbeitet';
      case 'DELETED':
        return 'Gelöscht';
    }
  }

  formatTimestamp(seconds: number): string {
    const mins = Math.floor(seconds / 60);
    const secs = seconds % 60;
    return `${mins}:${secs.toString().padStart(2, '0')}`;
  }

  private refreshAll(mediaId: string): void {
    this.loading.set(true);
    this.errorMessage.set(null);

    this.commentApi.listComments(mediaId).subscribe({
      next: (items) => {
        if (mediaId !== this.mediaId()) return;
        this.comments.set(items);
        this.commentCountChange.emit(items.length);
        this.loading.set(false);
      },
      error: () => {
        this.loading.set(false);
        this.errorMessage.set('Kommentare konnten nicht geladen werden.');
      }
    });

    this.loadMediaAudit(mediaId);
  }

  private loadMediaAudit(mediaId: string): void {
    if (mediaId !== this.mediaId()) return;
    this.auditRequest?.unsubscribe();
    this.auditRequest = forkJoin({
      comments: this.commentApi.listMediaAudit(mediaId),
      annotations: this.media().mediaType === 'DOCUMENT' ? this.annotationApi.audit(mediaId) : of([])
    }).pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: ({comments, annotations}) => {
        if (mediaId !== this.mediaId()) return;
        const entries = [...comments, ...annotations.map(entry => ({...entry, action: 'ANNOTATION_SAVED' as const}))];
        this.auditEntries.set(entries.sort((a, b) => Date.parse(b.occurredAt) - Date.parse(a.occurredAt)));
      },
      error: () => this.errorMessage.set('Das Protokoll konnte nicht vollständig geladen werden.')
    });
  }

  private loadSingleHistory(commentId: string): void {
    this.commentApi.listCommentAudit(this.media().id, commentId).subscribe({
      next: (entries) => {
        this.singleCommentAudit.update((prev) => ({ ...prev, [commentId]: entries }));
      },
      error: () => undefined
    });
  }
}
