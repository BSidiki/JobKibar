import { DatePipe, DecimalPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable, firstValueFrom } from 'rxjs';
import { ApiError, toApiError } from '../core/api-error';
import { CAMPAIGNS_URL, Campaigns, MAX_IMAGE_SIZE } from '../core/campaigns';
import { Flash } from '../core/flash';
import { Campaign, CampaignDay } from '../core/models';
import { ConfirmDialog } from '../shared/confirm-dialog';
import { MoneyPipe } from '../shared/money';
import { PageHeader } from '../shared/page-header';
import { CampaignBadge } from './campaign-badge';
import { PLACEMENT_LABELS, clickRate } from './labels';

/** Fiche d'une campagne : aperçu, image, diffusion et chiffres. */
@Component({
  selector: 'app-campaign-page',
  imports: [CampaignBadge, ConfirmDialog, DatePipe, DecimalPipe, MoneyPipe, PageHeader, RouterLink],
  templateUrl: './campaign-page.html',
  styleUrls: ['../accounts/account-page.css', './campaign-page.css'],
})
export class CampaignPage {
  readonly id = input.required<string>();

  protected readonly campaigns = inject(Campaigns);
  private readonly flash = inject(Flash);

  protected readonly resource = httpResource<Campaign>(() => `${CAMPAIGNS_URL}/${this.id()}`);
  protected readonly campaign = computed(() =>
    this.resource.hasValue() ? this.resource.value() : null,
  );
  protected readonly loadError = computed(() => {
    const error = this.resource.error();
    return error ? toApiError(error) : null;
  });
  protected readonly days = httpResource<CampaignDay[]>(() => `${CAMPAIGNS_URL}/${this.id()}/days`);
  private readonly imageId = computed(() => this.campaign()?.image?.id);
  /** Relue à chaque remplacement. L'API exige le jeton : un simple lien ne suffirait pas. */
  protected readonly imageFile = httpResource.blob(() =>
    this.imageId() ? `${CAMPAIGNS_URL}/${this.id()}/image` : undefined,
  );
  protected readonly imageSource = signal<string | null>(null);

  protected readonly placements = PLACEMENT_LABELS;
  protected readonly clickRate = clickRate;
  protected readonly file = signal<File | null>(null);
  protected readonly fileError = computed(() => {
    const size = this.file()?.size ?? 0;
    return size > MAX_IMAGE_SIZE
      ? `Cette image fait ${Math.ceil(size / 1024)} Ko. La limite est de 500 Ko.`
      : null;
  });
  protected readonly suspending = signal(false);
  protected readonly pending = signal(false);
  protected readonly error = signal<ApiError | null>(null);

  constructor() {
    // Adresse « data: » : la règle de sécurité du site (CSP) refuse les adresses « blob: ».
    effect((onCleanup) => {
      this.imageSource.set(null);
      if (this.imageFile.hasValue()) {
        const reader = new FileReader();
        reader.onload = () => this.imageSource.set(reader.result as string);
        reader.readAsDataURL(this.imageFile.value());
        onCleanup(() => (reader.onload = null));
      }
    });
  }

  protected choose(input: HTMLInputElement): void {
    this.error.set(null);
    this.file.set(input.files?.[0] ?? null);
  }

  protected async upload(campaign: Campaign, input: HTMLInputElement): Promise<void> {
    const file = this.file();
    if (file && !this.fileError() && (await this.run(this.campaigns.setImage(campaign, file)))) {
      input.value = '';
      this.file.set(null);
      this.flash.success('Image enregistrée.');
    }
  }

  protected async removeImage(campaign: Campaign): Promise<void> {
    if (await this.run(this.campaigns.removeImage(campaign))) {
      this.flash.success('Image retirée.');
    }
  }

  protected async start(campaign: Campaign): Promise<void> {
    const saved = await this.run(this.campaigns.setActive(campaign, true));
    if (saved) {
      this.flash.success(
        saved.state === 'PROGRAMMEE'
          ? 'Campagne programmée : elle commencera au premier jour prévu.'
          : 'Campagne en diffusion.',
      );
    }
  }

  protected async suspend(campaign: Campaign): Promise<void> {
    if (await this.run(this.campaigns.setActive(campaign, false))) {
      this.flash.success('Diffusion suspendue.');
    }
    this.suspending.set(false);
  }

  protected reload(): void {
    this.error.set(null);
    this.resource.reload();
    this.days.reload();
  }

  /** Affiche la campagne enregistrée. Renvoie null après avoir montré l'erreur. */
  private async run(action: Observable<Campaign>): Promise<Campaign | null> {
    if (this.pending()) {
      return null;
    }
    this.pending.set(true);
    this.error.set(null);
    try {
      const saved = await firstValueFrom(action);
      this.resource.set(saved);
      return saved;
    } catch (error) {
      this.error.set(toApiError(error));
      return null;
    } finally {
      this.pending.set(false);
    }
  }
}
