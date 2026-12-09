// M27 — Composer les palanquées de la séance au bassin et les envoyer aux moniteurs.
// Tournage du 2026-12-09, première série (changer cette date dans tous les scénarios les fait tous retourner).
// Piscine du lundi 14 septembre (V138) : Anis, Léa, Yanis et Hugo, des
// Débutants, y sont présents ; Tiago (e1), Flora (e2) et Gwendoline (e3) ont
// répondu présents à la soirée ; les Débutants ont trois exercices au
// programme. Flora est référente des Débutants : leurs palanquées sont les siennes.
export default {
  id: 'M27',
  titre: 'Composer les palanquées de la séance',
  public: 'Moniteur',
  resume: 'Au bassin, répartir les présents du groupe en palanquées, donner son rôle à chaque moniteur, choisir les exercices, puis envoyer à chacun sa palanquée par e-mail.',
  compte: 'e2@club.fr',

  async jouer(g) {
    const { page, pause, legende, toucher, choisir, menu, vignette, choisirSeanceDu } = g;

    await page.goto(`${process.env.APPLI ?? 'http://localhost:4200'}/eleves`);
    await pause(1000);
    await legende('Avant une séance en piscine ou en fosse, on répartit les présents en palanquées. Tout part de « Présences ».', 0);
    await menu('Présences');
    await choisirSeanceDu('14/09/2026');
    await toucher(page.getByRole('button', { name: 'Débutants', exact: true }), { apres: 1000 });
    await legende('À côté de « Préparer le programme », touchez « Palanquées ». Le même bouton est sur la page « Aujourd\'hui ».', 0);
    await toucher(page.getByRole('link', { name: 'Palanquées', exact: true }), { apres: 1800 });

    await legende('En haut, « À placer » : les encadrants qui ont répondu présents, puis les élèves annoncés présents.', 4500);
    await legende('Seuls les présents sont proposés ; en pointillés, ceux d\'un autre groupe.', 3500);
    await vignette();

    const aPlacer = page.locator('section.a-placer');
    const fenetre = page.locator('dialog[open]');
    await legende('Touchez un encadrant : la première palanquée se crée, il en est l\'encadrant responsable.', 0);
    await toucher(aPlacer.getByRole('button', { name: /^Flora VASSEUR/ }), { apres: 1500 });

    await legende('Touchez un élève, puis la palanquée où le mettre.', 0);
    await toucher(aPlacer.getByRole('button', { name: /^Anis / }), { apres: 1000 });
    await toucher(fenetre.getByRole('button', { name: /^Palanquée de Flora VASSEUR/ }), { apres: 1000 });
    await toucher(aPlacer.getByRole('button', { name: /^Léa / }), { apres: 1000 });
    await toucher(fenetre.getByRole('button', { name: /^Palanquée de Flora VASSEUR/ }), { apres: 1200 });
    await legende('Placé, il quitte « À placer » : on voit tout de suite qui reste.', 3000);

    await legende('Une deuxième palanquée : « + Nouvelle palanquée ».', 0);
    await toucher(aPlacer.getByRole('button', { name: /^Tiago NOGUEIRA/ }), { apres: 1000 });
    await toucher(fenetre.getByRole('button', { name: '+ Nouvelle palanquée' }), { apres: 1200 });
    await toucher(aPlacer.getByRole('button', { name: /^Gwendoline MARCHAND/ }), { apres: 1000 });
    await toucher(fenetre.getByRole('button', { name: /^Palanquée de Tiago NOGUEIRA/ }), { apres: 1200 });
    await legende('Le rôle se change sur la ligne du moniteur : ici, Gwendoline accompagne Tiago comme second encadrant.', 3500);
    const deuxieme = page.locator('section.palanquee').nth(1);
    await legende('Ou moniteur stagiaire, pour un moniteur en formation avec son tuteur.', 0);
    await choisir(deuxieme.getByLabel('Rôle de Gwendoline MARCHAND'), 'Moniteur stagiaire');
    await pause(1500);
    for (const eleve of [/^Yanis /, /^Hugo /]) {
      await toucher(aPlacer.getByRole('button', { name: eleve }), { apres: 900 });
      await toucher(fenetre.getByRole('button', { name: /^Palanquée de Tiago NOGUEIRA/ }), { apres: 1000 });
    }

    await legende('Chaque palanquée reprend le programme du groupe, tout coché. Décochez ce qu\'elle ne fera pas.', 0);
    await toucher(deuxieme.locator('details.exercices summary'), { apres: 1000 });
    await toucher(deuxieme.locator('label').filter({ hasText: 'Remontée en expiration' }).locator('input'), { apres: 1500 });

    await legende('Enregistrez.', 0);
    await toucher(page.getByRole('button', { name: 'Enregistrer les palanquées' }), { apres: 1500 });
    await legende('Puis « Envoyer aux encadrants » : chacun reçoit par e-mail sa palanquée, son rôle, ses élèves et ses exercices.', 0);
    page.once('dialog', d => d.accept());
    await toucher(page.getByRole('button', { name: 'Envoyer aux encadrants' }), { apres: 2500 });
    await legende('Modifiées après l\'envoi ? L\'écran le rappelle : pensez à les renvoyer.', 3500);
    await legende('Un élève qui se désiste reste dans sa palanquée, signalé en orange : rien n\'est retiré sans vous.', 4000);
    await legende(null, 0);
    await pause(500);
  }
};
