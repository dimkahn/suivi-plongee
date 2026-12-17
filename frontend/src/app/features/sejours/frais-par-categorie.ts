import { CATEGORIES_DEPENSE, CategorieDepense, DepenseVue } from './sejour-api';

/** Les dépenses d'une catégorie et ce qu'elles coûtent en tout (centimes). */
export interface GroupeCategorie {
  code: CategorieDepense;
  libelle: string;
  totalCentimes: number;
  depenses: DepenseVue[];
}

/**
 * Les dépenses rangées par catégorie, dans l'ordre de la liste des catégories
 * (les vides omises), chacune avec son total ; dans une catégorie, par jour,
 * celles sans jour à la fin. Calculé sur les dépenses que l'on voit.
 */
export function depensesParCategorie(depenses: DepenseVue[]): GroupeCategorie[] {
  const parJour = (a: DepenseVue, b: DepenseVue) =>
    a.jour === b.jour ? 0 : a.jour === null ? 1 : b.jour === null ? -1 : a.jour.localeCompare(b.jour);
  return CATEGORIES_DEPENSE
    .map(c => {
      const liste = depenses.filter(d => d.categorie === c.code).sort(parJour);
      return { ...c, totalCentimes: liste.reduce((t, d) => t + d.montantCentimes, 0), depenses: liste };
    })
    .filter(g => g.depenses.length > 0);
}
