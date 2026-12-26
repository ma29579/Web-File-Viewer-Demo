export type MediaType = 'DOCUMENT' | 'VIDEO';

export interface MediaObject {
  id: string;
  title: string;
  description: string | null;
  mediaType: MediaType;
  contentType: string;
  fileName: string;
  sizeBytes: number;
  pageCount: number | null;
  durationSeconds: number | null;
  commentCount: number;
  streamUrl: string;
  createdAt: string;
}
