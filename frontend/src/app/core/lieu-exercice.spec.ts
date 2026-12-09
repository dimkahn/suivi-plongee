import { avertissementLieu, libelleLieu, materielAPrevoir } from './lieu-exercice';

describe('Lieu d\'un exercice de la base', () => {
  it('Le libellé donne le lieu et la profondeur demandée', () => {
    expect(libelleLieu({ lieu: 'FOSSE', profondeurMin: 6 })).toBe('Fosse · 6 m');
    expect(libelleLieu({ lieu: 'AU_SEC', profondeurMin: null })).toBe('Au sec');
    expect(libelleLieu({ lieu: null, profondeurMin: 3 })).toBe('3 m');
    expect(libelleLieu({ lieu: null, profondeurMin: null })).toBe('');
  });

  it('Un exercice de milieu naturel est signalé à une séance au bassin', () => {
    expect(avertissementLieu({ lieu: 'MILIEU_NATUREL', profondeurMin: null }, { milieu: 'ARTIFICIEL', profondeurMax: 4 }))
      .toBe('Se fait en milieu naturel.');
    expect(avertissementLieu({ lieu: 'MILIEU_NATUREL', profondeurMin: null }, { milieu: 'NATUREL', profondeurMax: null }))
      .toBeNull();
  });

  it('Un exercice qui demande plus de profondeur que la séance est signalé', () => {
    expect(avertissementLieu({ lieu: 'FOSSE', profondeurMin: 6 }, { milieu: 'ARTIFICIEL', profondeurMax: 4 }))
      .toBe('Demande 6 m d\'eau : cette séance va jusqu\'à 4 m.');
    expect(avertissementLieu({ lieu: 'PISCINE', profondeurMin: 4 }, { milieu: 'ARTIFICIEL', profondeurMax: 4 })).toBeNull();
  });

  it('Sans profondeur connue pour la séance, rien n\'est signalé', () => {
    expect(avertissementLieu({ lieu: 'FOSSE', profondeurMin: 6 }, { milieu: 'ARTIFICIEL', profondeurMax: null })).toBeNull();
  });

  it('Le matériel à prévoir reprend chaque exercice qui en demande, sans doublon', () => {
    const exercices = [
      { numero: '6.3', materiel: 'Bout vertical gradué et lesté.' },
      { numero: '4.6', materiel: null },
      { numero: '7.2', materiel: 'Objets lestés figurant un fond fragile.' },
      { numero: '7.4', materiel: 'Objets lestés figurant un fond fragile.' }
    ];
    expect(materielAPrevoir(exercices)).toEqual([
      { numeros: ['6.3'], materiel: 'Bout vertical gradué et lesté.' },
      { numeros: ['7.2', '7.4'], materiel: 'Objets lestés figurant un fond fragile.' }
    ]);
  });
});
