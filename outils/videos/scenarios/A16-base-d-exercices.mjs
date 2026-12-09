// A16 — La base d'exercices.
// Tournage du 2026-12-09, lieu, profondeur et matériel ; 2026-11-21, blocs repliés (toucher pour ouvrir) ; 2026-10-19, 12e série (changer cette date dans tous les scénarios les fait tous retourner).
import { APPLI } from '../commun.mjs';

export default {
  id: 'A16',
  titre: 'La base d\'exercices',
  public: 'Administrateur',
  resume: 'Les exercices de chaque compétence du N1 au N3, par phase : critères, conseils, lieu, profondeur et matériel, schéma, photos et vidéos, et les maîtrises obligatoires pour valider la compétence.',
  compte: 'presidente@club.fr',
  format: 'ordinateur',

  async jouer({ page, pause, legende, toucher, administration, defiler, vignette }) {
    await page.goto(`${APPLI}/eleves`);
    await pause(1000);
    await administration('Base d\'exercices');
    await legende('Pour chaque compétence : ses exercices d\'initiation, de perfectionnement et de maîtrise.', 4500);
    await legende('Sous chaque exercice, les critères qu\'il fait travailler.', 3500);
    await vignette();
    await legende('Chaque compétence est repliée : touchez son titre pour voir ses exercices.', 0);
    await toucher(page.locator('section.bloc summary').first(), { apres: 1500 });
    await toucher(page.getByRole('button', { name: 'Modifier', exact: true }).first(), { apres: 1500 });
    await legende('« Modifier » : numéro, phase, intitulé, et les critères travaillés, au moins un.', 4500);
    await defiler(400, 2000);
    await legende('Déroulement, critère de réussite, et les conseils de l\'encadrant : vigilance, erreurs fréquentes.', 4500);
    await page.locator('dialog[open] #lieu').scrollIntoViewIfNeeded();
    await pause(800);
    await legende('« Se fait dès » : au sec, piscine, fosse ou milieu naturel, et la profondeur d\'eau qu\'il demande.', 5000);
    await legende('Et le matériel à prévoir : le programme de séance le rassemble pour le moniteur.', 4000);
    await defiler(500, 2000);
    await legende('Puis le schéma, les photos et les vidéos, ajoutés tout de suite.', 4000);
    await legende('Une photo n\'est acceptée qu\'avec l\'accord des personnes reconnaissables : le club suit des mineurs.', 4500);
    await legende('Une vidéo est un lien : la chaîne du club, ou une vidéo publiée par le club.', 4000);
    await legende('Seul un exercice de maîtrise fait passer ses critères à « Acquis ».', 4000);
    await toucher(page.getByRole('button', { name: 'Annuler' }).first(), { apres: 1000 });
    await legende('Un exercice déjà noté ne se supprime pas : on le désactive.', 3500);
    await page.locator('section.bloc').filter({ has: page.locator('.pastille.obligatoire') }).first()
      .locator('details').evaluate(d => { d.open = true; });
    await page.locator('details[open] .pastille.obligatoire').first().scrollIntoViewIfNeeded();
    await pause(1000);
    await legende('« Obligatoire » : un exercice de maîtrise que l\'élève doit avoir acquis pour valider la compétence.', 5000);
    await legende('Le MFT veut chaque critère validé : chaque critère qui a une maîtrise en a une obligatoire, cochée dans « Modifier ».', 5000);
    await legende('Au N1, tous les obligatoires se font en piscine ou en fosse, à 6 m au plus : le N1 se valide au bassin.', 5000);
    await page.evaluate(() => window.scrollTo(0, 0));
    await pause(800);
    await legende('« Fiche » montre l\'exercice tel que le voient les moniteurs.', 0);
    await toucher(page.getByRole('link', { name: 'Fiche', exact: true }).first(), { apres: 2500 });
    await defiler(500, 2000);
    await page.goBack();
    await pause(1500);
    await legende('Le N2 a aussi sa base : 9 exercices par compétence, PA20 et PE40, avec leurs schémas.', 0);
    await page.locator('select#version').selectOption({ label: 'N2 · MFT PA20 | PE40 (2026-05)' });
    await pause(2500);
    await legende('Au N2, les exercices de maîtrise se font en milieu naturel : en fosse, ils ne comptent qu\'à l\'entraînement.', 5000);
    await legende('Le N3 aussi : PA40, PE60 et compétences N3, entre 0 et 40 m, et de 40 à 60 m avec un E4.', 0);
    await page.locator('select#version').selectOption({ label: 'N3 · MFT PA40 | PE60 (2025-12)' });
    await pause(4000);
    await legende(null, 0);
    await pause(500);
  }
};
