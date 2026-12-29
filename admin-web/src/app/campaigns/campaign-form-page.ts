import { httpResource } from '@angular/common/http';
import {
  Component,
  ElementRef,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, ValidatorFn, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { ApiError, toApiError } from '../core/api-error';
import { CAMPAIGNS_URL, Campaigns, advertiserOption } from '../core/campaigns';
import { Flash } from '../core/flash';
import { HasUnsavedChanges } from '../core/guards';
import { Advertiser, Campaign, CampaignRequest, PLACEMENTS, Placement } from '../core/models';
import { FieldError } from '../shared/field-error';
import { applyServerErrors, focusFirstError, notBlank, textOrNull, webUrl } from '../shared/forms';
import { Option, SearchSelect } from '../shared/search-select';
import { PageHeader } from '../shared/page-header';
import { AdvertiserDialog } from './advertiser-dialog';
import { PLACEMENT_LABELS } from './labels';

const notEmpty: ValidatorFn = ({ value }) => (value.length ? null : { required: true });

/** Nouvelle campagne, ou modification si `id` est présent. L'image s'ajoute ensuite, depuis la campagne. */
@Component({
  selector: 'app-campaign-form-page',
  imports: [PageHeader, AdvertiserDialog, FieldError, ReactiveFormsModule, SearchSelect],
  templateUrl: './campaign-form-page.html',
  styleUrls: ['../notices/notice-form-page.css', './campaign-form-page.css'],
  host: { '(window:beforeunload)': 'warnBeforeUnload($event)' },
})
export class CampaignFormPage implements HasUnsavedChanges {
  readonly id = input<string>();

  protected readonly campaigns = inject(Campaigns);
  private readonly router = inject(Router);
  private readonly flash = inject(Flash);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  /** Les noms des champs sont ceux de l'API, pour y rattacher ses messages d'erreur. */
  protected readonly form = inject(FormBuilder).nonNullable.group({
    advertiserId: [null as Option | null, Validators.required],
    name: ['', [notBlank, Validators.maxLength(120)]],
    placement: ['LISTE' as Placement],
    countries: [[] as string[], notEmpty],
    startDate: ['', Validators.required],
    endDate: ['', Validators.required],
    titleFr: ['', [notBlank, Validators.maxLength(60)]],
    textFr: ['', [notBlank, Validators.maxLength(200)]],
    titleEn: ['', Validators.maxLength(60)],
    textEn: ['', Validators.maxLength(200)],
    targetUrl: ['', [webUrl, Validators.maxLength(1000)]],
    price: ['', Validators.pattern(/^\d+$/)],
  });
  protected readonly fields = this.form.controls;

  protected readonly resource = httpResource<Campaign>(() => {
    const id = this.id();
    return id ? `${CAMPAIGNS_URL}/${id}` : undefined;
  });
  protected readonly campaign = computed(() =>
    this.resource.hasValue() ? this.resource.value() : null,
  );
  protected readonly loadError = computed(() => {
    const error = this.resource.error();
    return error ? toApiError(error) : null;
  });
  /** Pays proposés, et ceux déjà choisis même s'ils ont été désactivés depuis. */
  protected readonly countries = computed(() => {
    const active = this.campaigns.countries();
    const others = (this.campaign()?.countries ?? [])
      .filter((code) => !active.some((country) => country.code === code))
      .map((code) => ({ code, nameFr: code }));
    return [...active, ...others];
  });
  protected readonly placements = PLACEMENTS.map((value) => ({
    value,
    label: PLACEMENT_LABELS[value],
  }));
  protected readonly searchAdvertisers = (q: string) => this.campaigns.searchAdvertisers(q);
  protected readonly pending = signal(false);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly creating = signal(false);

  constructor() {
    effect(() => {
      const campaign = this.campaign();
      if (campaign) {
        untracked(() => this.fill(campaign));
      }
    });
    // Nouvelle campagne : tous les pays, jusqu'au premier choix.
    effect(() => {
      const codes = this.campaigns.countries().map(({ code }) => code);
      if (!untracked(this.id) && this.fields.countries.pristine) {
        this.fields.countries.setValue(codes);
      }
    });
  }

  hasUnsavedChanges(): boolean {
    return this.form.dirty;
  }

  protected warnBeforeUnload(event: BeforeUnloadEvent): void {
    if (this.form.dirty) {
      event.preventDefault();
    }
  }

  protected toggleCountry(code: string, chosen: boolean): void {
    const control = this.fields.countries;
    const others = control.value.filter((item) => item !== code);
    control.setValue(chosen ? [...others, code] : others);
    control.markAsDirty();
    control.markAsTouched();
  }

  protected advertiserCreated(advertiser: Advertiser): void {
    this.fields.advertiserId.setValue(advertiserOption(advertiser));
    this.fields.advertiserId.markAsDirty();
    this.creating.set(false);
  }

  protected reload(): void {
    if (window.confirm('Votre saisie sera remplacée par la version enregistrée. Continuer ?')) {
      this.error.set(null);
      this.resource.reload();
    }
  }

  protected async save(): Promise<void> {
    if (this.pending()) {
      return;
    }
    this.error.set(null);
    this.check();
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      focusFirstError(this.host);
      return;
    }
    const current = this.campaign();
    this.pending.set(true);
    try {
      const saved = await firstValueFrom(this.campaigns.save(this.toRequest(), current));
      this.form.markAsPristine();
      this.flash.success(
        current
          ? 'Modifications enregistrées.'
          : 'Brouillon enregistré. Ajoutez une image si besoin, puis mettez la campagne en diffusion.',
      );
      await this.router.navigate(['/campagnes', saved.id]);
    } catch (error) {
      const failure = toApiError(error);
      const unmatched = applyServerErrors(this.form, failure.fields);
      this.error.set({ ...failure, message: [failure.message, ...unmatched].join(' ') });
      focusFirstError(this.host);
    } finally {
      this.pending.set(false);
    }
  }

  /** Réévalue chaque champ, ce qui efface aussi les erreurs du serveur, puis les règles entre champs. */
  private check(): void {
    Object.values(this.fields).forEach((control) => control.updateValueAndValidity());
    const { startDate, endDate, titleEn, textEn } = this.fields;
    if (startDate.value && endDate.value && endDate.value < startDate.value) {
      endDate.setErrors({ server: 'Le dernier jour précède le premier.' });
    }
    if (!!titleEn.value.trim() !== !!textEn.value.trim()) {
      (titleEn.value.trim() ? textEn : titleEn).setErrors({
        server: 'Renseignez le titre et le texte anglais, ou aucun des deux.',
      });
    }
  }

  private fill(campaign: Campaign): void {
    this.form.reset({
      advertiserId: { id: campaign.advertiserId, label: campaign.advertiserName },
      name: campaign.name,
      placement: campaign.placement,
      countries: campaign.countries,
      startDate: campaign.startDate,
      endDate: campaign.endDate,
      titleFr: campaign.titleFr,
      textFr: campaign.textFr,
      titleEn: campaign.titleEn ?? '',
      textEn: campaign.textEn ?? '',
      targetUrl: campaign.targetUrl ?? '',
      price: campaign.price === null ? '' : String(campaign.price),
    });
  }

  private toRequest(): CampaignRequest {
    const value = this.form.getRawValue();
    return {
      advertiserId: value.advertiserId!.id,
      name: value.name.trim(),
      placement: value.placement,
      countries: value.countries,
      startDate: value.startDate,
      endDate: value.endDate,
      titleFr: value.titleFr.trim(),
      textFr: value.textFr.trim(),
      titleEn: textOrNull(value.titleEn),
      textEn: textOrNull(value.textEn),
      targetUrl: textOrNull(value.targetUrl),
      price: value.price ? Number(value.price) : null,
    };
  }
}
