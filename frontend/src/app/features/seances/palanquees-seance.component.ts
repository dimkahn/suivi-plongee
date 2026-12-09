import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { ApiService } from '../../core/api.service';
import { ReseauService } from '../../core/reseau.service';
import { GroupePalanqueesVue, PalanqueesSeanceVue, RolePalanqueeSeance } from '../../core/modeles';
import { DialogueComponent } from '../../core/dialogue.component';
import { OngletsComponent, OptionOnglet } from '../../core/onglets.component';
import { ChargementComponent } from '../../core/chargement.component';
import { dateFr } from '../../core/date-fr';
import { pluriel } from '../../core/pluriel';
import {
  EleveAPlacer, EncadrantAPlacer, PalanqueeBrouillon, ROLES_PALANQUEE, ajouterEleve, ajouterEncadrant,
  alertesPalanquee, elevesAPlacer, encadrantsAPlacer, nomPalanquee, nomPersonne, nouvellePalanquee,
  versBrouillons, versDemandes
} from '../../core/palanquees-seance';

/** La personne qu'on est en train de placer : la fenêtre « Dans quelle palanquée ? » est ouverte. */
type APlacer = { encadrant: EncadrantAPlacer } | { eleve: EleveAPlacer };

/**
 * Palanquées d'une séance au bassin (piscine, fosse), groupe par groupe :
 * les encadrants du groupe répartissent les présents (encadrants qui ont
 * répondu présents à la soirée, élèves annoncés présents), donnent à chaque
 * moniteur son rôle, décochent les exercices du programme qu'une palanquée
 * ne fera pas, puis envoient à chaque encadrant sa palanquée par e-mail.
 * Les autres encadrants la consultent. Nécessite le réseau.
 */
