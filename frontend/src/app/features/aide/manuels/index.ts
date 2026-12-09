import { Manuel, lireManuel } from '../manuel';

import decouvrirLAppli from './decouvrir-l-appli.md';
import seConnecter from './se-connecter.md';
import installerLAppli from './installer-l-appli.md';
import monCompte from './mon-compte.md';
import horsLigne from './hors-ligne.md';

import aujourdhui from './aujourdhui.md';
import faireLAppel from './faire-l-appel.md';
import noterUnEleve from './noter-un-eleve.md';
import corrigerUneNote from './corriger-une-note.md';
import validerUneCompetence from './valider-une-competence.md';
import droitsDeNotation from './droits-de-notation.md';
import vueEnsembleEleve from './vue-ensemble-eleve.md';
import noterLesPresents from './noter-les-presents.md';
import syntheseDesNotes from './synthese-des-notes.md';
import syntheseDesCompetences from './synthese-des-competences.md';
import preparerLaSeance from './preparer-la-seance.md';
import palanqueesDeLaSeance from './palanquees-de-la-seance.md';
import parcoursDeFormation from './parcours-de-formation.md';
import ficheDeSecurite from './fiche-de-securite.md';
import groupesDePlongeurs from './groupes-de-plongeurs.md';
import consulterLePlanning from './consulter-le-planning.md';
import repondrePresence from './repondre-presence.md';
import trombinoscope from './trombinoscope.md';
import infosEleves from './infos-eleves.md';

import administration from './administration.md';
import ouvrirUneSaison from './ouvrir-une-saison.md';
import genererLesSeances from './generer-les-seances.md';
import gererLesSeances from './gerer-les-seances.md';
import ajouterUnMoniteur from './ajouter-un-moniteur.md';
import securiteSurface from './securite-surface.md';
import directeurTechniqueNonMoniteur from './directeur-technique-non-moniteur.md';
import dossierEleve from './dossier-eleve.md';
import relancesCaci from './relances-caci.md';
import inscrireEnFormation from './inscrire-en-formation.md';
import maintienSansFormation from './maintien-sans-formation.md';
import delivrerUnBrevet from './delivrer-un-brevet.md';
import groupesEntrainement from './groupes-entrainement.md';
import planningDesSoirees from './planning-des-soirees.md';
import progressionType from './progression-type.md';
import referentielMft from './referentiel-mft.md';
import baseDExercices from './base-d-exercices.md';
import organiserUneSortie from './organiser-une-sortie.md';
import organiserUnSejour from './organiser-un-sejour.md';
import identiteDeLaStructure from './identite-de-la-structure.md';

import inventaireMateriel from './inventaire-materiel.md';
import ajouterUnEquipement from './ajouter-un-equipement.md';
import ficheDeGestion from './fiche-de-gestion.md';
import controlesDUnBloc from './controles-d-un-bloc.md';
import preterDuMateriel from './preter-du-materiel.md';
import photosDuPret from './photos-du-pret.md';
import retourDUnPret from './retour-d-un-pret.md';
import miseAuRebut from './mise-au-rebut.md';
import inspectionTiv from './inspection-tiv.md';
import etiquettesQrCode from './etiquettes-qr-code.md';
import classeurExcelMateriel from './classeur-excel-materiel.md';
import signalerUnProblemeMateriel from './signaler-un-probleme-materiel.md';

import suivreSaProgression from './suivre-sa-progression.md';
import carnetDuSejour from './carnet-du-sejour.md';
import sejourParLien from './sejour-par-lien.md';
import materielDuSejour from './materiel-du-sejour.md';

/**
 * Tous les manuels, dans l'ordre d'affichage de chaque rubrique. Un nouveau
 * manuel s'ajoute ici (voir LISEZ-MOI.md) ; la clé est son adresse.
 */
const SOURCES: Record<string, string> = {
  'decouvrir-l-appli': decouvrirLAppli,
  'se-connecter': seConnecter,
  'installer-l-appli': installerLAppli,
  'mon-compte': monCompte,
  'hors-ligne': horsLigne,

  'aujourdhui': aujourdhui,
  'faire-l-appel': faireLAppel,
  'noter-un-eleve': noterUnEleve,
  'corriger-une-note': corrigerUneNote,
  'valider-une-competence': validerUneCompetence,
  'droits-de-notation': droitsDeNotation,
  'vue-ensemble-eleve': vueEnsembleEleve,
  'noter-les-presents': noterLesPresents,
  'synthese-des-notes': syntheseDesNotes,
  'synthese-des-competences': syntheseDesCompetences,
  'preparer-la-seance': preparerLaSeance,
  'palanquees-de-la-seance': palanqueesDeLaSeance,
  'parcours-de-formation': parcoursDeFormation,
  'fiche-de-securite': ficheDeSecurite,
  'groupes-de-plongeurs': groupesDePlongeurs,
  'consulter-le-planning': consulterLePlanning,
  'repondre-presence': repondrePresence,
  'trombinoscope': trombinoscope,
  'infos-eleves': infosEleves,

  'administration': administration,
  'ouvrir-une-saison': ouvrirUneSaison,
  'generer-les-seances': genererLesSeances,
  'gerer-les-seances': gererLesSeances,
  'ajouter-un-moniteur': ajouterUnMoniteur,
  'securite-surface': securiteSurface,
  'directeur-technique-non-moniteur': directeurTechniqueNonMoniteur,
  'dossier-eleve': dossierEleve,
  'relances-caci': relancesCaci,
  'inscrire-en-formation': inscrireEnFormation,
  'maintien-sans-formation': maintienSansFormation,
  'delivrer-un-brevet': delivrerUnBrevet,
  'groupes-entrainement': groupesEntrainement,
  'planning-des-soirees': planningDesSoirees,
  'progression-type': progressionType,
  'referentiel-mft': referentielMft,
  'base-d-exercices': baseDExercices,
  'organiser-une-sortie': organiserUneSortie,
  'organiser-un-sejour': organiserUnSejour,
  'identite-de-la-structure': identiteDeLaStructure,

  'inventaire-materiel': inventaireMateriel,
  'ajouter-un-equipement': ajouterUnEquipement,
  'fiche-de-gestion': ficheDeGestion,
  'controles-d-un-bloc': controlesDUnBloc,
  'preter-du-materiel': preterDuMateriel,
  'photos-du-pret': photosDuPret,
  'retour-d-un-pret': retourDUnPret,
  'mise-au-rebut': miseAuRebut,
  'inspection-tiv': inspectionTiv,
  'etiquettes-qr-code': etiquettesQrCode,
  'classeur-excel-materiel': classeurExcelMateriel,
  'signaler-un-probleme-materiel': signalerUnProblemeMateriel,

  'suivre-sa-progression': suivreSaProgression,
  'carnet-du-sejour': carnetDuSejour,
  'sejour-par-lien': sejourParLien,
  'materiel-du-sejour': materielDuSejour
};

export const MANUELS: Manuel[] = Object.entries(SOURCES).map(([id, source]) => lireManuel(id, source));

/**
 * Le manuel d'une vidéo (« M3 ») : de préférence celui de la même rubrique,
 * une vidéo pouvant être citée par plusieurs manuels.
 */
export function manuelDeLaVideo(idVideo: string, rubrique?: string): Manuel | undefined {
  const citent = MANUELS.filter(m => m.videos.includes(idVideo));
  return citent.find(m => m.rubrique === rubrique) ?? citent[0];
}
