import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

/** Passage entre les campagnes, les annonceurs et les emplacements. */
@Component({
  selector: 'app-advertising-tabs',
  imports: [RouterLink, RouterLinkActive],
  template: `
    <nav class="tabs" aria-label="Publicité">
      <a
        routerLink="/campagnes"
        routerLinkActive="current"
        [routerLinkActiveOptions]="{
          paths: 'exact',
          queryParams: 'ignored',
          fragment: 'ignored',
          matrixParams: 'ignored',
        }"
        ariaCurrentWhenActive="page"
        >Campagnes</a
      >
      <a routerLink="/campagnes/annonceurs" routerLinkActive="current" ariaCurrentWhenActive="page"
        >Annonceurs</a
      >
      <a
        routerLink="/campagnes/emplacements"
        routerLinkActive="current"
        ariaCurrentWhenActive="page"
        >Emplacements</a
      >
    </nav>
  `,
  styleUrl: '../shared/tabs.css',
})
export class AdvertisingTabs {}
