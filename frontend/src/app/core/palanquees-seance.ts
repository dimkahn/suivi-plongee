import {
  DemandePalanqueeSeance, ElevePresentVue, EncadrantPresentVue, GroupePalanqueesVue, PalanqueesSeanceVue,
  RolePalanqueeSeance
} from './modeles';

/** Rôles d'un moniteur dans une palanquée de séance, dans l'ordre où on les propose. */
export const ROLES_PALANQUEE: { valeur: RolePalanqueeSeance; libelle: string }[] = [
  { valeur: 'RESPONSABLE', libelle: 'Encadrant responsable' },
  { valeur: 'SECOND', libelle: 'Second encadrant' },
  { valeur: 'STAGIAIRE', libelle: 'Moniteur stagiaire' }
];

export interface EncadrantBrouillon {
  utilisateurId: number;
  prenom: string;
  nom: string;
  niveauEncadrement: string | null;
  role: RolePalanqueeSeance;
  /** Faux : s'est désisté depuis qu'il a été placé. */
  present: boolean;
}

export interface EleveBrouillon {
  eleveId: number;
  prenom: string;
  nom: string;
  niveau: string | null;
  present: boolean;
}

/** Une palanquée en cours de composition ; `cle` ne sert qu'au suivi de la liste à l'écran. */
export interface PalanqueeBrouillon {
  cle: number;
  encadrants: EncadrantBrouillon[];
  eleves: EleveBrouillon[];
  exercicesExclus: number[];
}

/** Un présent pas encore placé ; `duGroupe` : du groupe affiché (proposé en premier). */
export type EncadrantAPlacer = EncadrantPresentVue & { duGroupe: boolean };
export type EleveAPlacer = ElevePresentVue & { duGroupe: boolean };

let prochaineCle = 1;

export function versBrouillons(groupe: GroupePalanqueesVue): PalanqueeBrouillon[] {
  return groupe.palanquees.map(p => ({
    cle: prochaineCle++,
    encadrants: p.encadrants.map(e => ({
      utilisateurId: e.utilisateurId, prenom: e.prenom, nom: e.nom, niveauEncadrement: e.niveauEncadrement,
      role: e.role, present: e.present
    })),
    eleves: p.eleves.map(e => ({ ...e })),
    exercicesExclus: [...p.exercicesExclus]
  }));
}

export function versDemandes(brouillons: PalanqueeBrouillon[]): DemandePalanqueeSeance[] {
  return brouillons.map(p => ({
    encadrants: p.encadrants.map(e => ({ utilisateurId: e.utilisateurId, role: e.role })),
    eleveIds: p.eleves.map(e => e.eleveId),
    exercicesExclus: [...p.exercicesExclus].sort((a, b) => a - b)
  }));
}

export function nouvellePalanquee(): PalanqueeBrouillon {
  return { cle: prochaineCle++, encadrants: [], eleves: [], exercicesExclus: [] };
}

/** « Léa MOREL » */
export function nomPersonne(p: { prenom: string; nom: string }): string {
  return `${p.prenom} ${p.nom.toLocaleUpperCase('fr')}`;
}

/** Le nom de son encadrant responsable, à défaut son numéro. */
export function nomPalanquee(p: PalanqueeBrouillon, index: number): string {
  const responsable = p.encadrants.find(e => e.role === 'RESPONSABLE');
  return responsable ? `Palanquée de ${nomPersonne(responsable)}` : `Palanquée ${index + 1}`;
}

/** Ce qui manque ou a changé dans une palanquée : affiché dessous, en orange. */
export function alertesPalanquee(p: PalanqueeBrouillon): string[] {
  const alertes: string[] = [];
  const responsables = p.encadrants.filter(e => e.role === 'RESPONSABLE').length;
  if (responsables === 0) alertes.push('Choisissez son encadrant responsable.');
  if (responsables > 1) alertes.push('Un seul encadrant responsable par palanquée.');
  for (const e of p.encadrants) {
    if (!e.present) alertes.push(`${nomPersonne(e)} n'a plus répondu présent pour la soirée.`);
  }
  for (const e of p.eleves) {
    if (!e.present) alertes.push(`${nomPersonne(e)} n'est plus annoncé présent.`);
  }
  return alertes;
}

