// M25 — Moniteur du séjour : saisir une dépense, pour soi ou pour un élève, avec la photo ou le PDF de la note.
// Tournage du 2026-12-17, les dépenses rangées « Par catégorie », avec le total de chacune ; 2026-11-21, le contour de la note en direct sur l'aperçu de l'appareil photo, la photo de la note passe au scanner (bords trouvés, recadrage, filtre « Document ») ; même jour, « Ajouter une dépense » en toutes lettres au téléphone aussi (plus de bouton rond) ; 2026-11-16, la facture en PDF (« Joindre un PDF »), 17e série, la barre du séjour en bas de l'écran du téléphone, « Ajouter une dépense » en bouton rond « + » sur le téléphone, les frais en trois vues (Dépenses, Qui doit quoi, Comptes), les frais ouverts par l'onglet « Frais » (l'encart du haut de page retiré), les élèves notent aussi leurs frais (changer cette date dans tous les scénarios les fait tous retourner).
import { APPLI } from '../commun.mjs';

export default {
  id: 'M25',
  titre: 'Noter une dépense du séjour',
  public: 'Moniteur',
  resume: 'Inscrit au séjour, le moniteur voit ses comptes dans sa carte « Mon séjour », ouvre l\'onglet « Frais » et note ce qu\'il a payé, ou ce qu\'un élève a payé, avec la photo ou le PDF de la note, ou ce que le club a avancé.',
  compte: 'e2@club.fr',

  async jouer({ page, pause, legende, toucher, saisir, choisir, menu, vignette, selon }) {
    await page.goto(`${APPLI}/aujourdhui`);
    await pause(1000);
    await legende(selon({
      telephone: 'Flora part au séjour à Port-Cros. « Plus », puis « Séjours ».',
      ordinateur: 'Flora part au séjour à Port-Cros. Dans le menu en haut, « Séjours ».'
    }), 0);
    await menu('Séjours');
    await toucher(page.locator('main a').filter({ hasText: 'Séjour à Port-Cros' }).first(), { apres: 1500 });
    await legende('Dans sa carte « Mon séjour », la case « Mes comptes » : ce qu\'elle a payé, et ce qu\'elle doit ou ce qu\'on lui doit.', 4000);
    await legende(selon({
      telephone: 'Dans la barre du séjour, en bas de l\'écran, « Frais » : son solde en tête, puis une vue à la fois : les dépenses, qui doit quoi, les comptes.',
      ordinateur: 'L\'onglet « Frais » : son solde en tête, puis une vue à la fois : les dépenses, qui doit quoi, les comptes.'
    }), 0);
    await toucher(page.getByRole('tab', { name: 'Frais' }), { apres: 3000 });

    await legende('Camille, élève, a payé les glaces et a donné la note à Flora, qui la saisit pour elle : « Ajouter une dépense ».', 0);
    await toucher(page.getByRole('button', { name: 'Ajouter une dépense' }), { apres: 900 });
    await saisir('#d-libelle', 'Glaces sur le port');
    await saisir('#d-montant', '18,00');
    await choisir('#d-payeur', 'Camille Berthier');
    await legende(selon({
      telephone: '« Prendre une photo » ouvre l\'appareil photo sur la note ; « Choisir dans mes photos », la galerie du téléphone ; « Joindre un PDF », une facture reçue par e-mail.',
      ordinateur: '« Choisir dans mes photos » prend une photo de la note déjà sur l\'ordinateur ; « Joindre un PDF », une facture reçue par e-mail ; au téléphone, « Prendre une photo » ouvre l\'appareil photo.'
    }), 4500);
    await legende('Avec « Prendre une photo », un cadre bleu suit en direct les bords de la note sur l\'aperçu : « Déclencher » quand il est bien placé.', 4500);
    await legende('La photo passe au scanner : les bords de la note sont trouvés tout seuls, un coin se glisse du doigt ; « Recadrer » la remet droite, le filtre « Document » la rend bien lisible.', 5000);
    await legende('L\'appli lit sur la photo le montant total, la date et la catégorie, et remplit les cases vides : on vérifie. Sur un PDF, on les saisit.', 4500);
    await legende('Par défaut, partagée entre tout le monde. « Choisir qui partage » : seulement ceux qui en ont profité.', 0);
    await toucher(page.getByRole('button', { name: 'Choisir qui partage' }), { apres: 1200 });
    await toucher(page.getByRole('button', { name: 'Les plongeurs' }), { apres: 1500 });
    await vignette();
    await toucher(page.getByRole('button', { name: 'Enregistrer' }), { apres: 2000 });
    await legende('Les comptes se recalculent aussitôt. Flora ne modifie que ce qu\'elle a saisi.', 4000);
    await legende('Le club a payé le gonflage des blocs ? « Payé par » : « Le club ». Chacun lui doit sa part.', 0);
    await toucher(page.getByRole('button', { name: 'Ajouter une dépense' }), { apres: 900 });
    await saisir('#d-libelle', 'Gonflage des blocs');
    await saisir('#d-montant', '36,00');
    await choisir('#d-payeur', 'Le club');
    await toucher(page.getByRole('button', { name: 'Enregistrer' }), { apres: 2500 });
    await legende('« Par catégorie » range les dépenses sous Hébergement, Transport, Repas, Plongée, Autre, avec le total de chacune.', 0);
    await toucher(page.getByRole('button', { name: 'Par catégorie' }), { apres: 4000 });
    await legende('Dans « Qui doit quoi » : « … doit … au club ». Un moniteur du séjour note le remboursement.', 0);
    await toucher(page.getByRole('tab', { name: 'Qui doit quoi' }), { apres: 4000 });
    await legende('Tous les participants, élèves compris, notent aussi ce qu\'ils ont payé : par le lien et le code reçus par e-mail.', 4500);
    await legende(null, 0);
    await pause(500);
  }
};
