import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MediaObject } from '../../core/models/media.model';
import { CommentsPanelComponent } from './comments-panel.component';

const SAMPLE_DOC: MediaObject = {
  id: 'doc-100',
  title: 'Architektur-Spezifikation',
  description: 'Testdokument',
  mediaType: 'DOCUMENT',
  contentType: 'application/pdf',
  fileName: 'spec.pdf',
  sizeBytes: 8192,
  pageCount: 6,
  durationSeconds: null,
  commentCount: 1,
  streamUrl: '/api/v1/media/doc-100/stream',
  createdAt: '2026-12-26T08:00:00Z'
};

describe('CommentsPanelComponent (user-02: Kommentare & Änderungsprotokoll)', () => {
  let fixture: ComponentFixture<CommentsPanelComponent>;
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CommentsPanelComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();

    fixture = TestBed.createComponent(CommentsPanelComponent);
    httpMock = TestBed.inject(HttpTestingController);

    fixture.componentRef.setInput('media', SAMPLE_DOC);
    fixture.componentRef.setInput('currentUser', 'Markus Weber');
    fixture.componentRef.setInput('activePage', 2);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('lädt bei einer neuen Kommentaranzahl für dasselbe Dokument nicht erneut', () => {
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/media/doc-100/comments').flush([]);
    httpMock.expectOne('/api/v1/media/doc-100/comments/audit').flush([]);
    httpMock.expectOne('/api/v1/media/doc-100/annotations/audit').flush([]);
    fixture.componentRef.setInput('media', { ...SAMPLE_DOC, commentCount: 0 });
    fixture.detectChanges();
    httpMock.expectNone(req => req.url.startsWith('/api/v1/media/'));
  });

  it('lädt Kommentare sowie das Änderungsprotokoll und erlaubt Bearbeiten durch andere Nutzer:innen', () => {
    fixture.detectChanges();

    const commentsReq = httpMock.expectOne('/api/v1/media/doc-100/comments');
    commentsReq.flush([
      {
        id: 'c-1',
        mediaObjectId: 'doc-100',
        author: 'Anna Müller',
        content: 'Ursprünglicher Hinweis',
        pageNumber: 2,
        videoTimestampSeconds: null,
        createdAt: '2026-12-26T08:00:00Z',
        updatedAt: '2026-12-26T08:00:00Z',
        edited: false
      }
    ]);

    const auditReq = httpMock.expectOne('/api/v1/media/doc-100/comments/audit');
    httpMock.expectOne('/api/v1/media/doc-100/annotations/audit').flush([]);
    auditReq.flush([
      {
        id: 'a-1',
        commentId: 'c-1',
        mediaObjectId: 'doc-100',
        action: 'CREATED',
        actor: 'Anna Müller',
        previousContent: null,
        newContent: 'Ursprünglicher Hinweis',
        occurredAt: '2026-12-26T08:00:00Z'
      }
    ]);

    fixture.detectChanges();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Anna Müller');
    expect(compiled.textContent).toContain('Ursprünglicher Hinweis');

    // Markus Weber bearbeitet den Kommentar von Anna Müller
    const component = fixture.componentInstance;
    component.startEdit(component.comments()[0]);
    component.editingContent.set('Ergänzter Hinweis durch Markus');
    component.saveEdit(component.comments()[0]);

    const putReq = httpMock.expectOne('/api/v1/media/doc-100/comments/c-1');
    expect(putReq.request.method).toBe('PUT');
    expect(putReq.request.body).toEqual({
      actor: 'Markus Weber',
      content: 'Ergänzter Hinweis durch Markus'
    });
    putReq.flush({
      id: 'c-1',
      mediaObjectId: 'doc-100',
      author: 'Anna Müller',
      content: 'Ergänzter Hinweis durch Markus',
      pageNumber: 2,
      videoTimestampSeconds: null,
      createdAt: '2026-12-26T08:00:00Z',
      updatedAt: '2026-12-26T08:10:00Z',
      edited: true
    });

    // Nach dem Speichern werden Kommentare und Audit-Log neu geladen
    httpMock.expectOne('/api/v1/media/doc-100/comments').flush([]);
    httpMock.expectOne('/api/v1/media/doc-100/comments/audit').flush([]);
    httpMock.expectOne('/api/v1/media/doc-100/annotations/audit').flush([]);
  });
});