/** Ceux déjà placés dans les palanquées enregistrées des autres groupes. */
function placesAilleurs(vue: PalanqueesSeanceVue, groupeId: number): { encadrants: Set<number>; eleves: Set<number> } {
  const encadrants = new Set<number>();
  const eleves = new Set<number>();
  for (const g of vue.groupes) {
    if (g.id === groupeId) continue;
    for (const p of g.palanquees) {
      p.encadrants.forEach(e => encadrants.add(e.utilisateurId));
      p.eleves.forEach(e => eleves.add(e.eleveId));
    }
  }
  return { encadrants, eleves };
}

/** Les encadrants présents à placer : ceux du groupe d'abord, puis les autres, dans l'ordre alphabétique. */
export function encadrantsAPlacer(vue: PalanqueesSeanceVue, groupeId: number,
                                  brouillons: PalanqueeBrouillon[]): EncadrantAPlacer[] {
  const ailleurs = placesAilleurs(vue, groupeId).encadrants;
  const ici = new Set(brouillons.flatMap(p => p.encadrants.map(e => e.utilisateurId)));
  return vue.encadrantsPresents
    .filter(e => !ailleurs.has(e.utilisateurId) && !ici.has(e.utilisateurId))
    .map(e => ({ ...e, duGroupe: e.groupeIds.includes(groupeId) }))
    .sort((a, b) => Number(b.duGroupe) - Number(a.duGroupe));
}

/** Les élèves présents à placer : ceux du groupe d'abord, puis les autres, dans l'ordre alphabétique. */
export function elevesAPlacer(vue: PalanqueesSeanceVue, groupeId: number,
                              brouillons: PalanqueeBrouillon[]): EleveAPlacer[] {
  const ailleurs = placesAilleurs(vue, groupeId).eleves;
  const ici = new Set(brouillons.flatMap(p => p.eleves.map(e => e.eleveId)));
  return vue.elevesPresents
    .filter(e => !ailleurs.has(e.eleveId) && !ici.has(e.eleveId))
    .map(e => ({ ...e, duGroupe: e.groupeId === groupeId }))
    .sort((a, b) => Number(b.duGroupe) - Number(a.duGroupe));
}

/**
 * Place un encadrant dans la palanquée (null : une nouvelle, ajoutée en fin
 * de liste) ; il en est le responsable s'il n'y en a pas encore, sinon le
 * second. Renvoie la palanquée.
 */
export function ajouterEncadrant(brouillons: PalanqueeBrouillon[], palanquee: PalanqueeBrouillon | null,
                                 e: EncadrantPresentVue, role?: RolePalanqueeSeance): PalanqueeBrouillon {
  const p = palanquee ?? nouvelle(brouillons);
  const sansResponsable = !p.encadrants.some(x => x.role === 'RESPONSABLE');
  p.encadrants.push({
    utilisateurId: e.utilisateurId, prenom: e.prenom, nom: e.nom, niveauEncadrement: e.niveauEncadrement,
    role: role ?? (sansResponsable ? 'RESPONSABLE' : 'SECOND'), present: true
  });
  return p;
}

/** Place un élève dans la palanquée (null : une nouvelle, ajoutée en fin de liste). Renvoie la palanquée. */
export function ajouterEleve(brouillons: PalanqueeBrouillon[], palanquee: PalanqueeBrouillon | null,
                             e: ElevePresentVue): PalanqueeBrouillon {
  const p = palanquee ?? nouvelle(brouillons);
  p.eleves.push({ eleveId: e.eleveId, prenom: e.prenom, nom: e.nom, niveau: e.niveau, present: true });
  return p;
}

function nouvelle(brouillons: PalanqueeBrouillon[]): PalanqueeBrouillon {
  const p = nouvellePalanquee();
  brouillons.push(p);
  return p;
}
