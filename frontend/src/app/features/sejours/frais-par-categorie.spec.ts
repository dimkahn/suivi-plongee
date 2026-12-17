import { describe, expect, it } from 'vitest';
import { depensesParCategorie } from './frais-par-categorie';
import { CategorieDepense, DepenseVue } from './sejour-api';

function depense(id: number, categorie: CategorieDepense, montantCentimes: number, jour: string | null = null): DepenseVue {
  return { id, libelle: 'Dépense ' + id, categorie, montantCentimes, payeurId: 1, jour, parts: [], photos: [],
           saisieParUtilisateurId: null, saisieParParticipantId: null };
}

describe('depensesParCategorie', () => {
  it('range les dépenses dans l’ordre des catégories, avec le total de chacune, sans les catégories vides', () => {
    const groupes = depensesParCategorie([
      depense(1, 'AUTRE', 500), depense(2, 'HEBERGEMENT', 30000), depense(3, 'REPAS', 4580),
      depense(4, 'HEBERGEMENT', 12000), depense(5, 'REPAS', 2000)
    ]);
    expect(groupes.map(g => g.libelle)).toEqual(['Hébergement', 'Repas, courses', 'Autre']);
    expect(groupes.map(g => g.totalCentimes)).toEqual([42000, 6580, 500]);
    expect(groupes[0].depenses.map(d => d.id)).toEqual([2, 4]);
  });

  it('dans une catégorie, par jour, celles sans jour à la fin', () => {
    const [transport] = depensesParCategorie([
      depense(1, 'TRANSPORT', 100), depense(2, 'TRANSPORT', 100, '2027-06-22'), depense(3, 'TRANSPORT', 100, '2027-06-20')
    ]);
    expect(transport.depenses.map(d => d.id)).toEqual([3, 2, 1]);
  });

  it('aucune dépense : aucune catégorie', () => {
    expect(depensesParCategorie([])).toEqual([]);
  });
});