@Component({
  selector: 'app-palanquees-seance',
  imports: [ChargementComponent, DialogueComponent, OngletsComponent],
  template: `
    <h1>Palanquées de la séance</h1>
    @if (vue(); as v) {
      <p class="secondaire">{{ dateFr(v.date) }}{{ v.lieu ? ' — ' + v.lieu : '' }}</p>
    }

    @if (!reseau.enLigne()) {
      <div class="alerte" role="status">Les palanquées de la séance demandent le réseau.</div>
    }
    @if (erreur(); as e) { <div class="alerte" role="alert">{{ e }}</div> }
    @if (message(); as m) { <div class="alerte succes" role="status">{{ m }}</div> }

    @if (chargement()) {
      <app-chargement />
    } @else if (vue(); as v) {
      @if (choixGroupes().length > 1) {
        <app-onglets [boutons]="true" libelle="Groupe" [options]="choixGroupes()" [choisi]="groupeId()"
                     (choisir)="choisirGroupe($event)" />
      }

      @if (groupe(); as g) {
        @if (g.envoyeesLe) {
          <p class="etat-envoi" [class.a-renvoyer]="g.modifieesDepuisEnvoi" role="status">
            Envoyées aux encadrants le {{ dateHeure(g.envoyeesLe) }}.
            @if (g.modifieesDepuisEnvoi) { <strong>Modifiées depuis : pensez à les renvoyer.</strong> }
          </p>
        }

        @if (!g.modifiable) {
          <div class="alerte" role="status">
            Seuls les encadrants du groupe « {{ g.nom }} » et les administrateurs composent ses palanquées :
            vous les consultez.
          </div>
        } @else {
          <section class="carte a-placer" aria-labelledby="titre-a-placer">
            <h2 id="titre-a-placer">À placer</h2>
            @if (encadrantsLibres().length === 0 && elevesLibres().length === 0) {
              <p class="secondaire">Tous les présents sont placés.</p>
            }
            @if (encadrantsLibres().length > 0) {
              <h3>Encadrants présents ({{ encadrantsLibres().length }})</h3>
              <ul class="jetons">
                @for (e of encadrantsLibres(); track e.utilisateurId) {
                  <li>
                    <button type="button" class="jeton encadrant" [class.hors-groupe]="!e.duGroupe"
                            (click)="placer({ encadrant: e })">
                      {{ nomPersonne(e) }} @if (e.niveauEncadrement) { <span class="niveau">{{ e.niveauEncadrement }}</span> }
                    </button>
                  </li>
                }
              </ul>
            }
            @if (elevesLibres().length > 0) {
              <h3>Élèves présents ({{ elevesLibres().length }})</h3>
              <ul class="jetons">
                @for (e of elevesLibres(); track e.eleveId) {
                  <li>
                    <button type="button" class="jeton" [class.hors-groupe]="!e.duGroupe" (click)="placer({ eleve: e })">
                      {{ nomPersonne(e) }} <span class="niveau">{{ e.niveau }}</span>
                    </button>
                  </li>
                }
              </ul>
            }
            <p class="secondaire legende">
              Seuls les encadrants qui ont répondu présents (Planning) et les élèves annoncés présents (Présences)
              sont proposés ; en pointillés, ceux d'un autre groupe.
            </p>
          </section>
        }

        @if (brouillons().length === 0) {
          <div class="carte vide"><p>Aucune palanquée pour ce groupe.</p></div>
        }
        @for (p of brouillons(); track p.cle; let i = $index) {
          <section class="carte palanquee" [attr.aria-label]="nomPalanquee(p, i)">
            <div class="entete-palanquee">
              <span class="numero" aria-hidden="true">{{ i + 1 }}</span>
              <h2>{{ nomPalanquee(p, i) }}</h2>
              @if (g.modifiable) {
                <button type="button" class="bouton-discret danger petit" (click)="retirerPalanquee(p)">Retirer</button>
              }
            </div>

            <ul class="membres">
              @for (e of p.encadrants; track e.utilisateurId) {
                <li [class.desiste]="!e.present">
                  <span class="nom"><strong>{{ nomPersonne(e) }}</strong>
                    @if (e.niveauEncadrement) { <span class="niveau">{{ e.niveauEncadrement }}</span> }</span>
                  @if (g.modifiable) {
                    <label class="visuellement-cache" [for]="'role-' + p.cle + '-' + e.utilisateurId">
                      Rôle de {{ nomPersonne(e) }}
                    </label>
                    <select [id]="'role-' + p.cle + '-' + e.utilisateurId" class="role" [value]="e.role"
                            (change)="changerRole(e, $any($event.target).value)">
                      @for (r of roles; track r.valeur) {
                        <option [value]="r.valeur" [selected]="r.valeur === e.role">{{ r.libelle }}</option>
                      }
                    </select>
                    <button type="button" class="bouton-discret petit" [attr.aria-label]="'Retirer ' + nomPersonne(e)"
                            (click)="retirerEncadrant(p, e.utilisateurId)">Retirer</button>
                  } @else {
                    <span class="role-lu">{{ libelleRole(e.role) }}</span>
                  }
                </li>
              }
              @for (e of p.eleves; track e.eleveId) {
                <li [class.desiste]="!e.present">
                  <span class="nom">{{ nomPersonne(e) }}
                    @if (e.niveau) { <span class="niveau">{{ e.niveau }}</span> }</span>
                  @if (g.modifiable) {
                    <button type="button" class="bouton-discret petit" [attr.aria-label]="'Retirer ' + nomPersonne(e)"
                            (click)="retirerEleve(p, e.eleveId)">Retirer</button>
                  }
                </li>
              }
            </ul>
            @for (a of alertesPalanquee(p); track a) { <p class="avertissement">{{ a }}</p> }

            @if (g.exercices.length > 0) {
              <details class="exercices">
                <summary>Exercices : {{ g.exercices.length - p.exercicesExclus.length }} sur {{ g.exercices.length }}</summary>
                <ul class="liste-coches">
                  @for (x of g.exercices; track x.id) {
                    <li>
                      <label>
                        <input type="checkbox" [checked]="!p.exercicesExclus.includes(x.id)"
                               [disabled]="!g.modifiable" (change)="basculerExercice(p, x.id)">
                        <span>{{ x.intitule }}@if (x.dureeMinutes) { · {{ x.dureeMinutes }} min }
                          @if (x.commun) { <span class="secondaire">(commun)</span> }</span>
                      </label>
                    </li>
                  }
                </ul>
              </details>
            } @else {
              <p class="secondaire">Pas encore d'exercice au programme du groupe pour cette séance.</p>
            }
          </section>
        }

        @if (g.modifiable) {
          <button type="button" class="bouton-discret ajout" (click)="ajouterPalanquee()">+ Palanquée</button>

          <div class="barre-enregistrement">
            <button [attr.aria-busy]="envoi() || null" type="button" class="bouton-principal" (click)="enregistrer()"
                    [disabled]="envoi() || !reseau.enLigne() || !modifie()">
              {{ envoi() ? 'Enregistrement…' : 'Enregistrer les palanquées' }}
            </button>
            <button type="button" class="bouton-discret" (click)="envoyer()"
                    [disabled]="envoi() || !reseau.enLigne() || modifie() || g.palanquees.length === 0">
              Envoyer aux encadrants
            </button>
            @if (modifie()) { <span class="secondaire">Modifications non enregistrées.</span> }
          </div>
        }
      }

      <app-dialogue [ouvert]="!!aPlacer()" [choix]="true" [titre]="titrePlacement()" (fermer)="aPlacer.set(null)">
        <p class="secondaire">Dans quelle palanquée ?</p>
        <div class="choix-palanquees">
          @for (p of brouillons(); track p.cle; let i = $index) {
            <button type="button" class="bouton-discret" (click)="placerDans(p)">
              {{ nomPalanquee(p, i) }} <span class="secondaire">({{ pluriel(p.eleves.length, 'élève') }})</span>
            </button>
          }
          <button type="button" class="bouton-principal" (click)="placerDans(null)">+ Nouvelle palanquée</button>
        </div>
      </app-dialogue>
    }
  `,
  changeDetection: ChangeDetectionStrategy.Eager,
  styles: [`
    h1 { margin-bottom: var(--pas); }
    .alerte.succes { border-color: var(--acquis); color: var(--acquis); }
    .etat-envoi { margin: var(--pas-2) 0; }
    .etat-envoi.a-renvoyer { color: var(--accent); }
    .a-placer, .palanquee { margin-top: var(--pas-2); padding: var(--pas-2) var(--pas-3); }
    .a-placer h2 { margin: 0; font-size: 1.0625rem; }
    .a-placer h3 { margin: var(--pas-2) 0 var(--pas); font-size: .9375rem; }
    .jetons { list-style: none; margin: 0; padding: 0; display: flex; flex-wrap: wrap; gap: var(--pas); }
    .jeton {
      min-height: 44px; padding: 6px 14px; border-radius: 999px; border: 1px solid var(--trait);
      background: var(--fond); font: inherit; cursor: pointer;
    }
    .jeton.encadrant { border-color: var(--profond); font-weight: 700; }
    .jeton.hors-groupe { border-style: dashed; }
    .niveau {
      border: 1px solid var(--trait); border-radius: var(--r-s); padding: 0 6px; font-size: .75rem;
      color: var(--craie); margin-left: 4px; font-weight: 400;
    }
    .legende { margin: var(--pas-2) 0 0; font-size: .8125rem; }
    .entete-palanquee { display: flex; align-items: center; gap: var(--pas); }
    .entete-palanquee h2 { flex: 1; margin: 0; font-size: 1.0625rem; }
    .numero {
      flex: none; width: 32px; height: 32px; border-radius: 50%; background: var(--profond); color: #fff;
      display: flex; align-items: center; justify-content: center; font-weight: 700;
    }
    .membres { list-style: none; margin: var(--pas-2) 0 0; padding: 0; display: grid; gap: 2px; }
    .membres li {
      display: flex; flex-wrap: wrap; align-items: center; gap: var(--pas); min-height: 44px;
      padding: 2px var(--pas); border-radius: var(--r-s); background: var(--fond);
    }
    .membres li.desiste { outline: 2px solid var(--accent); }
    .nom { flex: 1 1 160px; }
    .role { flex: 0 1 220px; min-height: 44px; margin: 0; }
    .role-lu { font-size: .875rem; color: var(--craie); }
    .avertissement { margin: var(--pas) 0 0; color: var(--accent); font-size: .9375rem; }
    .exercices { margin-top: var(--pas-2); }
    .exercices summary { min-height: 44px; display: flex; align-items: center; cursor: pointer; font-weight: 700; }
    .liste-coches { list-style: none; margin: 0; padding: 0; display: grid; gap: 2px; }
    .liste-coches label {
      display: flex; align-items: center; gap: var(--pas); min-height: 44px; cursor: pointer;
      padding: 4px var(--pas); border-radius: var(--r-s);
    }
    .liste-coches input { width: 22px; height: 22px; flex-shrink: 0; margin: 0; }
    .petit { min-height: 44px; padding: 6px 12px; flex: none; }
    .ajout { margin-top: var(--pas-2); }
    .choix-palanquees { display: grid; gap: var(--pas); }
    .barre-enregistrement {
      position: sticky; bottom: var(--hauteur-onglets); z-index: 5; display: flex; flex-wrap: wrap; align-items: center;
      gap: var(--pas-2); margin-top: var(--pas-3); padding: var(--pas-2) 0; background: var(--fond);
    }
    .barre-enregistrement .bouton-principal { width: auto; margin-top: 0; }
    .visuellement-cache {
      position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0 0 0 0); white-space: nowrap;
    }
  `]
})
export class PalanqueesSeanceComponent {
  private api = inject(ApiService);
  reseau = inject(ReseauService);

