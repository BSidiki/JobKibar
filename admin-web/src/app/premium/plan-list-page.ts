import { DecimalPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { toApiError } from '../core/api-error';
import { Flash } from '../core/flash';
import { Page, PremiumPlan } from '../core/models';
import { PLANS_URL, Premium } from '../core/premium';
import { Icon } from '../shared/icon';
import { PageHeader } from '../shared/page-header';
import { PlanDialog } from './plan-dialog';

@Component({
  selector: 'app-plan-list-page',
  imports: [Icon, PageHeader, DecimalPipe, PlanDialog],
  templateUrl: './plan-list-page.html',
  styleUrls: ['../shared/list.css', '../references/reference-list.css'],
})
export class PlanListPage {
  private readonly premium = inject(Premium);
  private readonly flash = inject(Flash);

  protected readonly plans = httpResource<Page<PremiumPlan>>(() => ({
    url: PLANS_URL,
    params: { size: 100, sort: 'durationDays' },
  }));
  protected readonly loadError = computed(() => {
    const error = this.plans.error();
    return error ? toApiError(error) : null;
  });
  protected readonly creating = signal(false);
  protected readonly editing = signal<PremiumPlan | null>(null);
  protected readonly pending = signal(false);

  protected onSaved(plan: PremiumPlan): void {
    this.flash.success(
      this.editing()
        ? `Modification de « ${plan.nameFr} » enregistrée.`
        : `Formule « ${plan.nameFr} » mise en vente.`,
    );
    this.closeForm();
    this.plans.reload();
  }

  protected closeForm(): void {
    this.creating.set(false);
    this.editing.set(null);
  }

  /** Sans confirmation : aucun abonnement en cours ne change, et l'action s'annule aussitôt. */
  protected async setActive(plan: PremiumPlan, active: boolean): Promise<void> {
    this.pending.set(true);
    const { nameFr, nameEn, durationDays, price } = plan;
    try {
      await firstValueFrom(
        this.premium.save({ nameFr, nameEn, durationDays, price, active }, plan.id),
      );
      this.flash.success(
        active ? `« ${nameFr} » est de nouveau en vente.` : `« ${nameFr} » n'est plus en vente.`,
      );
      this.plans.reload();
    } catch (error) {
      this.flash.error(toApiError(error).message);
    } finally {
      this.pending.set(false);
    }
  }
}
