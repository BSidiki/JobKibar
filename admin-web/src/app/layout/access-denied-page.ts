import { Component } from '@angular/core';

@Component({
  selector: 'app-access-denied-page',
  template: `
    <h1>Accès refusé</h1>
    <p>
      Votre rôle ne permet pas d'ouvrir cette page. Adressez-vous à un super administrateur si vous
      devez y accéder.
    </p>
  `,
})
export class AccessDeniedPage {}