  /** Identifiant de la séance, tiré de l'adresse. */
  id = input.required<string>();
  /** Groupe à ouvrir d'emblée (?groupe=12), depuis une page filtrée sur un groupe. */
  groupeDemande = input<string>(undefined, { alias: 'groupe' });

  readonly dateFr = dateFr;
  readonly pluriel = pluriel;
  readonly nomPersonne = nomPersonne;
  readonly nomPalanquee = nomPalanquee;
  readonly alertesPalanquee = alertesPalanquee;
  readonly roles = ROLES_PALANQUEE;

  chargement = signal(true);
  envoi = signal(false);
  erreur = signal<string | null>(null);
  message = signal<string | null>(null);

  vue = signal<PalanqueesSeanceVue | null>(null);
  groupeId = signal<number>(0);
  brouillons = signal<PalanqueeBrouillon[]>([]);
  /** Dernière version enregistrée, pour savoir s'il reste des modifications. */
  private enregistre = signal('[]');
  aPlacer = signal<APlacer | null>(null);

  groupe = computed<GroupePalanqueesVue | null>(() => this.vue()?.groupes.find(g => g.id === this.groupeId()) ?? null);

  /** Mes groupes d'abord, puis les autres dans l'ordre du planning. */
  choixGroupes = computed<OptionOnglet<number>[]>(() => [...(this.vue()?.groupes ?? [])]
    .sort((a, b) => Number(b.mien) - Number(a.mien))
    .map(g => ({ valeur: g.id, libelle: g.nom + (g.mien ? ' (mon groupe)' : '') })));

