import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('./features/viewer-shell/viewer-shell.component').then(
        (m) => m.ViewerShellComponent
      )
  },
  {
    path: '**',
    redirectTo: ''
  }
];
