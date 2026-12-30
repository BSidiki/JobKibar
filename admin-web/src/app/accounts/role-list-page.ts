import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ROLES, Role } from '../core/models';
import { Icon } from '../shared/icon';
import { PageHeader } from '../shared/page-header';
import { ROLE_LABELS } from './labels';
import { RoleBadge } from './role-badge';

/** Ce que l'API permet à chaque rôle. À tenir à jour avec les règles d'accès du backend (`Roles`). */
const DETAILS: Record<Role, { text: string; rights: string[] }> = {
  SUPER_ADMIN: {
    text: 'Accès complet à toute la plateforme.',
    rights: [
      'Toutes les fonctions des deux autres rôles',
      'Candidats, administrateurs et rôles',
      'Paramètres généraux et journal d’audit',
    ],
  },
  ADMIN_RECRUITMENT: {
    text: 'Gestion des avis de recrutement, des sources, des organismes et des catégories.',
    rights: [
      'Avis de recrutement : création, validation, publication',
      'Avis collectés, doublons et sources officielles',
      'Organismes et catégories',
      'Signalements des utilisateurs',
    ],
  },
  ADMIN_COMMERCIAL: {
    text: 'Gestion des abonnements Premium, des paiements, des annonceurs et des campagnes.',
    rights: [
      'Abonnements Premium et formules',
      'Suivi des paiements Mobile Money',
      'Annonceurs et campagnes publicitaires',
      'Statistiques et rapports',
    ],
  },
};

/** Les trois rôles officiels. Ils sont fixes : on les attribue aux comptes, on ne les modifie pas. */
@Component({
  selector: 'app-role-list-page',
  imports: [Icon, PageHeader, RoleBadge, RouterLink],
  template: `
    <app-page-header
      icon="shield-check"
      heading="Rôles et permissions"
      subtitle="Droits d’accès des administrateurs."
    >
      <a class="button outline" routerLink="/comptes"
        ><app-icon name="user-shield" />Attribuer un rôle</a
      >
    </app-page-header>
    <p class="notice">
      <app-icon name="info-circle" />La plateforme utilise 3 rôles officiels uniquement. Un
      administrateur peut en porter plusieurs.
    </p>
    <div class="list">
      <table>
        <thead>
          <tr>
            <th scope="col">Rôle</th>
            <th scope="col">Description</th>
            <th scope="col">Principales permissions</th>
          </tr>
        </thead>
        <tbody>
          @for (role of roles; track role) {
            <tr>
              <td class="role">
                <app-role-badge [role]="role" />
                <span class="muted">{{ labels[role] }}</span>
              </td>
              <td class="description">{{ details[role].text }}</td>
              <td>
                <ul>
                  @for (right of details[role].rights; track right) {
                    <li><app-icon name="circle-check" />{{ right }}</li>
                  }
                </ul>
              </td>
            </tr>
          }
        </tbody>
      </table>
    </div>
  `,
  styleUrls: ['../shared/list.css', '../shared/notice.css'],
  styles: `
    td {
      padding-block: 1.25rem;
      vertical-align: top;
    }
    .role .muted {
      display: block;
      margin-top: 0.5rem;
    }
    .description {
      width: 34%;
    }
    ul {
      display: grid;
      gap: 0.5rem;
      margin: 0;
      padding: 0;
      list-style: none;
    }
    li {
      display: flex;
      gap: 0.6rem;
    }
    li app-icon {
      flex: none;
      margin-top: 0.1rem;
      color: #0a7a33;
      font-size: 1.25rem;
    }
    @media (max-width: 48rem) {
      .description {
        width: auto;
      }
    }
  `,
})
export class RoleListPage {
  protected readonly roles = ROLES;
  protected readonly labels = ROLE_LABELS;
  protected readonly details = DETAILS;
}
