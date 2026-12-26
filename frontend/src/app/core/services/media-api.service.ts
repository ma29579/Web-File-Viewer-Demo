import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { MediaObject, MediaType } from '../models/media.model';

@Injectable({ providedIn: 'root' })
export class MediaApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/media';

  listMedia(type?: MediaType): Observable<MediaObject[]> {
    let params = new HttpParams();
    if (type) {
      params = params.set('type', type);
    }
    return this.http.get<MediaObject[]>(this.baseUrl, { params });
  }

  getMediaById(id: string): Observable<MediaObject> {
    return this.http.get<MediaObject>(`${this.baseUrl}/${id}`);
  }

  uploadMedia(file: File, title: string, description: string): Observable<MediaObject> {
    const formData = new FormData();
    formData.append('file', file);
    if (title.trim()) {
      formData.append('title', title.trim());
    }
    if (description.trim()) {
      formData.append('description', description.trim());
    }
    return this.http.post<MediaObject>(this.baseUrl, formData);
  }

  resolveStreamUrl(media: MediaObject): string {
    return media.streamUrl || `${this.baseUrl}/${media.id}/stream`;
  }
}
