import { describe, expect, it } from 'vitest';
import { GroupePalanqueesVue, PalanqueesSeanceVue } from './modeles';
import {
  ajouterEncadrant, ajouterEleve, alertesPalanquee, elevesAPlacer, encadrantsAPlacer, nomPalanquee,
  versBrouillons, versDemandes
} from './palanquees-seance';

function groupe(id: number, partiel: Partial<GroupePalanqueesVue> = {}): GroupePalanqueesVue {
  return {
    id, nom: 'Groupe ' + id, niveauPrepare: null, modifiable: true, mien: false, palanquees: [], exercices: [],
    envoyeesLe: null, modifieesDepuisEnvoi: false, ...partiel
  };
}

function vue(groupes: GroupePalanqueesVue[]): PalanqueesSeanceVue {
  return {
    seanceId: 1, date: '2026-12-14', lieu: 'Piscine', groupes,
    encadrantsPresents: [
      { utilisateurId: 10, prenom: 'Ana', nom: 'Autre', niveauEncadrement: 'E2', groupeIds: [2] },
      { utilisateurId: 11, prenom: 'Tiago', nom: 'Nogueira', niveauEncadrement: 'E1', groupeIds: [1] },
      { utilisateurId: 12, prenom: 'Zoé', nom: 'Libre', niveauEncadrement: 'E3', groupeIds: [] }
    ],
    elevesPresents: [
      { eleveId: 20, prenom: 'Léa', nom: 'Morel', niveau: 'N1', groupeId: 2 },
      { eleveId: 21, prenom: 'Hugo', nom: 'Petit', niveau: 'N1', groupeId: 1 },
      { eleveId: 22, prenom: 'Inès', nom: 'Roux', niveau: 'N2', groupeId: 1 }
    ]
  };
}

describe('palanquées de la séance', () => {
  it('propose d\'abord les présents du groupe, sans ceux déjà placés ici ou dans un autre groupe', () => {
    const v = vue([groupe(1), groupe(2, {
      palanquees: [{
        numero: 1, exercicesExclus: [],
        encadrants: [{ utilisateurId: 10, prenom: 'Ana', nom: 'Autre', niveauEncadrement: 'E2', role: 'RESPONSABLE',
                       libelleRole: 'Encadrant responsable', present: true }],
        eleves: []
      }]
    })]);
    const brouillons = versBrouillons(v.groupes[0]);
    ajouterEleve(brouillons, null, v.elevesPresents[2]);

    expect(encadrantsAPlacer(v, 1, brouillons).map(e => [e.utilisateurId, e.duGroupe])).toEqual([[11, true], [12, false]]);
    expect(elevesAPlacer(v, 1, brouillons).map(e => [e.eleveId, e.duGroupe])).toEqual([[21, true], [20, false]]);
  });

  it('le premier encadrant d\'une palanquée en est le responsable, les suivants des seconds', () => {
    const v = vue([groupe(1)]);
    const brouillons = versBrouillons(v.groupes[0]);
    const p = ajouterEncadrant(brouillons, null, v.encadrantsPresents[1]);
    ajouterEncadrant(brouillons, p, v.encadrantsPresents[2]);

    expect(brouillons).toHaveLength(1);
    expect(brouillons[0].encadrants.map(e => e.role)).toEqual(['RESPONSABLE', 'SECOND']);
    expect(nomPalanquee(brouillons[0], 0)).toBe('Palanquée de Tiago NOGUEIRA');
    expect(versDemandes(brouillons)).toEqual([{
      encadrants: [{ utilisateurId: 11, role: 'RESPONSABLE' }, { utilisateurId: 12, role: 'SECOND' }],
      eleveIds: [], exercicesExclus: []
    }]);
  });

  it('signale une palanquée sans responsable, deux responsables, ou un désistement', () => {
    const v = vue([groupe(1)]);
    const brouillons = versBrouillons(v.groupes[0]);
    const p = ajouterEleve(brouillons, null, v.elevesPresents[1]);
    expect(nomPalanquee(p, 0)).toBe('Palanquée 1');
    expect(alertesPalanquee(p)).toEqual(['Choisissez son encadrant responsable.']);

    ajouterEncadrant(brouillons, p, v.encadrantsPresents[1]);
    ajouterEncadrant(brouillons, p, v.encadrantsPresents[2]);
    p.encadrants[1].role = 'RESPONSABLE';
    p.eleves[0].present = false;
    expect(alertesPalanquee(p)).toEqual([
      'Un seul encadrant responsable par palanquée.',
      'Hugo PETIT n\'est plus annoncé présent.'
    ]);
  });
});
