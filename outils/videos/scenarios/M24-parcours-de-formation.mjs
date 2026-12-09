// M24 — Le parcours de formation et la fiche d'un exercice.
// Tournage du 2026-12-09, lieu et matériel sur la fiche, N1 revu pour la piscine et la fosse ; 2026-11-21, une étape ouverte à la fois ; 2026-10-19, 12e série (changer cette date dans tous les scénarios les fait tous retourner).
// Parcours N1 de la saison de démo (progression type rattachée par V107) ;
// le texte ne cite aucun exercice précis, chaque geste vérifie que son
// élément existe.
export default {
  id: 'M24',
  titre: 'Le parcours de formation',
  public: 'Moniteur',
  resume: 'L\'année de chaque niveau étape par étape, les exercices prévus de l\'initiation à la maîtrise (dont les obligatoires pour valider), et la fiche complète de chaque exercice.',
  compte: 'e2@club.fr',

  async jouer({ page, pause, legende, toucher, menu, defiler, vignette, selon }) {
    await page.goto(`${process.env.APPLI ?? 'http://localhost:4200'}/`);
    await pause(1200);
    await legende(selon({
      telephone: 'Quels exercices faire avec vos élèves ce mois-ci ? Menu « Plus », puis « Parcours ».',
      ordinateur: 'Quels exercices faire avec vos élèves ce mois-ci ? Dans le menu en haut, « Parcours ».'
    }), 0);
    await menu('Parcours');
    await pause(1500);
    await legende('Choisissez le niveau. La progression de la saison en cours s\'ouvre d\'office.', 3500);
    await vignette();

    const enCours = page.locator('li.periode.en-cours');
    if (await enCours.count() > 0) {
      await enCours.scrollIntoViewIfNeeded();
      await legende('Chaque étape : ses mois, son milieu, les conseils du club. Celle du mois, « En ce moment », est ouverte ; touchez une autre étape pour l\'ouvrir.', 5000);
    } else {
      await defiler(400, 1500);
      await legende('Chaque étape : ses mois, son milieu, les conseils du club.', 3500);
    }
    await legende('Puis ses exercices, par compétence : I initiation, P perfectionnement, M maîtrise.', 4000);
    await legende('À droite, ce que l\'exercice a déjà : schéma, photos, vidéo.', 3500);
    const obligatoire = page.locator('li.periode details[open] a.exercice .obligatoire').first();
    if (await obligatoire.count() > 0) {
      await obligatoire.scrollIntoViewIfNeeded();
      await legende('« Obligatoire pour valider » : l\'élève doit avoir acquis cet exercice de maîtrise pour valider sa compétence.', 4500);
    }

    const exercice = (await enCours.count() > 0 ? enCours : page.locator('li.periode')).locator('a.exercice').first();
    if (await exercice.count() > 0) {
      await legende('Touchez un exercice : sa fiche complète s\'ouvre.', 0);
      await toucher(exercice, { apres: 1800 });
      await legende('Où il se fait (au sec, piscine, fosse, milieu naturel, avec la profondeur d\'eau), ses critères, son déroulement, le matériel à prévoir et son critère de réussite.', 5000);
      await defiler(450, 1500);
      await legende('Les conseils de l\'encadrant : points de vigilance, erreurs fréquentes, comment y remédier.', 4500);
      await defiler(450, 1500);
      await legende('Le schéma, et les photos et vidéos ajoutées par le club.', 3500);
      await defiler(600, 1500);
      await legende('Les étapes du parcours où il est prévu, et en bas l\'exercice précédent et le suivant.', 4000);
      const suivant = page.locator('nav.voisins a').last();
      if (await suivant.count() > 0) await toucher(suivant, { apres: 2000 });
    }
    await legende('La fiche s\'ouvre aussi depuis le programme de la séance et depuis la fiche de suivi d\'un élève.', 4500);
    await legende(null, 0);
    await pause(500);
  }
};