  encadrantsLibres = computed(() => {
    const v = this.vue();
    return v ? encadrantsAPlacer(v, this.groupeId(), this.brouillons()) : [];
  });

  elevesLibres = computed(() => {
    const v = this.vue();
    return v ? elevesAPlacer(v, this.groupeId(), this.brouillons()) : [];
  });

  titrePlacement = computed(() => {
    const p = this.aPlacer();
    if (!p) return 'Placer';
    return 'Placer ' + nomPersonne('encadrant' in p ? p.encadrant : p.eleve);
  });

  constructor() {
    effect(() => {
      const id = Number(this.id());
      untracked(() => void this.charger(id));
    });
  }

  private async charger(seanceId: number): Promise<void> {
    this.chargement.set(true);
    this.erreur.set(null);
    try {
      const vue = await firstValueFrom(this.api.palanqueesSeance(seanceId));
      // Le groupe demandé, sinon le mien ce soir-là, sinon le premier.
      const demande = vue.groupes.find(g => g.id === Number(this.groupeDemande()));
      this.groupeId.set((demande ?? vue.groupes.find(g => g.mien) ?? vue.groupes[0])?.id ?? 0);
      this.appliquer(vue);
    } catch (e) {
      this.erreur.set(!this.reseau.enLigne()
        ? 'Les palanquées de la séance demandent le réseau.'
        : (e as HttpErrorResponse).error?.detail ?? 'Impossible de charger les palanquées de cette séance.');
    } finally {
      this.chargement.set(false);
    }
  }

  /** Garde la vue et met en composition les palanquées du groupe affiché. */
  private appliquer(vue: PalanqueesSeanceVue): void {
    this.vue.set(vue);
    const g = vue.groupes.find(x => x.id === this.groupeId());
    const brouillons = g ? versBrouillons(g) : [];
    this.brouillons.set(brouillons);
    this.enregistre.set(JSON.stringify(versDemandes(brouillons)));
  }

  /** Comparé à chaque affichage : la liste reste courte. */
  modifie(): boolean {
    return JSON.stringify(versDemandes(this.brouillons())) !== this.enregistre();
  }

  choisirGroupe(groupeId: number): void {
    if (groupeId === this.groupeId()) return;
    if (this.modifie() && !confirm('Les palanquées de ce groupe ne sont pas enregistrées. Abandonner les modifications ?')) {
      return;
    }
    this.groupeId.set(groupeId);
    this.message.set(null);
    this.erreur.set(null);
    const v = this.vue();
    if (v) this.appliquer(v);
  }

  /** Sans palanquée, la première se crée d'office ; sinon on choisit où placer la personne. */
  placer(qui: APlacer): void {
    this.aPlacer.set(qui);
    if (this.brouillons().length === 0) this.placerDans(null);
  }

