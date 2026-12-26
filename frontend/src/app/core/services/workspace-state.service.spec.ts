import { TestBed } from '@angular/core/testing';
import { MediaObject } from '../models/media.model';
import { WorkspaceStateService } from './workspace-state.service';

const DEMO_ITEMS: MediaObject[] = [
  {
    id: 'doc-1',
    title: 'Architektur-Spezifikation',
    description: 'Dokument 1',
    mediaType: 'DOCUMENT',
    contentType: 'application/pdf',
    fileName: 'doc1.pdf',
    sizeBytes: 4096,
    pageCount: 6,
    durationSeconds: null,
    commentCount: 1,
    streamUrl: '/api/v1/media/doc-1/stream',
    createdAt: '2026-12-26T08:00:00Z'
  },
  {
    id: 'doc-2',
    title: 'Sicherheitskonzept',
    description: 'Dokument 2',
    mediaType: 'DOCUMENT',
    contentType: 'application/pdf',
    fileName: 'doc2.pdf',
    sizeBytes: 5120,
    pageCount: 5,
    durationSeconds: null,
    commentCount: 0,
    streamUrl: '/api/v1/media/doc-2/stream',
    createdAt: '2026-12-26T08:05:00Z'
  },
  {
    id: 'vid-1',
    title: 'Onboarding Video',
    description: 'Video 1',
    mediaType: 'VIDEO',
    contentType: 'video/mp4',
    fileName: 'vid1.mp4',
    sizeBytes: 250000,
    pageCount: null,
    durationSeconds: 8,
    commentCount: 0,
    streamUrl: '/api/v1/media/vid-1/stream',
    createdAt: '2026-12-26T08:10:00Z'
  },
  {
    id: 'vid-2',
    title: 'Architektur Video',
    description: 'Video 2',
    mediaType: 'VIDEO',
    contentType: 'video/mp4',
    fileName: 'vid2.mp4',
    sizeBytes: 300000,
    pageCount: null,
    durationSeconds: 10,
    commentCount: 0,
    streamUrl: '/api/v1/media/vid-2/stream',
    createdAt: '2026-12-26T08:15:00Z'
  }
];

describe('WorkspaceStateService (Multi-Dokument & Einzel-Video-Regel)', () => {
  let service: WorkspaceStateService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(WorkspaceStateService);
    service.setMediaCatalog(DEMO_ITEMS);
  });

  it('öffnet initial das erste Dokument mit seinem Backend-Titel', () => {
    expect(service.mode()).toBe('DOCUMENTS');
    expect(service.openDocuments().map((d) => d.title)).toEqual(['Architektur-Spezifikation']);
    expect(service.activeContextMedia()?.id).toBe('doc-1');
  });

  it('erlaubt das gleichzeitige Öffnen mehrerer PDF-Dokumente und Navigation zwischen ihnen', () => {
    service.toggleDocumentParallel('doc-2');

    expect(service.mode()).toBe('DOCUMENTS');
    expect(service.openDocumentIds()).toEqual(['doc-1', 'doc-2']);
    expect(service.activeDocumentId()).toBe('doc-2');

    service.focusDocument('doc-1');
    expect(service.activeDocumentId()).toBe('doc-1');
    expect(service.activeContextMedia()?.title).toBe('Architektur-Spezifikation');
  });

  it('zeigt Videos strikt einzeln an und ersetzt ein laufendes Video beim Wechsel', () => {
    service.toggleDocumentParallel('doc-2');
    expect(service.openDocumentIds().length).toBe(2);

    service.openVideoExclusive('vid-1');
    expect(service.mode()).toBe('VIDEO');
    expect(service.activeVideo()?.id).toBe('vid-1');
    expect(service.activeContextMedia()?.id).toBe('vid-1');

    // Wechsel auf zweites Video ersetzt das erste Video exklusiv
    service.openVideoExclusive('vid-2');
    expect(service.mode()).toBe('VIDEO');
    expect(service.activeVideo()?.id).toBe('vid-2');

    // Rückkehr zu den zuvor geöffneten Dokumenten stellt die Mehrfachansicht wieder her
    service.returnToOpenDocuments();
    expect(service.mode()).toBe('DOCUMENTS');
    expect(service.openDocumentIds()).toEqual(['doc-1', 'doc-2']);
  });
});
