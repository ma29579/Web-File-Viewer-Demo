import {
  Component,
  ElementRef,
  effect,
  inject,
  input,
  output,
  signal,
  viewChild
} from '@angular/core';
import { MediaObject } from '../../core/models/media.model';
import { MediaApiService } from '../../core/services/media-api.service';

@Component({
  selector: 'app-video-viewer',
  standalone: true,
  templateUrl: './video-viewer.component.html',
  styleUrl: './video-viewer.component.scss'
})
export class VideoViewerComponent {
  private readonly mediaApi = inject(MediaApiService);

  readonly media = input.required<MediaObject>();
  readonly jumpRequest = input<{ seconds: number; token: number } | null>(null);

  readonly timeUpdated = output<number>();

  readonly videoElement = viewChild<ElementRef<HTMLVideoElement>>('videoPlayer');

  readonly streamUrl = signal<string>('');
  readonly startupLatencyMs = signal<number | null>(null);
  readonly errorMessage = signal<string | null>(null);

  private loadStartMark = 0;

  constructor() {
    effect(() => {
      const current = this.media();
      if (current) {
        this.startupLatencyMs.set(null);
        this.errorMessage.set(null);
        this.loadStartMark = performance.now();
        this.streamUrl.set(this.mediaApi.resolveStreamUrl(current));
      }
    });

    effect(() => {
      const req = this.jumpRequest();
      const player = this.videoElement()?.nativeElement;
      if (req && player) {
        player.currentTime = req.seconds;
        void player.play().catch(() => undefined);
      }
    });
  }

  onCanPlay(): void {
    if (this.startupLatencyMs() === null && this.loadStartMark > 0) {
      this.startupLatencyMs.set(Math.max(1, Math.round(performance.now() - this.loadStartMark)));
    }
  }

  onTimeUpdate(event: Event): void {
    const video = event.target as HTMLVideoElement;
    this.timeUpdated.emit(Math.floor(video.currentTime));
  }

  onVideoError(): void {
    this.errorMessage.set('Das Video konnte nicht über die Streaming-Schnittstelle geladen werden.');
  }

  formatBytes(bytes: number): string {
    if (bytes < 1024) {
      return `${bytes} B`;
    }
    if (bytes < 1024 * 1024) {
      return `${(bytes / 1024).toFixed(1)} KB`;
    }
    return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
  }
}
