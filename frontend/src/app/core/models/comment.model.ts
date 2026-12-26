export type AuditAction = 'CREATED' | 'UPDATED' | 'DELETED';

export interface CommentItem {
  id: string;
  mediaObjectId: string;
  author: string;
  content: string;
  pageNumber: number | null;
  videoTimestampSeconds: number | null;
  createdAt: string;
  updatedAt: string;
  edited: boolean;
}

export interface CreateCommentPayload {
  author: string;
  content: string;
  pageNumber?: number | null;
  videoTimestampSeconds?: number | null;
}

export interface UpdateCommentPayload {
  actor: string;
  content: string;
}

export interface CommentAuditEntry {
  id: string;
  commentId: string;
  mediaObjectId: string;
  action: AuditAction;
  actor: string;
  previousContent: string | null;
  newContent: string | null;
  occurredAt: string;
}
