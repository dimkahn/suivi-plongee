import { LieuExercice } from './modeles';

/** Du plus simple au plus exigeant : un exercice de piscine se fait aussi en fosse et en milieu naturel. */
export const LIEUX: { valeur: LieuExercice; libelle: string }[] = [
  { valeur: 'AU_SEC', libelle: 'Au sec' },
  { valeur: 'PISCINE', libelle: 'Piscine' },
  { valeur: 'FOSSE', libelle: 'Fosse' },
  { valeur: 'MILIEU_NATUREL', libelle: 'Milieu naturel' }
];

interface LieuEtProfondeur {
  lieu?: LieuExercice | null;
  profondeurMin?: number | null;
}

/** « Fosse · 6 m », « Au sec » ; vide si rien n'est précisé. */
export function libelleLieu(e: LieuEtProfondeur): string {
  const lieu = LIEUX.find(l => l.valeur === e.lieu)?.libelle;
  const profondeur = e.profondeurMin ? `${e.profondeurMin} m` : null;
  return [lieu, profondeur].filter(Boolean).join(' · ');
}

/**
 * Prévient le moniteur qui prépare sa séance : exercice de milieu naturel
 * au bassin, ou plus de profondeur que la séance n'en offre. Null si
 * l'exercice s'y fait, ou si la séance ne dit pas sa profondeur.
 */
export function avertissementLieu(e: LieuEtProfondeur,
                                  seance: { milieu: 'ARTIFICIEL' | 'NATUREL'; profondeurMax: number | null }): string | null {
  if (e.lieu === 'MILIEU_NATUREL' && seance.milieu === 'ARTIFICIEL') return 'Se fait en milieu naturel.';
  if (e.profondeurMin && seance.profondeurMax != null && e.profondeurMin > seance.profondeurMax) {
    return `Demande ${e.profondeurMin} m d'eau : cette séance va jusqu'à ${seance.profondeurMax} m.`;
  }
  return null;
}

/** Matériel des exercices d'un programme, chaque matériel une fois avec les numéros qui le demandent. */
export function materielAPrevoir(exercices: { numero: string; materiel?: string | null }[]):
    { numeros: string[]; materiel: string }[] {
  const parMateriel = new Map<string, string[]>();
  for (const e of exercices) {
    if (!e.materiel) continue;
    parMateriel.set(e.materiel, [...(parMateriel.get(e.materiel) ?? []), e.numero]);
  }
  return [...parMateriel].map(([materiel, numeros]) => ({ numeros, materiel }));
}
