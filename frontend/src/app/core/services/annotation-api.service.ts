import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Subject, tap } from 'rxjs';

export interface SavedAnnotation {
  annotationId: string;
  kind: 'STAMP' | 'ARROW';
  pageNumber: number;
  actor: string;
  occurredAt: string;
}

@Injectable({ providedIn: 'root' })
export class AnnotationApiService {
  private readonly http = inject(HttpClient);
  private readonly saved = new Subject<string>();
  readonly savedMedia = this.saved.asObservable();

  load(mediaId: string) {
    return this.http.get(`/api/v1/media/${mediaId}/annotations`, { responseType: 'text' });
  }

  save(mediaId: string, annotationId: string, payload: object) {
    return this.http.put(`/api/v1/media/${mediaId}/annotations/${annotationId}`, payload, { responseType: 'text' })
      .pipe(tap(() => this.saved.next(mediaId)));
  }

  audit(mediaId: string) {
    return this.http.get<SavedAnnotation[]>(`/api/v1/media/${mediaId}/annotations/audit`);
  }
}
