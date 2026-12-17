import { Component, ChangeDetectionStrategy, DestroyRef, computed, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { Observable, firstValueFrom } from 'rxjs';
import { DialogueComponent } from '../../core/dialogue.component';
import { OngletsComponent, OptionOnglet } from '../../core/onglets.component';
import { dateFr } from '../../core/date-fr';
import { detailErreurFichier, telechargerFichier } from '../../core/telecharger';
import { reduirePhoto } from '../../core/reduire-photo';
import {
  CATEGORIES_DEPENSE, CategorieDepense, DepenseVue, FraisVue, NoteLue, ParticipantFrais, PortFrais, PreuveVirementVue,
  RegleLecture,
  Remboursement, completerAvecNote, enCentimes, euros, majuscule, nomComplet, nomFichierSoldes, nomPayeur,
  remboursementsDe
} from './sejour-api';
import { leconDuTicket } from './lecture-ticket';
import { ScanNoteComponent } from './scan-note.component';
import { CameraNoteComponent, cameraDisponible } from './camera-note.component';
import { montrerCarte } from './carte-voyage.component';
import { envoiCarte } from './voyage';
import { preuveEnAttente, preuvesAConfirmer, texteBilanDecompte } from './fin-des-comptes';
import { depensesParCategorie } from './frais-par-categorie';

/** Dans les listes « Payé par », « Qui a remboursé », « À qui » : le club (null pour le serveur). */
const CLUB = 'club';

/** Le club s'envoie au serveur comme null. */
function pourLeServeur(id: number | typeof CLUB): number | null {
  return id === CLUB ? null : id;
}

/** Brouillon d'une dépense : le montant tel que tapé, les parts par participant (0 = ne partage pas). */
interface BrouillonDepense {
  libelle: string;
  categorie: CategorieDepense;
  montant: string;
  payeurId: number | typeof CLUB | null;
  jour: string | null;
  parts: Record<number, number>;
}

/** La vue montrée sous le solde : une à la fois (tout, à l'impression). */
type VueFrais = 'depenses' | 'remboursements' | 'comptes';

/** L'ordre de la liste des dépenses : par date (celui du serveur) ou rangées par catégorie. */
type ClassementDepenses = 'date' | 'categorie';

/** Une photo ou un PDF choisi, pas encore envoyé : le fichier et l'aperçu d'une photo (null pour un PDF). */
interface PhotoAEnvoyer {
  fichier: File;
  apercu: string | null;
}

/**
 * Les frais partagés d'un séjour : les dépenses avancées par les uns pour
 * les autres (ou par le club), avec la photo de la note, les remboursements faits, le compte
 * de chacun et les remboursements qui restent à faire (calculés par le
 * serveur, au centime près). Sert à l'onglet « Frais » du séjour (compte
 * connecté) et à la page des invités sans compte (/frais/…) : les écritures
 * passent par le {@link PortFrais} reçu, les droits viennent du serveur.
 */
@Component({
  selector: 'app-sejour-frais',
  imports: [FormsModule, DialogueComponent, OngletsComponent, ScanNoteComponent, CameraNoteComponent],
  template: `
    @let f = frais();
    @let d = f.droits;
    <!-- En tête, ce qui concerne celui qui regarde ; puis une vue à la fois : dépenses, qui doit
         quoi, comptes (demande du club, 2026 : la page empilait tout). -->
    <div class="titre-section">
      <h2>Frais partagés</h2>
      <div class="actions sans-impression">
        @if (d.peutAjouter && !deplie()) {
          <button type="button" class="bouton-principal ajouter-depense" (click)="ouvrirDepense(null)"
                  [disabled]="participants().length === 0">
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>
            <span class="libelle-ajouter">Ajouter une dépense</span>
          </button>
        }
        @if (aDesGestes() && !deplie()) {
          <button type="button" class="bouton-discret ouvrir-gestes-frais" (click)="gestesOuverts.set(true)">
            <span aria-hidden="true">⋯</span> Plus
          </button>
        }
      </div>
    </div>
    @if (f.closLe; as clos) {
      <div class="carte frais-clos" role="status">
        <p><strong>Frais clos le {{ dateFr(clos.slice(0, 10)) }}.</strong>
          Plus aucune dépense ne s'ajoute ni ne change : il reste à faire les remboursements.
          @if (d.moiId !== null) { Après votre virement, touchez « J'ai payé » pour en envoyer la preuve. }</p>
        @if (d.clore && port().envoyerDecompte) {
          <button [attr.aria-busy]="envoi() || null" type="button" class="bouton-principal envoyer-decompte sans-impression"
                  (click)="envoyerDecompte()" [disabled]="envoi()">Envoyer le décompte à chacun</button>
        }
      </div>
    }
    @if (message(); as m) { <div class="alerte sans-impression" role="status">{{ m }}</div> }

    @if (monSolde(); as m) {
      @if (f.depenses.length > 0) {
        <div class="carte mon-solde" [class.doit]="m.doit" [class.a-jour]="m.lignes.length === 0">
          <span class="etiquette">Votre solde</span>
          @if (m.lignes.length === 0) {
            <strong>Vous êtes à jour.</strong>
          } @else {
            @for (l of m.lignes; track $index) { <strong>{{ l }}</strong> }
          }
          <!-- « J'ai payé » à côté de ce qu'on doit, en tête : le geste que la plupart viennent faire. -->
          @for (r of mesDettes(); track r.deId + '-' + r.aId) {
            <div class="ma-dette sans-impression">
              @if (preuveEnAttente(f, r); as p) {
                <span class="etiquette-etat attention">Preuve envoyée {{ r.aId === null ? 'au club' : 'à ' + nomDe(r.aId) }}, à confirmer</span>
                <button type="button" class="bouton-discret" (click)="voirPreuve(p.id)">Voir</button>
                @if (d.preuvesRetirables.includes(p.id)) {
                  <button type="button" class="bouton-discret danger" (click)="retirerPreuve(p)">Retirer</button>
                }
              } @else {
                <button type="button" class="bouton-principal j-ai-paye" (click)="ouvrirPreuve(r)">
                  J'ai payé{{ mesDettes().length > 1 ? ' ' + (r.aId === null ? 'le club' : nomDe(r.aId)) : '' }} : envoyer la preuve
                </button>
              }
            </div>
          }
        </div>
      }
    }

    @if (aConfirmer().length > 0) {
      <h3>Virements à confirmer</h3>
      <ul class="lignes-cartes preuves-a-confirmer">
        @for (p of aConfirmer(); track p.id) {
          <li class="carte remboursement a-confirmer">
            <span><strong>{{ majuscule(nomDe(p.deId)) }}</strong> dit avoir versé
              <strong>{{ euros(p.montantCentimes) }}</strong>
              @if (p.aId === null) { au <strong>club</strong> } @else { à <strong>{{ nomDe(p.aId) }}</strong> }
              @if (p.jour) { le {{ dateFr(p.jour) }} }</span>
            <span class="actions sans-impression">
              <button type="button" class="bouton-discret" (click)="voirPreuve(p.id)">Voir la preuve</button>
              <button type="button" class="bouton-principal" (click)="confirmerPreuve(p)"
                      [disabled]="envoi()">Confirmer</button>
              <button type="button" class="bouton-discret danger" (click)="refuserPreuve(p)"
                      [disabled]="envoi()">Refuser</button>
            </span>
          </li>
        }
      </ul>
    }

    @if (f.depenses.length === 0) {
      <p class="vide">Aucune dépense pour l'instant. Gîte, location de voiture, courses, plongées : chacun note
        ce qu'il a avancé, avec la photo de la note (ce que le club a avancé aussi) ; l'appli calcule qui doit
        combien à qui.</p>
    } @else {
      @if (!deplie()) {
        <app-onglets class="vues-frais sans-impression" libelle="Frais" [options]="vues" [choisi]="vue()"
                     (choisir)="vue.set($event)" />
      }

      @if (deplie() || vue() === 'depenses') {
        <div class="titre-depenses">
          <h3>Dépenses</h3>
          <span class="secondaire">{{ f.depenses.length }} · total <strong>{{ euros(f.comptes.totalCentimes) }}</strong></span>
        </div>
        @if (!deplie()) {
          <app-onglets class="classement-depenses sans-impression" libelle="Classer les dépenses" [boutons]="true"
                       [options]="classements" [choisi]="classement()" (choisir)="classement.set($event)" />
        }
        <!-- Par date : une seule liste, sans titre ; par catégorie : un titre et le total de chacune. -->
        @for (g of groupes(); track g.code) {
          @if (g.libelle) {
            <h4 class="titre-categorie"><span>{{ g.libelle }}</span>
              <span class="montant">{{ euros(g.totalCentimes) }}</span></h4>
          }
          <ul class="lignes-cartes">
            @for (dep of g.depenses; track dep.id) {
              <li class="carte depense">
                <details [open]="deplie()">
                  <summary>
                    <span class="quoi">
                      <span class="nom">{{ dep.libelle }}</span>
                      <span class="secondaire">payé par {{ nomDe(dep.payeurId) }}</span>
                    </span>
                    @if (dep.photos.length > 0) { <span aria-label="avec le justificatif" title="Photo ou PDF de la note">📎</span> }
                    <span class="montant">{{ euros(dep.montantCentimes) }}</span>
                  </summary>
                  <p class="secondaire">{{ libelleCategorie(dep.categorie) }}@if (dep.jour) { · {{ dateFr(dep.jour) }}}</p>
                  <p>Partagé entre {{ partage(dep) }}</p>
                  @if (dep.photos.length > 0) {
                    <div class="vignettes">
                      @for (ph of dep.photos; track ph) {
                        @if (estPdf(dep, ph)) {
                          <button type="button" class="vignette pdf" (click)="agrandir(dep.id, ph, true)"
                                  [attr.aria-label]="'Voir le PDF de la note : ' + dep.libelle">📄<span>PDF</span></button>
                        } @else {
                          <button type="button" class="vignette" (click)="agrandir(dep.id, ph)"
                                  [attr.aria-label]="'Voir la photo de la note : ' + dep.libelle">
                            @if (urlPhoto(dep.id, ph); as url) { <img [src]="url" alt=""> } @else { <span>📎</span> }
                          </button>
                        }
                      }
                    </div>
                  }
                  @if (d.depensesModifiables.includes(dep.id)) {
                    <div class="actions sans-impression">
                      <button type="button" class="bouton-discret" (click)="ouvrirDepense(dep)">Modifier</button>
                      <button type="button" class="bouton-discret danger" (click)="supprimerDepense(dep)">Supprimer</button>
                    </div>
                  }
                </details>
              </li>
            }
          </ul>
        }
        @if (horsListe() > 0) {
          <p class="secondaire">Le total compte aussi {{ euros(horsListe()) }} de lignes d'additions de restaurant
            des autres, qui ne sont pas affichées.</p>
        }
      }

      @if (deplie() || vue() === 'remboursements') {
        <h3>Qui doit combien à qui</h3>
        @if (f.comptes.remboursements.length === 0) {
          <p class="carte solde-ok">Les comptes sont soldés.</p>
        } @else {
          <ul class="lignes-cartes">
            @for (r of f.comptes.remboursements; track r.deId + '-' + r.aId) {
              <li class="carte remboursement" [class.moi]="d.moiId !== null && (r.deId === d.moiId || r.aId === d.moiId)">
                <span><strong>{{ majuscule(nomDe(r.deId)) }}</strong> doit <strong>{{ euros(r.montantCentimes) }}</strong>
                  @if (r.aId === null) { au <strong>club</strong> } @else { à <strong>{{ nomDe(r.aId) }}</strong> }</span>
                @if (d.moiId !== null && r.deId === d.moiId) {
                  @if (preuveEnAttente(f, r)) {
                    <span class="etiquette-etat attention sans-impression">Preuve envoyée, à confirmer</span>
                  }
                } @else if (d.pourLesAutres || (d.moiId !== null && r.aId === d.moiId)) {
                  <button type="button" class="bouton-discret sans-impression"
                          (click)="ouvrirVersement(r)">C'est remboursé</button>
                }
              </li>
            }
          </ul>
        }
      }
    }

    @if ((deplie() || vue() === 'comptes') && (f.depenses.length > 0 || f.versements.length > 0)) {
      <section class="detail-comptes">
        <h3>Comptes de chacun</h3>
        <div class="defilement">
          <table class="soldes">
            <thead><tr><th scope="col">Participant</th><th scope="col">A payé</th><th scope="col">Sa part</th>
              <th scope="col">Solde</th></tr></thead>
            <tbody>
              @for (c of f.comptes.soldes; track c.participantId) {
                <tr [class.moi]="d.moiId !== null && c.participantId === d.moiId">
                  <th scope="row">{{ majuscule(nomDe(c.participantId)) }}</th>
                  <td>{{ euros(c.payeCentimes) }}</td>
                  <td>{{ euros(c.duCentimes) }}</td>
                  <td [class.positif]="c.soldeCentimes > 0" [class.negatif]="c.soldeCentimes < 0">
                    {{ c.soldeCentimes > 0 ? '+' : '' }}{{ euros(c.soldeCentimes) }}
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        <p class="secondaire">Solde positif : on lui doit de l'argent ; négatif : il en doit. Les remboursements
          déjà faits sont comptés.</p>

        @if (f.versements.length > 0) {
          <h3>Remboursements faits</h3>
          <ul class="lignes-simples">
            @for (v of f.versements; track v.id) {
              <li>
                <span>{{ majuscule(nomDe(v.deId)) }} → {{ majuscule(nomDe(v.aId)) }} : {{ euros(v.montantCentimes) }}@if (v.jour) {, le {{ dateFr(v.jour) }}}</span>
                @if (preuveDu(v.id); as p) {
                  <button type="button" class="bouton-discret sans-impression" (click)="voirPreuve(p.id)">Voir la preuve</button>
                }
                @if (d.versementsSupprimables.includes(v.id)) {
                  <button type="button" class="bouton-discret danger sans-impression"
                          (click)="supprimerVersement(v.id)">Annuler</button>
                }
              </li>
            }
          </ul>
        }
      </section>
    }

    <!-- Les gestes moins fréquents, rangés pour alléger la page (demande du club, 2026). -->
    <app-dialogue [ouvert]="gestesOuverts()" [choix]="true" titre="Frais : autres gestes" (fermer)="gestesOuverts.set(false)">
      <ul class="liste-gestes">
        @if (d.pourLesAutres) {
          <li><button type="button" class="bouton-discret" (click)="gestesOuverts.set(false); ouvrirVersement(null)"
                      [disabled]="participants().length === 0">Noter un remboursement</button></li>
        }
        @if (d.exporter && port().exporter) {
          <li><button type="button" class="bouton-discret" (click)="gestesOuverts.set(false); exporterExcel()"
                      [disabled]="envoi()">Exporter en Excel</button></li>
        }
        @if (d.clore && port().clore) {
          @if (f.closLe === null) {
            <li><button type="button" class="bouton-discret clore-frais" (click)="gestesOuverts.set(false); clore(true)"
                        [disabled]="envoi()">Clore les frais</button></li>
          } @else {
            <li><button type="button" class="bouton-discret rouvrir-frais" (click)="gestesOuverts.set(false); clore(false)"
                        [disabled]="envoi()">Rouvrir les frais</button></li>
          }
        }
      </ul>
    </app-dialogue>

    <app-dialogue [ouvert]="photoAgrandie() !== null" [titre]="photoAgrandie()?.pdf ? 'PDF de la note' : 'Photo de la note'"
                  [large]="true" (fermer)="photoAgrandie.set(null)">
      @if (photoAgrandie(); as p) {
        @if (p.pdf) {
          <p><button type="button" class="bouton-principal" (click)="voirPdf(p.depenseId, p.photoId)">📄 Ouvrir le PDF</button></p>
        } @else if (urlPhoto(p.depenseId, p.photoId); as url) { <img class="grande" [src]="url" alt="Photo de la note"> }
        <div class="actions-dialogue">
          @if (d.depensesModifiables.includes(p.depenseId)) {
            <button type="button" class="bouton-discret danger" (click)="supprimerPhoto(p.depenseId, p.photoId, p.pdf)">
              {{ p.pdf ? 'Supprimer ce PDF' : 'Supprimer cette photo' }}
            </button>
          }
          <button type="button" class="bouton-discret" (click)="photoAgrandie.set(null)">Fermer</button>
        </div>
      }
    </app-dialogue>

    <app-dialogue [ouvert]="depenseOuverte()" [large]="true" [erreur]="erreur()"
                  [titre]="depenseId === null ? 'Ajouter une dépense' : 'Modifier la dépense'"
                  (fermer)="fermerDepense()">
      <div class="grille">
        <div><label for="d-libelle">Quoi *</label>
          <input id="d-libelle" [(ngModel)]="depense.libelle" maxlength="160" placeholder="Courses du samedi"></div>
        <div><label for="d-montant">Montant (€) *</label>
          <input id="d-montant" inputmode="decimal" [(ngModel)]="depense.montant" (ngModelChange)="calculerApercu()"
                 placeholder="45,80"></div>
        <div><label for="d-payeur">Payé par *</label>
          <select id="d-payeur" [(ngModel)]="depense.payeurId" [disabled]="!d.pourLesAutres">
            @for (p of participants(); track p.id) { <option [ngValue]="p.id">{{ nomComplet(p) }}</option> }
            @if (d.pourLesAutres) { <option [ngValue]="CLUB">Le club</option> }
          </select></div>
        <div><label for="d-categorie">Catégorie</label>
          <select id="d-categorie" [(ngModel)]="depense.categorie">
            @for (c of categories; track c.code) { <option [ngValue]="c.code">{{ c.libelle }}</option> }
          </select></div>
        <div><label for="d-jour">Jour</label><input id="d-jour" type="date" [(ngModel)]="depense.jour"></div>
      </div>

      <fieldset>
        <legend>Photo ou PDF de la note</legend>
        <div class="vignettes">
          @for (ph of photosExistantes(); track ph) {
            <span class="vignette" [class.pdf]="pdfsExistants().includes(ph)">
              @if (pdfsExistants().includes(ph)) { 📄<span>PDF</span> }
              @else if (urlPhoto(depenseId!, ph); as url) { <img [src]="url" alt=""> } @else { <span>📎</span> }
            </span>
          }
          @for (ph of aEnvoyer(); track ph.fichier; let i = $index) {
            <span class="vignette nouvelle" [class.pdf]="!ph.apercu">
              @if (ph.apercu) { <img [src]="ph.apercu" alt=""> } @else { 📄<span>PDF</span> }
              <button type="button" class="retirer"
                      [attr.aria-label]="(ph.apercu ? 'Retirer la photo ' : 'Retirer le PDF ') + (i + 1)"
                      (click)="retirerPhoto(i)">✕</button>
            </span>
          }
        </div>
        <!-- « Prendre une photo » ouvre l'appareil photo dans l'appli (contour de la note en direct) ;
             sinon le champ « capture », celui du téléphone. Sans « capture », le téléphone propose la
             galerie ; le PDF ouvre les fichiers. -->
        <div class="actions">
          @if (camera) {
            <button type="button" class="bouton-discret choisir-photo" (click)="cameraOuverte.set(true)">📷 Prendre une photo</button>
          } @else {
            <label class="bouton-discret choisir-photo" for="d-photo-prendre">📷 Prendre une photo</label>
          }
          <label class="bouton-discret choisir-photo" for="d-photo-choisir">🖼️ Choisir dans mes photos</label>
          <label class="bouton-discret choisir-photo" for="d-pdf-choisir">📄 Joindre un PDF</label>
        </div>
        <input id="d-photo-prendre" class="cache" type="file" accept="image/*" capture="environment"
               (change)="choisirPhotos($event)">
        <input id="d-photo-choisir" class="cache" type="file" accept="image/*" multiple
               (change)="choisirPhotos($event)">
        <input id="d-pdf-choisir" class="cache" type="file" accept="application/pdf" multiple
               (change)="choisirPhotos($event)">
        @if (lectureNote(); as l) { <p class="lecture-note" role="status">{{ l }}</p> }
        <p class="secondaire">Une photo lisible du ticket, ou la facture en PDF (5 Mo au plus) : tous les participants
          peuvent la voir, évitez une facture qui montre votre adresse ou votre numéro de carte.
          Une photo est recadrée sur les bords de la note et rendue plus nette, comme un scanner.
          Sur une photo, le montant total, la date et la catégorie sont lus pour remplir les cases vides : vérifiez-les.
          Sur un PDF, saisissez-les.</p>
      </fieldset>
      <!-- Dans le contenu de la fenêtre : le reste de la page est inerte tant que la fenêtre est ouverte. -->
      @if (cameraOuverte()) {
        <app-camera-note (photo)="cameraOuverte.set(false); aScanner.set([...aScanner(), $event])"
                         (annule)="cameraOuverte.set(false)" (indisponible)="cameraIndisponible()" />
      } @else if (aScanner()[0]; as photo) {
        <app-scan-note [fichier]="photo" (valide)="joindreScan($event)" (annule)="photoScannee()"
                       (illisible)="photoScannee(); erreur.set('Cette image n’a pas pu être lue : prenez une photo JPEG ou PNG.')" />
      }

      <fieldset>
        <legend>Partagé entre</legend>
        @if (!choixPartage()) {
          <!-- Le cas courant en une ligne : tout le monde, une part chacun. -->
          <div class="partage-simple">
            <span>{{ resumePartage() }}</span>
            <button type="button" class="bouton-discret" (click)="choixPartage.set(true)">Choisir qui partage</button>
          </div>
        } @else {
          <div class="actions">
            <button type="button" class="bouton-discret" (click)="cocher('tous')">Tout le monde</button>
            <button type="button" class="bouton-discret" (click)="cocher('plongeurs')">Les plongeurs</button>
            <button type="button" class="bouton-discret" (click)="cocher('personne')">Personne</button>
          </div>
          <ul class="partage">
            @for (p of participants(); track p.id) {
              <li>
                <label class="case"><input type="checkbox" [checked]="(depense.parts[p.id] ?? 0) > 0"
                                           (change)="basculerPart(p.id)"> {{ nomComplet(p) }}</label>
                @if ((depense.parts[p.id] ?? 0) > 0) {
                  @if (partsInegales()) {
                    <label class="parts">parts
                      <input type="number" min="1" max="20" [(ngModel)]="depense.parts[p.id]" (ngModelChange)="calculerApercu()"
                             [attr.aria-label]="'Parts de ' + nomComplet(p)">
                    </label>
                  }
                  <span class="secondaire">{{ apercu()[p.id] ?? '' }}</span>
                }
              </li>
            }
          </ul>
          <label class="case">
            <input type="checkbox" [checked]="partsInegales()" (change)="basculerPartsInegales()">
            Parts inégales (2 parts pour un couple…)
          </label>
        }
      </fieldset>
      <div class="actions-dialogue">
        <button [attr.aria-busy]="envoi() || null" type="button" class="bouton-principal" (click)="enregistrerDepense()" [disabled]="envoi()">
          {{ envoi() ? 'Envoi…' : 'Enregistrer' }}
        </button>
        <button type="button" class="bouton-discret" (click)="fermerDepense()">Annuler</button>
      </div>
    </app-dialogue>

    <app-dialogue [ouvert]="preuveOuverte()" [erreur]="erreur()" titre="J'ai payé : envoyer la preuve"
                  (fermer)="preuveOuverte.set(false)">
      <p>Virement {{ preuve.aId === null ? 'au club' : 'à ' + nomDe(preuve.aId) }}. Joignez la capture ou le PDF
        de votre virement : {{ preuve.aId === null ? 'un organisateur' : nomDe(preuve.aId) + ' ou un organisateur' }}
        le confirmera.</p>
      <div class="grille">
        <div><label for="p-montant">Montant versé (€) *</label>
          <input id="p-montant" inputmode="decimal" [(ngModel)]="preuve.montant"></div>
        <div><label for="p-jour">Jour du virement</label><input id="p-jour" type="date" [(ngModel)]="preuve.jour"></div>
      </div>
      <div class="actions">
        <label class="bouton-discret choisir-photo" for="p-fichier">📎 Choisir la preuve (photo ou PDF)</label>
        @if (preuve.fichier) { <span>{{ preuve.fichier.name }}</span> }
      </div>
      <input id="p-fichier" class="cache" type="file" accept="image/jpeg,image/png,application/pdf"
             (change)="choisirPreuve($event)">
      <p class="secondaire">Seuls vous, le bénéficiaire et les organisateurs la verront. Masquez si vous le
        souhaitez votre solde et votre numéro de compte : seuls le montant, la date et le bénéficiaire comptent.</p>
      <div class="actions-dialogue">
        <button [attr.aria-busy]="envoi() || null" type="button" class="bouton-principal" (click)="envoyerPreuve()" [disabled]="envoi()">
          {{ envoi() ? 'Envoi…' : 'Envoyer la preuve' }}
        </button>
        <button type="button" class="bouton-discret" (click)="preuveOuverte.set(false)">Annuler</button>
      </div>
    </app-dialogue>

    <app-dialogue [ouvert]="versementOuvert()" [erreur]="erreur()" titre="Noter un remboursement"
                  (fermer)="versementOuvert.set(false)">
      <div class="grille">
        <div><label for="v-de">Qui a remboursé *</label>
          <select id="v-de" [(ngModel)]="versement.deId">
            @for (p of participants(); track p.id) { <option [ngValue]="p.id">{{ nomComplet(p) }}</option> }
            <option [ngValue]="CLUB">Le club</option>
          </select></div>
        <div><label for="v-a">À qui *</label>
          <select id="v-a" [(ngModel)]="versement.aId" [disabled]="!d.pourLesAutres">
            @for (p of participants(); track p.id) { <option [ngValue]="p.id">{{ nomComplet(p) }}</option> }
            <option [ngValue]="CLUB">Le club</option>
          </select></div>
        <div><label for="v-montant">Montant (€) *</label>
          <input id="v-montant" inputmode="decimal" [(ngModel)]="versement.montant"></div>
        <div><label for="v-jour">Jour</label><input id="v-jour" type="date" [(ngModel)]="versement.jour"></div>
      </div>
      <div class="actions-dialogue">
        <button type="button" class="bouton-principal" (click)="enregistrerVersement()" [disabled]="envoi()">Enregistrer</button>
        <button type="button" class="bouton-discret" (click)="versementOuvert.set(false)">Annuler</button>
      </div>
    </app-dialogue>
  `,
  changeDetection: ChangeDetectionStrategy.Eager,
  styles: [`
    h2 { margin: var(--pas-3, 24px) 0 var(--pas); }
    h3 { margin: var(--pas-2) 0 var(--pas); font-size: 1rem; }
    label { display: block; margin: var(--pas-2) 0 var(--pas); font-weight: 700; font-size: .9375rem; }
    .titre-section { display: flex; justify-content: space-between; align-items: center; gap: var(--pas); flex-wrap: wrap; }
    .actions { display: flex; gap: var(--pas); flex-wrap: wrap; align-items: center; }
    .grille { display: grid; grid-template-columns: repeat(auto-fit, minmax(160px, 1fr)); gap: 0 var(--pas-2); }
    fieldset { border: 1px solid var(--trait); border-radius: var(--r-s); margin: var(--pas-2) 0; padding: var(--pas) var(--pas-2); }
    legend { font-weight: 700; padding: 0 var(--pas); }
    .mon-solde { display: flex; flex-direction: column; gap: 4px; padding: var(--pas-2); margin: var(--pas-2) 0;
                 border-left: 6px solid #047857; font-size: 1.125rem; }
    .mon-solde.doit { border-left-color: var(--accent); }
    .mon-solde .etiquette { font-size: .8125rem; font-weight: 700; text-transform: uppercase; color: var(--craie); }
    .ma-dette { display: flex; align-items: center; gap: var(--pas); flex-wrap: wrap; margin-top: var(--pas); font-size: 1rem; }
    .ma-dette .j-ai-paye { flex: 1 1 100%; min-height: 48px; }
    .frais-clos p { margin: 0; }
    .frais-clos .envoyer-decompte { margin-top: var(--pas-2); }
    .vues-frais { margin: var(--pas-3) 0 var(--pas); }
    .liste-gestes { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--pas); }
    .liste-gestes button { width: 100%; min-height: 48px; justify-content: flex-start; text-align: left; }
    .ajouter-depense { display: inline-flex; align-items: center; gap: 6px; }
    .ajouter-depense svg { width: 20px; height: 20px; fill: none; stroke: currentColor; stroke-width: 2.5; stroke-linecap: round; }
    /* Sur téléphone, « Ajouter une dépense » reste en toutes lettres dans l'en-tête : en bouton rond flottant,
       il cachait les sous-onglets « Comptes » et la fin de la liste. */
    .lignes-cartes { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--pas); }
    .lignes-cartes p { margin: var(--pas) 0 0; }
    .remboursement { display: flex; justify-content: space-between; align-items: center; gap: var(--pas); flex-wrap: wrap;
                     padding: var(--pas) var(--pas-2); }
    .remboursement.moi { border-left: 4px solid var(--accent); }
    .solde-ok { padding: var(--pas-2); }
    .titre-depenses { display: flex; justify-content: space-between; align-items: baseline; gap: var(--pas);
                      flex-wrap: wrap; margin-top: var(--pas-2); }
    .classement-depenses { display: block; margin: var(--pas) 0; }
    .titre-categorie { display: flex; justify-content: space-between; align-items: baseline; gap: var(--pas);
                       margin: var(--pas-2) 0 var(--pas); padding-bottom: 4px; border-bottom: 1px solid var(--trait);
                       font-size: .9375rem; }
    .depense { padding: 0 var(--pas-2); }
    .depense details[open] { padding-bottom: var(--pas-2); }
    summary { min-height: 44px; display: flex; align-items: center; gap: var(--pas); cursor: pointer; }
    .depense .quoi { flex: 1; display: flex; flex-direction: column; padding: 6px 0; }
    .depense .quoi .secondaire { font-size: .875rem; }
    .detail-comptes { margin-top: var(--pas-2); }
    .partage-simple { display: flex; justify-content: space-between; align-items: center; gap: var(--pas); flex-wrap: wrap; }
    .nom { font-weight: 700; }
    .montant { font-weight: 700; color: var(--profond-fonce); white-space: nowrap; }
    .defilement { overflow-x: auto; }
    .soldes { border-collapse: collapse; width: 100%; background: var(--carte); }
    .soldes th, .soldes td { padding: var(--pas); border-bottom: 1px solid var(--trait); text-align: right; white-space: nowrap; }
    .soldes th[scope="row"], .soldes thead th:first-child { text-align: left; }
    .soldes tr.moi { background: #E0F2FE; }
    .positif { color: #047857; font-weight: 700; }
    .negatif { color: #B91C1C; font-weight: 700; }
    .lignes-simples { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--pas); }
    .lignes-simples li { display: flex; justify-content: space-between; align-items: center; gap: var(--pas); flex-wrap: wrap; }
    .partage { list-style: none; margin: var(--pas) 0 0; padding: 0; display: grid; gap: 0 var(--pas-2);
               grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); }
    .partage li { display: flex; align-items: center; gap: var(--pas); flex-wrap: wrap; }
    .case { display: flex; align-items: center; gap: var(--pas); font-weight: 400; min-height: 44px; margin: 0; }
    .case input { width: auto; flex: none; }
    .parts { display: flex; align-items: center; gap: 4px; margin: 0; font-weight: 400; font-size: .875rem; }
    .parts input { width: 4rem; margin: 0; }
    .vignettes { display: flex; flex-wrap: wrap; gap: var(--pas); margin-top: var(--pas); }
    .vignette { position: relative; width: 64px; height: 64px; padding: 0; border: 1px solid var(--trait);
                border-radius: var(--r-s); background: var(--carte); overflow: hidden; display: flex;
                align-items: center; justify-content: center; cursor: pointer; }
    .vignette img { width: 100%; height: 100%; object-fit: cover; }
    .vignette.nouvelle { border-color: var(--accent); }
    .vignette.pdf { display: inline-flex; flex-direction: column; align-items: center; justify-content: center;
      font-size: 1.4rem; line-height: 1; }
    .vignette.pdf span { font-size: .7rem; font-weight: 700; margin-top: 2px; }
    .retirer { position: absolute; top: 0; right: 0; width: 28px; height: 28px; border: none; border-radius: 0 0 0 var(--r-s);
               background: rgba(0,0,0,.6); color: #fff; cursor: pointer; }
    .choisir-photo { display: inline-flex; align-items: center; min-height: 44px; cursor: pointer; font-weight: 700; }
    .cache { position: absolute; width: 1px; height: 1px; opacity: 0; }
    .grande { display: block; max-width: 100%; max-height: 70vh; margin: 0 auto; }
    .danger { color: #B91C1C; border-color: #FCA5A5; }
    .frais-clos { padding: var(--pas-2); margin: var(--pas-2) 0; border-left: 6px solid var(--profond-fonce); }
    .lecture-note { margin: var(--pas) 0 0; padding: var(--pas); border-radius: var(--r-s); background: #E0F2FE;
                    font-weight: 700; }
  `]
})
export class SejourFraisComponent {
  frais = input.required<FraisVue>();
  participants = input.required<ParticipantFrais[]>();
  port = input.required<PortFrais>();
  /** Tout déplié (impression du carnet). */
  deplie = input(false);
  /** Pour nommer le classeur exporté. */
  nomSejour = input('');
  /** Les frais à jour après chaque écriture. */
  maj = output<FraisVue>();

  readonly euros = euros;
  readonly dateFr = dateFr;
  readonly nomComplet = nomComplet;
  readonly majuscule = majuscule;
  readonly categories = CATEGORIES_DEPENSE;
  readonly CLUB = CLUB;
  readonly preuveEnAttente = preuveEnAttente;

  readonly vues: OptionOnglet<VueFrais>[] = [
    { valeur: 'depenses', libelle: 'Dépenses' },
    { valeur: 'remboursements', libelle: 'Qui doit quoi' },
    { valeur: 'comptes', libelle: 'Comptes' }
  ];
  vue = signal<VueFrais>('depenses');
  readonly classements: OptionOnglet<ClassementDepenses>[] = [
    { valeur: 'date', libelle: 'Par date' },
    { valeur: 'categorie', libelle: 'Par catégorie' }
  ];
  classement = signal<ClassementDepenses>('date');
  /** La liste des dépenses : d'un bloc (par date, et à l'impression), ou par catégorie avec le total de chacune. */
  readonly groupes = computed<{ code: string; libelle: string | null; totalCentimes: number; depenses: DepenseVue[] }[]>(() => {
    const depenses = this.frais().depenses;
    return this.classement() === 'categorie' && !this.deplie()
      ? depensesParCategorie(depenses)
      : [{ code: 'toutes', libelle: null, totalCentimes: 0, depenses }];
  });
  /**
   * Par catégorie, ce que le total compte sans que la liste le montre : les lignes d'additions de restaurant
   * des autres, masquées par le serveur. Sans cela, la somme des catégories ne ferait pas le total.
   */
  readonly horsListe = computed(() => {
    if (this.groupes()[0]?.libelle === null) return 0;
    const f = this.frais();
    return f.comptes.totalCentimes - f.depenses.reduce((t, d) => t + d.montantCentimes, 0);
  });
  /** La fenêtre des gestes moins fréquents (remboursement, export, clôture). */
  gestesOuverts = signal(false);
  readonly aDesGestes = computed(() => {
    const d = this.frais().droits;
    return d.pourLesAutres || (d.exporter && !!this.port().exporter) || (d.clore && !!this.port().clore);
  });
  /** Ce que doit celui qui regarde : « J'ai payé » en tête, dans son solde. */
  readonly mesDettes = computed(() => {
    const f = this.frais();
    const moi = f.droits.moiId;
    return moi === null ? [] : f.comptes.remboursements.filter(r => r.deId === moi);
  });

  /** Les virements dont celui qui regarde peut confirmer la preuve (bénéficiaire, organisateurs). */
  readonly aConfirmer = computed(() => preuvesAConfirmer(this.frais()));

  preuveOuverte = signal(false);
  preuve = { aId: null as number | null, montant: '', jour: null as string | null, fichier: null as File | null };

  message = signal<string | null>(null);
  erreur = signal<string | null>(null);
  envoi = signal(false);

  private readonly parId = computed(() => new Map(this.participants().map(p => [p.id, p])));

  /** En tête de l'onglet : ce que le participant connecté doit, ou ce qu'on lui doit ; null s'il n'en est pas. */
  readonly monSolde = computed(() => {
    const f = this.frais();
    const moi = f.droits.moiId;
    if (moi === null) return null;
    const lignes = remboursementsDe(f.comptes.remboursements, moi, i => this.nomDe(i)).map(l => majuscule(l) + '.');
    return { lignes, doit: f.comptes.remboursements.some(r => r.deId === moi) };
  });

  depenseOuverte = signal(false);
  /** Faux : « tout le monde, une part chacun » en une ligne ; vrai : la liste à cocher. */
  choixPartage = signal(false);
  partsInegales = signal(false);
  depenseId: number | null = null;
  depense: BrouillonDepense = this.depenseVide();
  /** La part de chacun d'après le montant saisi, recalculée à chaque frappe (affichage seulement). */
  apercu = signal<Record<number, string>>({});
  aEnvoyer = signal<PhotoAEnvoyer[]>([]);
  /** Les photos choisies qui attendent leur passage au scanner, la première ouverte. */
  aScanner = signal<File[]>([]);
  /** L'appareil photo s'ouvre dans l'appli (contour de la note en direct) ; faux après un échec. */
  camera = cameraDisponible();
  cameraOuverte = signal(false);
  photosExistantes = signal<number[]>([]);
  /** Parmi les justificatifs déjà envoyés de la dépense ouverte, les PDF. */
  pdfsExistants = signal<number[]>([]);
  /** Où en est la lecture du montant et de la date sur la photo choisie. */
  lectureNote = signal<string | null>(null);
  /** Une lecture qui revient après la fermeture de la fenêtre (ou une autre dépense ouverte) est ignorée. */
  private ouverture = 0;
  /** La dernière note lue sur le téléphone pour la dépense ouverte : son texte reste sur l'appareil. */
  private lectureTelephone: { texte: string; lue: NoteLue } | null = null;
  private regles?: Promise<RegleLecture[]>;

  versementOuvert = signal(false);
  versement = {
    deId: null as number | typeof CLUB | null, aId: null as number | typeof CLUB | null, montant: '', jour: null as string | null
  };

  photoAgrandie = signal<{ depenseId: number; photoId: number; pdf: boolean } | null>(null);
  /** Photos lues (en blob, la lecture demande le jeton), gardées le temps de l'écran. */
  private photos = signal<Record<number, string>>({});
  private demandees = new Set<number>();

  constructor() {
    inject(DestroyRef).onDestroy(() => {
      Object.values(this.photos()).forEach(u => URL.revokeObjectURL(u));
      this.aEnvoyer().forEach(p => { if (p.apercu) URL.revokeObjectURL(p.apercu); });
    });
  }

  /** Un participant, ou « le club » (id null). */
  nomDe(id: number | null): string {
    return nomPayeur(id, i => {
      const p = this.parId().get(i);
      return p ? nomComplet(p) : '?';
    });
  }

  libelleCategorie(c: CategorieDepense): string {
    return CATEGORIES_DEPENSE.find(x => x.code === c)?.libelle ?? c;
  }

  partage(d: DepenseVue): string {
    if (d.parts.length === this.participants().length && d.parts.every(p => p.parts === 1)) return 'tout le monde';
    return d.parts.map(p => this.nomDe(p.participantId) + (p.parts > 1 ? ` (×${p.parts})` : '')).join(', ');
  }

  /** L'adresse locale de la photo, demandée au serveur au premier affichage. */
  urlPhoto(depenseId: number, photoId: number): string | null {
    const url = this.photos()[photoId];
    if (url) return url;
    if (!this.demandees.has(photoId)) {
      this.demandees.add(photoId);
      this.port().lirePhoto(depenseId, photoId).subscribe({
        next: blob => this.photos.set({ ...this.photos(), [photoId]: URL.createObjectURL(blob) }),
        error: () => this.demandees.delete(photoId)
      });
    }
    return null;
  }

  agrandir(depenseId: number, photoId: number, pdf = false): void {
    this.photoAgrandie.set({ depenseId, photoId, pdf });
  }

  /** {@code pdfs} manque dans un séjour gardé par une version plus ancienne : rien n'y est un PDF. */
  estPdf(dep: DepenseVue, photoId: number): boolean {
    return (dep.pdfs ?? []).includes(photoId);
  }

  /** Le PDF s'ouvre dans un nouvel onglet, comme une carte d'embarquement. */
  voirPdf(depenseId: number, photoId: number): void {
    montrerCarte(this.port().lirePhoto(depenseId, photoId),
      () => this.message.set("Le PDF n'a pas pu être ouvert (réseau nécessaire)."));
  }

  // ---------------- Dépenses ----------------

  private depenseVide(): BrouillonDepense {
    return { libelle: '', categorie: 'AUTRE', montant: '', payeurId: null, jour: null, parts: {} };
  }

  ouvrirDepense(d: DepenseVue | null): void {
    this.erreur.set(null);
    this.ouverture++;
    this.lectureNote.set(null);
    this.lectureTelephone = null;
    this.depenseId = d?.id ?? null;
    this.viderPhotosAEnvoyer();
    this.photosExistantes.set(d?.photos ?? []);
    this.pdfsExistants.set(d?.pdfs ?? []);
    const participants = this.participants();
    this.depense = d
      ? {
          libelle: d.libelle, categorie: d.categorie, montant: (d.montantCentimes / 100).toFixed(2).replace('.', ','),
          payeurId: d.payeurId ?? CLUB, jour: d.jour,
          parts: Object.fromEntries(d.parts.map(p => [p.participantId, p.parts]))
        }
      : {
          ...this.depenseVide(),
          payeurId: this.frais().droits.moiId ?? participants[0]?.id ?? null,
          parts: Object.fromEntries(participants.map(p => [p.id, 1]))
        };
    const parts = Object.values(this.depense.parts);
    this.partsInegales.set(parts.some(n => n > 1));
    this.choixPartage.set(parts.length !== participants.length || this.partsInegales());
    this.calculerApercu();
    this.depenseOuverte.set(true);
  }

  /** « Tout le monde (8), une part chacun : 5,72 € chacun ». */
  resumePartage(): string {
    const n = Object.values(this.depense.parts).filter(p => p > 0).length;
    const montant = enCentimes(this.depense.montant);
    return `Tout le monde (${n}), une part chacun`
      + (montant && montant > 0 && n > 0 ? ` : environ ${euros(Math.floor(montant / n))} chacun` : '');
  }

  /** Revenir à des parts égales remet une part à chacun de ceux qui partagent. */
  basculerPartsInegales(): void {
    const inegales = !this.partsInegales();
    this.partsInegales.set(inegales);
    if (!inegales) {
      this.depense.parts = Object.fromEntries(Object.keys(this.depense.parts).map(id => [Number(id), 1]));
      this.calculerApercu();
    }
  }

  fermerDepense(): void {
    this.ouverture++;
    this.depenseOuverte.set(false);
    this.viderPhotosAEnvoyer();
  }

  cocher(qui: 'tous' | 'plongeurs' | 'personne'): void {
    this.depense.parts = Object.fromEntries(this.participants()
      .filter(p => qui === 'tous' || (qui === 'plongeurs' && p.plongeur !== false))
      .map(p => [p.id, 1]));
    this.calculerApercu();
  }

  basculerPart(id: number): void {
    const parts = { ...this.depense.parts };
    if ((parts[id] ?? 0) > 0) delete parts[id]; else parts[id] = 1;
    this.depense.parts = parts;
    this.calculerApercu();
  }

  /** Répartition approchée pour l'aperçu ; le serveur fait foi (centimes restants compris). */
  calculerApercu(): void {
    const montant = enCentimes(this.depense.montant);
    const parts = Object.entries(this.depense.parts).filter(([, n]) => n > 0);
    const total = parts.reduce((s, [, n]) => s + Number(n), 0);
    this.apercu.set(!montant || !total ? {} : Object.fromEntries(
      parts.map(([id, n]) => [Number(id), euros(Math.floor(montant * Number(n) / total))])));
  }

  async choisirPhotos(evenement: Event): Promise<void> {
    const champ = evenement.target as HTMLInputElement;
    const fichiers = Array.from(champ.files ?? []);
    champ.value = '';
    for (const fichier of fichiers) {
      // Même règle que la carte d'embarquement : un PDF part tel quel (5 Mo au plus), une photo est réduite.
      const envoi = envoiCarte(fichier.type, fichier.size);
      if (envoi === 'refus') {
        this.erreur.set(fichier.type === 'application/pdf' ? 'Ce PDF dépasse 5 Mo.' : 'Choisissez une photo ou un PDF.');
        continue;
      }
      if (envoi === 'tel-quel') {
        this.aEnvoyer.set([...this.aEnvoyer(), { fichier, apercu: null }]);
        continue;
      }
      // Une photo passe d'abord par le scanner (bords, recadrage, filtre), une à la fois.
      this.aScanner.set([...this.aScanner(), fichier]);
    }
  }

  /** L'appareil photo ne s'ouvre pas dans l'appli (refusé, absent) : celui du téléphone, par le champ « capture ». */
  cameraIndisponible(): void {
    this.cameraOuverte.set(false);
    this.camera = false;
    this.erreur.set('L’appareil photo n’a pas pu s’ouvrir dans l’appli : touchez de nouveau « Prendre une photo », '
      + 'celui du téléphone s’ouvrira.');
  }

  /** La photo au scanner est faite (jointe, gardée telle quelle ou abandonnée) : la suivante. */
  photoScannee(): void {
    this.aScanner.set(this.aScanner().slice(1));
  }

  /** La note mise au propre (ou la photo telle quelle) est réduite, jointe, puis lue. */
  async joindreScan(photo: File): Promise<void> {
    this.photoScannee();
    try {
      const reduit = await reduirePhoto(photo);
      this.aEnvoyer.set([...this.aEnvoyer(), { fichier: reduit, apercu: URL.createObjectURL(reduit) }]);
      await this.lireNote(reduit);
    } catch {
      this.erreur.set('Cette image n’a pas pu être lue : prenez une photo JPEG ou PNG.');
    }
  }

  /**
   * Le montant total, la date et la catégorie lus sur la photo remplissent les cases encore vides
   * (catégorie encore « Autre »), jamais ce qui est saisi. Lus sur le téléphone (OCR), ou par l'IA
   * quand l'installation l'a réglée ; si l'IA ne répond pas, le téléphone prend le relais.
   */
  private async lireNote(photo: File): Promise<void> {
    const d = this.depense;
    if (d.montant.trim() && d.jour && d.categorie !== 'AUTRE') return;
    const ouverture = this.ouverture;
    this.lectureNote.set('Lecture de la note… (la première fois, l’outil de lecture se télécharge)');
    try {
      const { note, texte } = await this.lireParIaOuSurLeTelephone(photo);
      if (ouverture !== this.ouverture) return;
      if (texte !== null) this.lectureTelephone = { texte, lue: note };
      const c = completerAvecNote(this.depense, note);
      this.depense.montant = c.montant;
      this.depense.jour = c.jour;
      this.depense.categorie = c.categorie;
      this.calculerApercu();
      const lus = c.remplis.length > 1
        ? c.remplis.slice(0, -1).join(', ') + ' et ' + c.remplis[c.remplis.length - 1]
        : c.remplis[0];
      this.lectureNote.set(lus
        ? `Lu sur la note : ${lus}. Vérifiez avant d’enregistrer.`
        : 'Rien de plus n’a pu être lu sur la note : complétez à la main.');
    } catch {
      if (ouverture !== this.ouverture) return;
      this.lectureNote.set('La note n’a pas pu être lue : saisissez le montant et la date.');
    }
  }

  /** {@code texte} : le texte lu sur le téléphone (null pour une lecture par l'IA), pour apprendre des corrections. */
  private async lireParIaOuSurLeTelephone(photo: File): Promise<{ note: NoteLue; texte: string | null }> {
    if (this.frais().droits.lireNotes) {
      try {
        return { note: await firstValueFrom(this.port().lireNote(photo)), texte: null };
      } catch {
        // L'IA ne répond pas : la lecture sur le téléphone prend le relais.
      }
    }
    const [{ lireTicketSurLeTelephone }, regles] = await Promise.all([import('./ocr-ticket'), this.reglesApprises()]);
    return lireTicketSurLeTelephone(photo, regles);
  }

  /** Les règles apprises des corrections du club, demandées une fois ; sans réseau, aucune. */
  private reglesApprises(): Promise<RegleLecture[]> {
    this.regles ??= firstValueFrom(this.port().reglesLecture()).catch(() => []);
    return this.regles;
  }

  /**
   * Après l'enregistrement : ce que la personne a gardé ou corrigé devient une
   * règle pour tout le club (commerçant, catégorie, libellé du total ; jamais
   * la photo ni le texte). Un échec n'empêche rien.
   */
  private apprendre(montantCentimes: number, categorie: CategorieDepense): void {
    const lecture = this.lectureTelephone;
    this.lectureTelephone = null;
    if (!lecture) return;
    const lecon = leconDuTicket(lecture.texte, lecture.lue, { montantCentimes, categorie });
    if (!lecon) return;
    this.port().apprendreLecture(lecon).subscribe({ next: () => this.regles = undefined, error: () => undefined });
  }

  retirerPhoto(i: number): void {
    const liste = [...this.aEnvoyer()];
    const [retiree] = liste.splice(i, 1);
    if (retiree?.apercu) URL.revokeObjectURL(retiree.apercu);
    this.aEnvoyer.set(liste);
  }

  private viderPhotosAEnvoyer(): void {
    this.cameraOuverte.set(false);
    this.aScanner.set([]);
    this.aEnvoyer().forEach(p => { if (p.apercu) URL.revokeObjectURL(p.apercu); });
    this.aEnvoyer.set([]);
  }

  /** La dépense d'abord, puis ses photos une à une : une photo refusée n'annule pas la dépense. */
  async enregistrerDepense(): Promise<void> {
    const d = this.depense;
    const montant = enCentimes(d.montant);
    if (!d.libelle.trim() || !montant || montant <= 0 || d.payeurId === null) {
      this.erreur.set('Indiquez ce qui a été payé, le montant et qui l’a payé.');
      return;
    }
    const parts = Object.entries(d.parts)
      .filter(([, n]) => Number(n) > 0)
      .map(([id, n]) => ({ participantId: Number(id), parts: Number(n) }));
    this.envoi.set(true);
    this.erreur.set(null);
    this.message.set(null);
    try {
      const r = await firstValueFrom(this.port().enregistrerDepense(this.depenseId, {
        libelle: d.libelle.trim(), categorie: d.categorie, montantCentimes: montant, payeurId: pourLeServeur(d.payeurId),
        jour: d.jour || null, parts
      }));
      this.depenseId = r.depenseId;
      this.maj.emit(r.frais);
      this.apprendre(montant, d.categorie);
      while (this.aEnvoyer().length > 0) {
        this.maj.emit(await firstValueFrom(this.port().ajouterPhoto(r.depenseId, this.aEnvoyer()[0].fichier)));
        this.retirerPhoto(0);
      }
      this.depenseOuverte.set(false);
    } catch (e) {
      this.erreur.set((e as HttpErrorResponse).error?.detail
        ?? "L'enregistrement n'a pas abouti (réseau nécessaire). La dépense est peut-être enregistrée sans sa photo : vérifiez.");
    } finally {
      this.envoi.set(false);
    }
  }

  supprimerDepense(d: DepenseVue): void {
    if (!confirm(`Supprimer la dépense « ${d.libelle} » (${euros(d.montantCentimes)}) et ses photos ?`)) return;
    this.ecrire(this.port().supprimerDepense(d.id));
  }

  supprimerPhoto(depenseId: number, photoId: number, pdf = false): void {
    if (!confirm(pdf ? 'Supprimer ce PDF de la note ?' : 'Supprimer cette photo de la note ?')) return;
    this.ecrire(this.port().supprimerPhoto(depenseId, photoId), () => this.photoAgrandie.set(null));
  }

  // ---------------- Remboursements ----------------

  /** Depuis « C'est remboursé » : le virement proposé, déjà rempli. */
  ouvrirVersement(r: Remboursement | null): void {
    this.erreur.set(null);
    const participants = this.participants();
    this.versement = r
      ? { deId: r.deId ?? CLUB, aId: r.aId ?? CLUB, montant: (r.montantCentimes / 100).toFixed(2).replace('.', ','), jour: null }
      : { deId: participants[0]?.id ?? null, aId: participants[1]?.id ?? CLUB, montant: '', jour: null };
    this.versementOuvert.set(true);
  }

  enregistrerVersement(): void {
    const v = this.versement;
    const montant = enCentimes(v.montant);
    if (v.deId === null || v.aId === null || !montant || montant <= 0) {
      this.erreur.set('Indiquez qui a remboursé qui, et le montant.');
      return;
    }
    if (v.deId === v.aId) {
      this.erreur.set('Un remboursement va d’un participant à un autre, ou au club.');
      return;
    }
    this.ecrire(this.port().ajouterVersement({
      deId: pourLeServeur(v.deId), aId: pourLeServeur(v.aId), montantCentimes: montant, jour: v.jour || null
    }), () => this.versementOuvert.set(false));
  }

  supprimerVersement(id: number): void {
    if (!confirm('Annuler ce remboursement ? Les comptes seront recalculés.')) return;
    this.ecrire(this.port().supprimerVersement(id));
  }

  // ---------------- Fin des comptes ----------------

  /** La preuve confirmée d'un remboursement fait, si celui qui regarde peut la voir. */
  preuveDu(versementId: number): PreuveVirementVue | undefined {
    return this.frais().preuves.find(p => p.versementId === versementId);
  }

  clore(clos: boolean): void {
    const question = clos
      ? 'Clore les frais ? Plus personne (organisateurs compris) ne pourra ajouter, modifier ni supprimer une '
        + 'dépense ; les remboursements restent possibles. Vous pourrez les rouvrir.'
      : 'Rouvrir les frais ? Chacun pourra de nouveau ajouter et modifier ses dépenses : un décompte déjà envoyé '
        + 'pourrait ne plus être juste.';
    const cloture = this.port().clore;
    if (!cloture || !confirm(question)) return;
    this.ecrire(cloture(clos));
  }

  envoyerDecompte(): void {
    if (!confirm('Envoyer à chaque participant, par e-mail, ses dépenses, sa part et à qui verser combien ?')) return;
    this.envoi.set(true);
    this.message.set(null);
    this.port().envoyerDecompte?.().subscribe({
      next: b => {
        this.envoi.set(false);
        this.message.set(texteBilanDecompte(b));
      },
      error: (e: HttpErrorResponse) => {
        this.envoi.set(false);
        this.message.set(e.error?.detail ?? "L'envoi n'a pas abouti (réseau nécessaire).");
      }
    });
  }

  ouvrirPreuve(r: Remboursement): void {
    this.erreur.set(null);
    this.preuve = {
      aId: r.aId, montant: (r.montantCentimes / 100).toFixed(2).replace('.', ','),
      jour: new Date().toLocaleDateString('sv-SE'), fichier: null
    };
    this.preuveOuverte.set(true);
  }

  /** Une photo est réduite par le téléphone ; un PDF part tel quel. */
  async choisirPreuve(evenement: Event): Promise<void> {
    const champ = evenement.target as HTMLInputElement;
    const fichier = champ.files?.[0];
    champ.value = '';
    if (!fichier) return;
    try {
      this.preuve.fichier = fichier.type === 'application/pdf' ? fichier : await reduirePhoto(fichier);
    } catch {
      this.erreur.set('Ce fichier n’a pas pu être lu : choisissez une photo JPEG, PNG ou un PDF.');
    }
  }

  envoyerPreuve(): void {
    const p = this.preuve;
    const montant = enCentimes(p.montant);
    if (!montant || montant <= 0 || !p.fichier) {
      this.erreur.set('Indiquez le montant versé et joignez la preuve du virement.');
      return;
    }
    this.ecrire(this.port().envoyerPreuve(p.aId, montant, p.jour || null, p.fichier),
      () => this.preuveOuverte.set(false));
  }

  voirPreuve(preuveId: number): void {
    montrerCarte(this.port().lirePreuve(preuveId),
      () => this.message.set("La preuve n'a pas pu être ouverte (réseau nécessaire)."));
  }

  confirmerPreuve(p: PreuveVirementVue): void {
    const vers = p.aId === null ? 'au club' : 'à ' + this.nomDe(p.aId);
    if (!confirm(`Confirmer que ${this.nomDe(p.deId)} a bien versé ${euros(p.montantCentimes)} ${vers} ? `
      + 'Le remboursement sera noté.')) return;
    this.ecrire(this.port().confirmerPreuve(p.id));
  }

  refuserPreuve(p: PreuveVirementVue): void {
    if (!confirm(`Refuser cette preuve ? Elle sera effacée ; ${this.nomDe(p.deId)} pourra en envoyer une autre.`)) return;
    this.ecrire(this.port().retirerPreuve(p.id));
  }

  retirerPreuve(p: PreuveVirementVue): void {
    if (!confirm('Retirer cette preuve ? Elle sera effacée.')) return;
    this.ecrire(this.port().retirerPreuve(p.id));
  }

  exporterExcel(): void {
    this.envoi.set(true);
    this.message.set(null);
    this.port().exporter?.().subscribe({
      next: blob => {
        this.envoi.set(false);
        telechargerFichier(blob, nomFichierSoldes(this.nomSejour()));
      },
      error: async (e: HttpErrorResponse) => {
        this.envoi.set(false);
        this.message.set(await detailErreurFichier(e) ?? "L'export n'a pas abouti (réseau nécessaire).");
      }
    });
  }

  private ecrire(appel: Observable<FraisVue>, ensuite?: () => void): void {
    this.envoi.set(true);
    this.erreur.set(null);
    this.message.set(null);
    appel.subscribe({
      next: f => {
        this.envoi.set(false);
        this.maj.emit(f);
        ensuite?.();
      },
      error: (e: HttpErrorResponse) => {
        this.envoi.set(false);
        const texte = e.error?.detail ?? "L'enregistrement n'a pas abouti (réseau nécessaire).";
        this.erreur.set(texte);
        if (!this.depenseOuverte() && !this.versementOuvert() && !this.preuveOuverte()) this.message.set(texte);
      }
    });
  }
}
