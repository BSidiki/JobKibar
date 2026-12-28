import { Component } from '@angular/core';

@Component({
  selector: 'app-access-denied-page',
  template: `
    <h1>Accès refusé</h1>
    <p>
      Votre rôle ne permet pas de gérer les avis de recrutement. Adressez-vous à un super
      administrateur si vous devez y accéder.
    </p>
  `,
})
export class AccessDeniedPage {}