  placerDans(palanquee: PalanqueeBrouillon | null): void {
    const qui = this.aPlacer();
    if (!qui) return;
    const liste = this.brouillons();
    if ('encadrant' in qui) ajouterEncadrant(liste, palanquee, qui.encadrant);
    else ajouterEleve(liste, palanquee, qui.eleve);
    this.brouillons.set([...liste]);
    this.aPlacer.set(null);
  }

  ajouterPalanquee(): void {
    this.brouillons.update(l => [...l, nouvellePalanquee()]);
  }

  retirerPalanquee(p: PalanqueeBrouillon): void {
    if ((p.encadrants.length > 0 || p.eleves.length > 0)
        && !confirm('Retirer cette palanquée ? Ses encadrants et ses élèves reviennent dans « À placer ».')) {
      return;
    }
    this.brouillons.update(l => l.filter(x => x !== p));
  }

  retirerEncadrant(p: PalanqueeBrouillon, utilisateurId: number): void {
    p.encadrants = p.encadrants.filter(e => e.utilisateurId !== utilisateurId);
    this.brouillons.update(l => [...l]);
  }

  retirerEleve(p: PalanqueeBrouillon, eleveId: number): void {
    p.eleves = p.eleves.filter(e => e.eleveId !== eleveId);
    this.brouillons.update(l => [...l]);
  }

  changerRole(e: { role: RolePalanqueeSeance }, role: RolePalanqueeSeance): void {
    e.role = role;
    this.brouillons.update(l => [...l]);
  }

  basculerExercice(p: PalanqueeBrouillon, exerciceId: number): void {
    p.exercicesExclus = p.exercicesExclus.includes(exerciceId)
      ? p.exercicesExclus.filter(id => id !== exerciceId)
      : [...p.exercicesExclus, exerciceId];
    this.brouillons.update(l => [...l]);
  }

  libelleRole(role: RolePalanqueeSeance): string {
    return ROLES_PALANQUEE.find(r => r.valeur === role)?.libelle ?? role;
  }

  /** « 14/12/2026 à 18:05 » */
  dateHeure(iso: string): string {
    return `${dateFr(iso.slice(0, 10))} à ${iso.slice(11, 16)}`;
  }

  async enregistrer(): Promise<void> {
    this.envoi.set(true);
    this.erreur.set(null);
    this.message.set(null);
    try {
      const vue = await firstValueFrom(
        this.api.enregistrerPalanqueesSeance(Number(this.id()), this.groupeId(), versDemandes(this.brouillons())));
      this.appliquer(vue);
      this.message.set(this.groupe()?.envoyeesLe
        ? 'Palanquées enregistrées. Pensez à les renvoyer aux encadrants.'
        : 'Palanquées enregistrées.');
    } catch (e) {
      this.erreur.set((e as HttpErrorResponse).error?.detail ?? 'Les palanquées n\'ont pas pu être enregistrées.');
    } finally {
      this.envoi.set(false);
    }
  }

  async envoyer(): Promise<void> {
    const encadrants = this.brouillons().reduce((n, p) => n + p.encadrants.length, 0);
    if (!confirm(`Envoyer par e-mail à ${pluriel(encadrants, 'encadrant')} sa palanquée, ses élèves et ses exercices ?`)) {
      return;
    }
    this.envoi.set(true);
    this.erreur.set(null);
    this.message.set(null);
    try {
      const bilan = await firstValueFrom(this.api.envoyerPalanqueesSeance(Number(this.id()), this.groupeId()));
      const parties = [`Envoyé à ${bilan.envoyes.join(', ') || 'personne'}.`];
      if (bilan.sansEmail.length > 0) parties.push(`Sans adresse e-mail : ${bilan.sansEmail.join(', ')}.`);
      if (bilan.echecs.length > 0) parties.push(`Non parti, à renvoyer : ${bilan.echecs.join(', ')}.`);
      if (bilan.nonPresents.length > 0) {
        parties.push(`Rien envoyé, car plus présent ce soir-là : ${bilan.nonPresents.join(', ')}.`);
      }
      this.message.set(parties.join(' '));
      this.appliquer(await firstValueFrom(this.api.palanqueesSeance(Number(this.id()))));
    } catch (e) {
      this.erreur.set((e as HttpErrorResponse).error?.detail ?? 'Les palanquées n\'ont pas pu être envoyées.');
    } finally {
      this.envoi.set(false);
    }
  }
}
