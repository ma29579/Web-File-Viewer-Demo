import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  CommentAuditEntry,
  CommentItem,
  CreateCommentPayload,
  UpdateCommentPayload
} from '../models/comment.model';

@Injectable({ providedIn: 'root' })
export class CommentApiService {
  private readonly http = inject(HttpClient);

  listComments(mediaId: string): Observable<CommentItem[]> {
    return this.http.get<CommentItem[]>(`/api/v1/media/${mediaId}/comments`);
  }

  createComment(mediaId: string, payload: CreateCommentPayload): Observable<CommentItem> {
    return this.http.post<CommentItem>(`/api/v1/media/${mediaId}/comments`, payload);
  }

  updateComment(
    mediaId: string,
    commentId: string,
    payload: UpdateCommentPayload
  ): Observable<CommentItem> {
    return this.http.put<CommentItem>(
      `/api/v1/media/${mediaId}/comments/${commentId}`,
      payload
    );
  }

  deleteComment(mediaId: string, commentId: string, actor: string): Observable<void> {
    const params = new HttpParams().set('actor', actor.trim() || 'Unbekannte:r Nutzer:in');
    return this.http.delete<void>(`/api/v1/media/${mediaId}/comments/${commentId}`, { params });
  }

  listMediaAudit(mediaId: string): Observable<CommentAuditEntry[]> {
    return this.http.get<CommentAuditEntry[]>(`/api/v1/media/${mediaId}/comments/audit`);
  }

  listCommentAudit(mediaId: string, commentId: string): Observable<CommentAuditEntry[]> {
    return this.http.get<CommentAuditEntry[]>(
      `/api/v1/media/${mediaId}/comments/${commentId}/audit`
    );
  }
}
