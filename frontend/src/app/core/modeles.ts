/**
 * NON_ABORDE : NT non travaillé (jamais noté ; noté sur une séance, il annule ce
 * qui y a été noté) ; NON_ACQUIS : NA non acquis.
 */
export type Statut = 'NON_ABORDE' | 'NON_ACQUIS' | 'EN_COURS' | 'ACQUIS';

export interface Session {
  jetonAcces: string;
  expireDansSecondes: number;
  nomComplet: string;
  email: string;
  roles: string[];
  niveauEncadrement: 'E1' | 'E2' | 'E3' | 'E4' | null;
  nom: string;
  prenom: string;
  numeroLicence: string | null;
  /** Fin de validité du CACI de l'encadrant (saisie par un admin). */
  certificatValideJusquAu: string | null;
  /** Détail du CACI, saisi par un admin : date de l'examen, médecin, cases cochées. */
  caciDateExamen?: string | null;
  caciMedecin?: string | null;
  caciActivites?: string[];
  /** Pour se reconnaître (référent d'un groupe) ; absent d'une session ouverte avant son ajout. */
  id?: number;
}

export interface CursusVue {
  id: number;
  eleveId: number;
  eleve: string;
  niveau: 'N1' | 'N2' | 'N3';
  saison: string;
  statut: string;
}

/**
 * Appartenance d'un élève à une saison sans formation (pas de niveau, pas de
 * référentiel) : pour un élève déjà breveté qui continue de plonger avec le
 * club. À distinguer d'un CursusVue, qui porte toujours un niveau.
 */
/** Un élève proposé dans le formulaire d'inscription, vu depuis la saison choisie. */
export interface CandidatInscription {
  eleveId: number;
  nom: string;
  prenom: string;
  /** null : aucun brevet connu (débutant). */
  niveauActuel: string | null;
  /** true : niveau repris de la fiche élève, pas d'un brevet délivré dans l'appli. */
  niveauDeclare: boolean;
  /** Saisons antérieures avec un cursus ou une adhésion ; 0 = première saison au club. */
  saisonsPrecedentes: number;
  derniereSaison: string | null;
  /** Niveaux déjà ouverts pour l'élève sur la saison choisie. */
  inscriptionsSaison: string[];
  adhesionSaison: boolean;
  niveauPropose: 'N1' | 'N2' | 'N3' | null;
  motifProposition: string;
}

/** Inscription au club à jour pour une saison (V86) : présente = OK, absente = KO. */
export interface InscriptionClubVue {
  eleveId: number;
  saisonId: number;
  inscritLe: string;
  /** Qui l'a notée ; null si son compte a été supprimé. */
  saisiPar: string | null;
}

export interface AdhesionVue {
  id: number;
  eleveId: number;
  eleve: string;
  saisonId: number;
  saison: string;
  adhereLe: string;
}

export interface CritereVue {
  id: number;
  ordre: number;
  savoirFaire: string;
  critereRealisation: string | null;
  statut: Statut;
  parQui: string | null;
  le: string | null;
  commentaire: string | null;
  /**
   * N2/N3 : dernière note prise en piscine ou en fosse. Suivi d'entraînement,
   * sans effet sur `statut` (obtenu en milieu naturel). Absent d'une grille
   * mise en cache avant son arrivée.
   */
  entrainement?: SuiviEntrainementVue | null;
  /** Exercice de la base sur lequel la dernière note a été prise ; null sans exercice. */
  exercice?: ExerciceNoteVue | null;
  /** État de cet exercice ; `statut` est celui du critère qui en découle. */
  statutExercice?: Statut | null;
  /**
   * Dernière note de chaque exercice sur ce critère, entraînement à part :
   * la notation sous un exercice de la séance montre l'état de l'exercice.
   * Absent d'une grille mise en cache avant son arrivée.
   */
  etatsExercices?: EtatExerciceVue[];
  /** Critère validé seul, par les encadrants du groupe (choix du club, 2026) ; null sinon. */
  validation?: { le: string; par: string } | null;
  /** Accords donnés pour valider ce critère seul. */
  accords?: AccordValidationVue[];
  /** Exercices de maîtrise obligatoires de ce critère pas encore acquis. */
  maitriseAttendue?: string[];
  /**
   * La dernière note est un NT « non travaillé » sur sa séance : `statut` est
   * l'état d'avant cette séance. Absent d'une grille mise en cache avant son arrivée.
   */
  nonTravaille?: boolean;
}

export interface EtatExerciceVue {
  /** Exercice de la base ; null pour un exercice libre (alors `exerciceLibre`, son intitulé). */
  exerciceId: number | null;
  exerciceLibre: string | null;
  entrainement: boolean;
  /** État saisi pour l'exercice. */
  statut: Statut;
  parQui: string;
  le: string;
  commentaire: string | null;
  /** Phase de l'exercice noté (copiée sur la note pour un exercice libre). */
  phase?: PhaseExercice | null;
}

export interface SuiviEntrainementVue {
  statut: Statut;
  parQui: string;
  le: string;
  commentaire: string | null;
  exercice?: ExerciceNoteVue | null;
  statutExercice?: Statut | null;
}

// ----------------------------------------------------------------
//  Base d'exercices par compétence (initiation, perfectionnement, maîtrise).
// ----------------------------------------------------------------

export type PhaseExercice = 'INITIATION' | 'PERFECTIONNEMENT' | 'MAITRISE';

/** Un exercice de la base, rattaché à une compétence (bloc) d'une version du MFT. */
export interface ExerciceBaseVue {
  id: number;
  blocId: number;
  /** Numéro du document du club, « 1.7 ». */
  numero: string;
  ordre: number;
  phase: PhaseExercice;
  intitule: string;
  deroulement: string | null;
  critereReussite: string | null;
  /** Désactivé : plus proposé, mais lisible sur les notes passées. */
  actif: boolean;
  /** Un schéma se lit par `ApiService.schemaExercice`. Absent d'une grille mise en cache avant. */
  aSchema?: boolean;
  /** Critères de la compétence que l'exercice fait travailler. Absent d'une grille mise en cache avant. */
  critereIds?: number[];
  /** Points de vigilance, erreurs fréquentes et remédiation. Absent d'une grille mise en cache avant. */
  conseils?: string | null;
  /** Photos et vidéos : elles se voient sur la fiche complète (`/exercices/:id`). */
  nombrePhotos?: number;
  nombreVideos?: number;
  /** Exercice de maîtrise à acquérir pour valider la compétence. Absent d'une grille mise en cache avant. */
  obligatoire?: boolean;
  /** Lieu le plus simple où il se fait ; null : non précisé. Absent d'une grille mise en cache avant. */
  lieu?: LieuExercice | null;
  /** Profondeur d'eau qu'il demande, en mètres. */
  profondeurMin?: number | null;
  /** Matériel à prévoir pour la séance. */
  materiel?: string | null;
}

/** Du plus simple au plus exigeant : un exercice de piscine se fait aussi en fosse et en milieu naturel. */
export type LieuExercice = 'AU_SEC' | 'PISCINE' | 'FOSSE' | 'MILIEU_NATUREL';

/** Fiche complète d'un exercice de la base (`GET /api/exercices/{id}`), réseau obligatoire. */
export interface FicheExerciceVue {
  id: number;
  referentielId: number;
  niveau: 'N1' | 'N2' | 'N3';
  versionMft: string;
  blocId: number;
  blocOrdre: number;
  bloc: string;
  regroupement: string | null;
  numero: string;
  phase: PhaseExercice;
  intitule: string;
  deroulement: string | null;
  critereReussite: string | null;
  conseils: string | null;
  lieu: LieuExercice | null;
  profondeurMin: number | null;
  materiel: string | null;
  actif: boolean;
  aSchema: boolean;
  criteres: { id: number; savoirFaire: string }[];
  photos: PhotoExerciceVue[];
  videos: VideoExerciceVue[];
  /** Périodes des progressions types où l'exercice est prévu. */
  periodes: {
    progressionId: number; progression: string; rang: number; intitule: string;
    moisDebut: number | null; moisFin: number | null;
    plongeeDebut?: number | null; plongeeFin?: number | null;
    milieu: 'ARTIFICIEL' | 'NATUREL' | null;
  }[];
  precedent: VoisinExerciceVue | null;
  suivant: VoisinExerciceVue | null;
}

export interface PhotoExerciceVue {
  id: number;
  legende: string | null;
}

export interface VideoExerciceVue {
  id: number;
  /** https://… ou /medias/… (vidéo publiée par le club). */
  adresse: string;
  legende: string | null;
}

export interface VoisinExerciceVue {
  id: number;
  numero: string;
  intitule: string;
  phase: PhaseExercice;
}

/** L'exercice sur lequel une note a été prise. */
/** Exercice d'une note : de la base, ou libre (programme de la séance) : alors sans id ni numéro. */
export interface ExerciceNoteVue {
  id: number | null;
  numero: string | null;
  intitule: string;
  phase: PhaseExercice;
  /** Compétence travaillée ; null pour un exercice libre. */
  blocId: number | null;
  /** Critères travaillés : renseignés seulement dans le programme d'une séance. */
  critereIds?: number[] | null;
}

/** Exercice de la base dont un exercice du programme est tiré : toujours un id et un numéro. */
export type ExerciceBaseNoteVue = ExerciceNoteVue & { id: number; numero: string; blocId: number };

export interface DemandeExerciceBase {
  numero: string;
  ordre: number;
  phase: PhaseExercice;
  intitule: string;
  deroulement: string | null;
  critereReussite: string | null;
  actif: boolean;
  /** Au moins un critère de la compétence. */
  critereIds: number[];
  /** Chaîne vide : efface les conseils. */
  conseils: string;
  /** Exercice de maîtrise exigé pour valider la compétence (jamais pour une autre phase). */
  obligatoire: boolean;
  /** Null : inchangé (comme les conseils) ; chaîne vide : retiré. */
  lieu: LieuExercice | '' | null;
  /** En mètres, de 1 à 60 ; 0 : retirée ; null : inchangée. */
  profondeurMin: number | null;
  /** Null : inchangé ; chaîne vide : effacé. */
  materiel: string | null;
}

export interface BlocVue {
  id: number;
  intitule: string;
  evaluationTransverse: boolean;
  validerEnDernier: boolean;
  acquis: number;
  total: number;
  valide: boolean;
  /** NT / ECA / A, calculé par le serveur. Absent d'une grille mise en cache avant son arrivée. */
  etat?: EtatCompetence;
  /** Critères acquis à l'entraînement en piscine ou fosse (N2/N3). */
  acquisEntrainement?: number;
  dateValidation: string | null;
  valideePar: string | null;
  /** "Commun"/"PA20"/"PE40"... pour les niveaux qui se scindent en plusieurs qualifications. */
  regroupement: string | null;
  /** Revisions post-PE20 (decembre 2025) uniquement : null sur les blocs plus anciens. */
  competenceAttendue: string | null;
  comportement: string | null;
  theorie: string | null;
  modalitesEvaluation: string | null;
  /** Fin de la dernière période de la progression suivie qui contient ce bloc ; null sans progression. */
  echeance: string | null;
  /** Échéance passée, bloc non validé et critères pas tous acquis (calculé par le serveur). */
  enRetard: boolean;
  /** Progression par plongées : dernière plongée de la dernière étape qui contient ce bloc. */
  echeancePlongee?: number | null;
  criteres: CritereVue[];
  /** Base d'exercices de la compétence (actifs). Absent d'une grille mise en cache avant son arrivée. */
  exercices?: ExerciceBaseVue[];
  /**
   * Critères tous acquis mais exercices de maîtrise manquants : numéros des
   * obligatoires pas encore acquis (`maitriseObligatoire`), ou, sans exercice
   * obligatoire, de ceux dont un seul suffit (vide sinon, absent d'un ancien cache).
   */
  maitriseAttendue?: string[];
  maitriseObligatoire?: boolean;
  /** Accords déjà donnés par les encadrants du groupe pour valider la compétence. */
  accords?: AccordValidationVue[];
}

export interface AccordValidationVue {
  moniteurId: number;
  nom: string;
  le: string;
}

/** Réponse à « Valider » / « Donner mon accord » : validée, ou accords donnés sur ceux nécessaires. */
export interface EtatValidationVue {
  validee: boolean;
  accords: number;
  accordsRequis: number;
}

/** Une période de la progression suivie par le cursus. */
export interface PeriodeGrilleVue {
  intitule: string;
  moisDebut: number | null;
  moisFin: number | null;
  plongeeDebut?: number | null;
  plongeeFin?: number | null;
  milieu: 'ARTIFICIEL' | 'NATUREL' | null;
  note: string | null;
  blocIds: number[];
}

export interface GrilleVue {
  cursusId: number;
  eleveId: number;
  eleve: string;
  aPhoto: boolean;
  email: string | null;
  telephone: string | null;
  contactUrgenceNom: string | null;
  contactUrgenceTelephone: string | null;
  /** Dates au format ISO (AAAA-MM-JJ). */
  dateNaissance: string | null;
  certificatValideJusquAu: string | null;
  tailleGilet: string | null;
  tailleCombinaison: string | null;
  niveau: 'N1' | 'N2' | 'N3';
  versionMft: string;
  saison: string;
  statut: string;
  milieuNaturelExclusif: boolean;
  niveauEncadrantValidation: 'E1' | 'E2' | 'E3' | 'E4';
  prerogativeProfondeur: number;
  seancesNage: number;
  seancesBloc: number;
  seancesPlongee: number;
  criteresAcquis: number;
  criteresTotal: number;
  blocs: BlocVue[];
  /** Progression suivie par la saison pour ce référentiel ; null et liste vide sinon. */
  progression: string | null;
  periodes: PeriodeGrilleVue[];
  /** Découpage de la progression suivie ; absent d'une grille mise en cache avant (= MOIS). */
  decoupage?: DecoupageProgression | null;
  /**
   * Numéro de plongée en milieu naturel de l'élève pour chaque séance où il y est
   * présent (clé : id de la séance), à venir comprises.
   */
  numerosPlongee?: Record<number, number>;
  /** Plongées en milieu naturel déjà faites. */
  plongeesFaites?: number;
  /**
   * Séances où l'élève est noté présent : les seules où on peut le noter.
   * Peut manquer dans une grille mise en cache avant cette règle.
   */
  seancesPresent?: number[];
  /**
   * Programme d'exercices des séances de la saison (sa formation et les
   * exercices communs). Peut manquer dans une grille mise en cache avant.
   */
  programmes?: ProgrammeGrilleVue[];
  /** Référents du groupe d'entraînement de l'élève : ils notent au nom d'un autre encadrant et valident seuls. */
  referentIds?: number[];
  referentielId?: number;
  /**
   * Encadrants du groupe habilités au niveau : une compétence est validée quand
   * {@link accordsRequis} d'entre eux (la moitié) l'ont acceptée. Vide sans groupe.
   */
  votantIds?: number[];
  accordsRequis?: number;
}

export interface ExerciceGrilleVue {
  intitule: string;
  consignes: string | null;
  dureeMinutes: number | null;
  /** Groupe d'entraînement qui l'a préparé ; null : programme commun de la séance. */
  groupe?: string | null;
  critereIds: number[];
  /** Exercice de la base dont il est tiré ; null pour un exercice libre. */
  exerciceBase?: ExerciceBaseNoteVue | null;
  /** Phase : celle de la base, ou choisie pour un exercice libre ; null si non précisée. */
  phase?: PhaseExercice | null;
  /** Celui de la base, ou saisi pour un exercice libre. Absent d'une grille mise en cache avant. */
  critereReussite?: string | null;
  /** Un schéma existe : celui de la base (`exerciceBase.id`) ou celui de l'exercice libre (`schemaId`). */
  aSchema?: boolean;
  schemaId?: number | null;
}

export interface ProgrammeGrilleVue {
  seanceId: number;
  exercices: ExerciceGrilleVue[];
}

// ----------------------------------------------------------------
//  Programme d'exercices d'une séance, préparé par un moniteur.
// ----------------------------------------------------------------

export interface CritereExerciceVue {
  id: number;
  blocId: number;
  bloc: string;
  savoirFaire: string;
}

export interface ExerciceVue {
  id: number;
  /** Groupe d'entraînement qui l'a préparé ; null : programme commun de la séance. */
  groupeId: number | null;
  ordre: number;
  intitule: string;
  consignes: string | null;
  dureeMinutes: number | null;
  /** Null : exercice commun (échauffement, nage), sans critère. */
  referentielId: number | null;
  niveau: 'N1' | 'N2' | 'N3' | null;
  criteres: CritereExerciceVue[];
  /** Exercice de la base dont il est tiré ; null pour un exercice libre. */
  exerciceBase: ExerciceBaseNoteVue | null;
  /** Phase : celle de la base, ou choisie pour un exercice libre ; null si non précisée. */
  phase: PhaseExercice | null;
  /** Celui de la base, ou saisi pour un exercice libre. */
  critereReussite: string | null;
  /** Un schéma existe : celui de la base (`exerciceBase.id`) ou celui de l'exercice libre (`schemaId`). */
  aSchema: boolean;
  schemaId: number | null;
}

/** Formation proposée : celles des élèves de la saison (effectif), puis les versions actives du MFT. */
export interface FormationProgrammeVue {
  referentielId: number;
  niveau: 'N1' | 'N2' | 'N3';
  versionMft: string;
  eleves: number;
}

/**
 * Groupe d'entraînement de la saison de la séance. `modifiable` : l'utilisateur
 * prépare son programme (encadrant attitré ou admin) ; `mien` : il l'encadre.
 */
export interface GroupeProgrammeVue {
  id: number;
  nom: string;
  niveauPrepare: 'N1' | 'N2' | 'N3' | null;
  eleves: number;
  modifiable: boolean;
  mien: boolean;
}

export interface ProgrammeVue {
  seanceId: number;
  formations: FormationProgrammeVue[];
  groupes: GroupeProgrammeVue[];
  /** Tous les programmes de la séance : le commun et ceux des groupes. */
  exercices: ExerciceVue[];
}

export interface DemandeExercice {
  intitule: string;
  consignes: string | null;
  dureeMinutes: number | null;
  referentielId: number | null;
  critereIds: number[];
  exerciceBaseId: number | null;
  /** Exercice libre : initiation, perfectionnement ou maîtrise, facultatif. */
  phase: PhaseExercice | null;
  /** Exercice libre, facultatifs ; un exercice de la base garde ceux de la base. */
  critereReussite: string | null;
  /** Déposé avant par `ApiService.deposerSchemaProgramme`. */
  schemaId: number | null;
}

export interface SeanceVue {
  id: number;
  date: string;
  /** Rang de la séance dans sa journée (1, 2, 3…) : plusieurs séances peuvent partager la même date. */
  ordre: number;
  milieu: 'ARTIFICIEL' | 'NATUREL';
  lieu: string | null;
  /** Point de plongée précis au sein du lieu (épave, tombant…). */
  site: string | null;
  profondeurMax: number | null;
  /** Affiché « Info complémentaire ». */
  commentaire: string | null;
  /** false dès que la séance porte des présences ou des évaluations : milieu et profondeur figés. */
  modifiable: boolean;
  /** Une fiche de sécurité (A322-72) a déjà été enregistrée pour cette séance. */
  ficheSecurite: boolean;
  /** Sa fiche est signée par le DP : elle ne se modifie plus, elle s'imprime. Absent des données hors ligne. */
  ficheSignee?: boolean;
  /** Le DP enregistré sur sa fiche, seul à pouvoir la signer ; null sans fiche. */
  ficheDpId?: number | null;
}

export interface EvaluationVue {
  id: number;
  critereId: number;
  statut: Statut;
  commentaire: string | null;
  dateEvaluation: string;
  parQui: string;
  /** Référent qui a saisi la note au nom de `parQui` ; null s'il a noté lui-même. */
  saisiPar?: string | null;
  /** N2/N3 noté en piscine ou en fosse : suivi d'entraînement. */
  entrainement?: boolean;
  /** Exercice de la base noté ; null sans exercice. */
  exercice?: ExerciceNoteVue | null;
  /** État de l'exercice noté ; `statut` est celui du critère qui en découle. */
  statutExercice?: Statut | null;
}

export interface MoniteurVue {
  id: number;
  email: string;
  nom: string;
  prenom: string;
  actif: boolean;
  niveauEncadrement: 'E1' | 'E2' | 'E3' | 'E4' | null;
  /** Niveau d'encadrement préparé (moniteur en formation) ; un stagiaire E3 encadre comme un E3. */
  niveauEncadrementPrepare: 'E1' | 'E2' | 'E3' | 'E4' | null;
  /** Niveau de plongeur (N1 à N5), distinct de l'encadrement : un E1 peut n'être que N2. */
  niveauPlongeur: string | null;
  numeroLicence: string | null;
  certificatValideJusquAu: string | null;
  /** Date de l'examen portée sur le CACI, médecin (MEDECINS_CACI) et cases cochées (CASES_CACI). */
  caciDateExamen: string | null;
  caciMedecin: string | null;
  caciActivites: string[];
  admin: boolean;
  /** Gère le matériel du club et les prêts. */
  directeurTechnique: boolean;
  /** Technicien en inspection visuelle : remplit les fiches d'inspection des blocs. */
  tiv: boolean;
  /** Établit les fiches de sécurité sans être E3 ni E4. */
  ficheSecurite: boolean;
  autorisationImage: boolean;
  aPhoto: boolean;
}

/**
 * Un e-mail de relance CACI parti (trace gardée 2 ans) : date, destinataire
 * et personnes concernées, jamais la fin de validité ni le texte de l'e-mail.
 */
export interface RelanceCaciVue {
  envoyeLe: string;
  destinataireNom: string;
  destinatairePrenom: string;
  destinataireEmail: string;
  personnes: { nom: string; prenom: string }[];
}

/** Une séance confiée à un compte de sécurité surface. */
export interface SeanceConfieeVue {
  id: number;
  date: string;
  ordre: number;
  milieu: 'ARTIFICIEL' | 'NATUREL';
  lieu: string | null;
  site: string | null;
  commentaire: string | null;
}

/**
 * Compte « sécurité surface » : pas moniteur du club, ne fait que compléter
 * au retour les fiches de sécurité des séances qui lui sont confiées, jusqu'à
 * sa date de fin d'accès (incluse).
 */
export interface CompteSurfaceVue {
  id: number;
  email: string;
  nom: string;
  prenom: string;
  /** Se connecte aujourd'hui. */
  actif: boolean;
  /** Désactivé parce que la date de fin d'accès est passée, pas à la main. */
  accesTermine: boolean;
  accesJusquAu: string | null;
  seances: SeanceConfieeVue[];
}

/**
 * Directeur technique qui n'est pas moniteur du club : ne gère que le
 * matériel, les prêts et les sorties (rôle DIRECTEUR_TECHNIQUE seul).
 */
export interface CompteMaterielVue {
  id: number;
  email: string;
  nom: string;
  prenom: string;
  actif: boolean;
}

export interface DemandeCompteMateriel {
  email: string;
  nom: string;
  prenom: string;
}

export interface DemandeCompteSurface {
  email: string;
  nom: string;
  prenom: string;
  seanceIds: number[];
  accesJusquAu: string | null;
}

export interface SeanceEnTete {
  id: number;
  date: string;
  lieu: string | null;
  milieu: 'ARTIFICIEL' | 'NATUREL';
}

export interface LigneRoster {
  cursusId: number;
  eleveId: number;
  eleve: string;
  niveau: 'N1' | 'N2' | 'N3';
  caciValide: boolean;
  /** Fin de validité du certificat médical (AAAA-MM-JJ), null si non renseignée. */
  caciFinValidite: string | null;
  /** Date de l'examen portée sur le CACI, médecin (MEDECINS_CACI) et cases cochées (CASES_CACI). */
  caciDateExamen: string | null;
  caciMedecin: string | null;
  caciActivites: string[];
  seancesBloc: number;
  seancesNage: number;
  /** Clé = id de séance ; valeur = atelier (NAGE/BLOC/…) ou statut (ABSENT/EXCUSE). */
  presencesParSeance: Record<number, string>;
  aPhoto: boolean;
  /** Barre de progression : critères effectués (compétence validée = tous ses critères) sur le total. */
  avancement: AvancementFormation;
}

export interface AvancementFormation {
  pourcentage: number;
  criteresEffectues: number;
  criteresTotal: number;
  competencesValidees: number;
  competences: number;
}

export interface RosterVue {
  seances: SeanceEnTete[];
  eleves: LigneRoster[];
}

export interface CelluleMatrice {
  seanceId: number | null;
  date: string;
  statut: Statut;
  parQui: string;
  /** N2/N3 noté en piscine ou fosse : suivi d'entraînement, sans effet sur l'acquisition. */
  entrainement?: boolean;
  /** Exercice de la base noté, détaillé dans `MatriceVue.exercices`. */
  exerciceId?: number | null;
  commentaire?: string | null;
  /** État de l'exercice noté ; `statut` est celui du critère qui en découle. */
  statutExercice?: Statut | null;
  /** Exercice libre du programme noté (intitulé et phase copiés sur la note). */
  exerciceLibre?: string | null;
  phaseExercice?: PhaseExercice | null;
}

export interface LigneMatrice {
  critereId: number;
  blocIntitule: string;
  regroupement: string | null;
  savoirFaire: string;
  historique: CelluleMatrice[];
}

export interface MatriceVue {
  eleve: string;
  niveau: 'N1' | 'N2' | 'N3';
  /** N2/N3 : la vue sépare l'entraînement en piscine/fosse de la validation en milieu naturel. */
  milieuNaturelExclusif?: boolean;
  seances: SeanceEnTete[];
  lignes: LigneMatrice[];
  /** Base d'exercices de la formation, pour détailler les exercices notés. */
  exercices?: ExerciceBaseVue[];
  /** Programme d'exercices des séances (commun et groupe de l'élève), exercices libres compris. */
  programmes?: ProgrammeGrilleVue[];
  /** Séances où l'élève est noté présent, même sans note. */
  seancesPresent?: number[];
}

export type JourSemaine = 'MONDAY' | 'TUESDAY' | 'WEDNESDAY' | 'THURSDAY' | 'FRIDAY' | 'SATURDAY' | 'SUNDAY';

/** Une même séance chaque jour de la semaine choisi, sur la période. */
export interface DemandeGenerationSaison {
  dateDebut: string;
  dateFin: string;
  jours: JourSemaine[];
  milieu: 'ARTIFICIEL' | 'NATUREL';
  lieu: string;
  site: string;
  profondeurMax: number | null;
  info: string;
  /** A, B ou C ; vide : les vacances ne sont pas retirées. */
  zoneVacances: string;
  exclureFeries: boolean;
}

export interface GenerationSaisonVue {
  saison: string;
  saisonOuverte: boolean;
  nbSeances: number;
  /** Séances déjà présentes sur la période : les nouvelles s'y ajouteraient. */
  seancesExistantes: number;
  seances: { date: string; ordre: number; milieu: 'ARTIFICIEL' | 'NATUREL'; lieu: string | null;
             site: string | null; profondeurMax: number | null; commentaire: string | null }[];
  exclusions: { motif: string; debut: string; fin: string; seancesRetirees: number }[];
}

export interface SaisonVue {
  id: number;
  libelle: string;
  dateDebut: string;
  dateFin: string;
  ouverte: boolean;
}

export interface EleveVue {
  id: number;
  nom: string;
  prenom: string;
  dateNaissance: string | null;
  numeroLicence: string | null;
  certificatValideJusquAu: string | null;
  /** Date de l'examen portée sur le CACI, médecin (MEDECINS_CACI) et cases cochées (CASES_CACI). */
  caciDateExamen: string | null;
  caciMedecin: string | null;
  caciActivites: string[];
  /** Déclaratif : brevet obtenu avant l'outil ou dans un autre club, sans cursus DELIVRE dans l'app. */
  dernierNiveau: string | null;
  email: string | null;
  telephone: string | null;
  contactUrgenceNom: string | null;
  contactUrgenceTelephone: string | null;
  /** Tailles pour le prêt de matériel, en texte libre (S, M, T3, 12 ans…). */
  tailleGilet: string | null;
  tailleCombinaison: string | null;
  autorisationLegale: boolean;
  autorisationImage: boolean;
  archive: boolean;
  /** Jamais vrai sans le droit à l'image. */
  aPhoto: boolean;
}

export interface LigneTrombinoscope {
  eleveId: number;
  cursusId: number;
  eleve: string;
  niveau: 'N1' | 'N2' | 'N3';
  aPhoto: boolean;
  autorisationImage: boolean;
}

export interface LigneTrombinoscopeMoniteur {
  id: number;
  nomComplet: string;
  niveauEncadrement: 'E1' | 'E2' | 'E3' | 'E4' | null;
  aPhoto: boolean;
  autorisationImage: boolean;
}

export interface Controle {
  code: string;
  libelle: string;
  satisfait: boolean;
  detail: string;
}

export interface CritereReferentielVue {
  id: number;
  ordre: number;
  savoirFaire: string;
  critereRealisation: string | null;
  commentaire: string | null;
}

export interface BlocReferentielVue {
  id: number;
  intitule: string;
  ordre: number;
  evaluationTransverse: boolean;
  validerEnDernier: boolean;
  /** Revisions post-PE20 (decembre 2025) uniquement : null sur les blocs plus anciens. */
  competenceAttendue: string | null;
  comportement: string | null;
  theorie: string | null;
  modalitesEvaluation: string | null;
  /** "Commun"/"PA20"/"PE40"... pour les niveaux qui se scindent en plusieurs qualifications. */
  regroupement: string | null;
  criteres: CritereReferentielVue[];
}

export interface ReferentielVue {
  id: number;
  niveau: 'N1' | 'N2' | 'N3';
  versionMft: string;
  source: string | null;
  dateApplication: string;
  actif: boolean;
  ageMinimum: number;
  niveauPrerequis: 'N1' | 'N2' | 'N3' | null;
  qualificationRequise: string | null;
  milieuNaturelExclusif: boolean;
  niveauEncadrantValidation: 'E1' | 'E2' | 'E3' | 'E4';
  niveauEncadrantDelivrance: 'E1' | 'E2' | 'E3' | 'E4';
  profondeurMaxValidation: number;
  profondeurMaxFormation: number;
  prerogativeProfondeur: number;
  blocs: BlocReferentielVue[];
}

/** Formulaire d'édition d'un référentiel : mêmes champs, sans id ni blocs (gérés séparément). */
export interface DemandeReferentiel {
  niveau: 'N1' | 'N2' | 'N3';
  versionMft: string;
  source: string | null;
  dateApplication: string;
  actif: boolean;
  ageMinimum: number;
  niveauPrerequis: 'N1' | 'N2' | 'N3' | null;
  qualificationRequise: string | null;
  milieuNaturelExclusif: boolean;
  niveauEncadrantValidation: 'E1' | 'E2' | 'E3' | 'E4';
  niveauEncadrantDelivrance: 'E1' | 'E2' | 'E3' | 'E4';
  profondeurMaxValidation: number;
  profondeurMaxFormation: number;
  prerogativeProfondeur: number;
}

export interface DemandeBlocReferentiel {
  intitule: string;
  ordre: number;
  evaluationTransverse: boolean;
  validerEnDernier: boolean;
  competenceAttendue: string | null;
  comportement: string | null;
  theorie: string | null;
  modalitesEvaluation: string | null;
  regroupement: string | null;
}

export interface DemandeCritereReferentiel {
  ordre: number;
  savoirFaire: string;
  critereRealisation: string | null;
  commentaire: string | null;
}

export interface Eligibilite {
  eligible: boolean;
  controles: Controle[];
}

export interface MoniteurOptionVue {
  id: number;
  nomComplet: string;
  niveauEncadrement: 'E1' | 'E2' | 'E3' | 'E4' | null;
}

export type FonctionPalanquee = 'PLONGEUR' | 'GUIDE_PALANQUEE' | 'ENCADRANT';

/**
 * Seuls le gaz et le moyen de désaturation varient d'un plongeur à l'autre :
 * le profil de plongée est celui de la palanquée. eleveId/utilisateurId sont
 * facultatifs : ils ne servent qu'à pré-remplir aptitude/qualificationPreparee
 * depuis le dossier d'un membre du club (voir PlongeurConnuVue) ; la fiche
 * garde ensuite ces valeurs comme un instantané éditable, pas une liaison vive.
 */
export interface PlongeurVue {
  eleveId: number | null;
  utilisateurId: number | null;
  nom: string;
  prenom: string;
  aptitude: string | null;
  /** Prérogative accordée par le DP pour cette sortie précise, distincte de `aptitude` (le niveau détenu). */
  aptitudeDonneeParDp: string | null;
  qualificationPreparee: string | null;
  fonction: FonctionPalanquee;
  gaz: string | null;
  /** ppO2 maximale retenue avec un mélange autre que l'air, de 1,4 à 1,6 bar ; null : 1,4. */
  ppo2Max: number | null;
  moyenDesaturation: string | null;
  observations: string | null;
}

/**
 * Un élève ou un encadrant du club, pour le sélecteur d'un membre de
 * palanquée : aptitude/qualificationPreparee viennent de son dossier
 * (dernier brevet délivré et cursus en cours pour un élève, niveau
 * d'encadrement pour un encadrant — jamais les deux à la fois).
 */
export interface PlongeurConnuVue {
  eleveId: number | null;
  utilisateurId: number | null;
  nom: string;
  prenom: string;
  /** Pré-remplissage d'un membre de palanquée ou de groupe. */
  aptitude: string | null;
  qualificationPreparee: string | null;
  /** Les mêmes informations séparées, pour l'affichage : brevet de plongeur, */
  niveau: string | null;
  /** formation en cours, */
  niveauPreparation: string | null;
  /** et niveau d'encadrement (encadrant, ou élève qui a aussi un compte d'encadrant). */
  niveauEncadrement: string | null;
}

/**
 * Une palanquée : profil prévu (saisi à l'établissement de la fiche) et
 * profil réalisé (complété séparément, au retour de plongée — voir
 * ApiService.enregistrerProfilRealise).
 */
export interface PalanqueeVue {
  numero: number;
  profondeurPrevue: number | null;
  dureePrevue: number | null;
  profondeurRealisee: number | null;
  dureeRealisee: number | null;
  paliers: string | null;
  heureImmersion: string | null;
  heureSortie: string | null;
  membres: PlongeurVue[];
}

/**
 * Fiche de sécurité d'une séance (A322-72). dp/dpId sont null tant qu'aucune
 * fiche n'a été enregistrée : le backend renvoie alors une fiche "vide"
 * plutôt qu'une 404, pour amorcer directement le formulaire de création.
 */
export interface FicheSecuriteVue {
  id: number | null;
  dpId: number | null;
  dp: string | null;
  meteo: string | null;
  etatMer: string | null;
  visibilite: string | null;
  courant: string | null;
  maree: string | null;
  temperatureEau: string | null;
  securiteSurface: string | null;
  planSecours: string | null;
  observations: string | null;
  palanquees: PalanqueeVue[];
  /** Séances du même jour liées à celle-ci (deux bateaux…), qui se partagent les plongeurs d'un groupe. */
  seancesLiees: SeanceLieeVue[];
  /** La sortie (séjour) dont fait partie la séance : ses fiches s'impriment toutes d'un coup. */
  sortie?: { id: number; nom: string } | null;
  /** Signature du DP ; absente tant que la fiche n'est pas signée (et d'une fiche gardée hors ligne avant son ajout). */
  signature?: SignatureFicheVue | null;
}

/**
 * Signée, la fiche ne se modifie plus. `integre` : faux si son contenu a
 * changé depuis la signature (empreinte scellée recalculée par le serveur).
 */
export interface SignatureFicheVue {
  signataireId: number;
  signataire: string;
  signeeLe: string;
  integre: boolean;
}

/**
 * Critères de la proposition automatique des palanquées (milieu naturel) ;
 * `ensemble` et `separes` : paires d'indices dans `plongeurs`.
 */
export interface DemandePropositionPalanquees {
  profondeur: number;
  type: 'EXPLORATION' | 'ENSEIGNEMENT';
  maxPlongeurs: number;
  autonomesEnsemble: boolean;
  regrouperParNiveau: boolean;
  plongeurs: {
    eleveId: number | null; utilisateurId: number | null; nom: string; prenom: string;
    aptitude: string | null; qualificationPreparee: string | null; encadrant: boolean;
  }[];
  ensemble: [number, number][];
  separes: [number, number][];
}

/** Une proposition : rien n'est enregistré, les palanquées remplacent celles du formulaire. */
export interface PropositionPalanqueesVue {
  palanquees: PalanqueeVue[];
  nonPlaces: { nom: string; prenom: string; raison: string }[];
  encadrantsLibres: string[];
  avertissements: string[];
}

/** Un plongeur déjà placé sur la fiche d'une séance liée. */
export interface PlongeurPlaceVue {
  eleveId: number | null;
  utilisateurId: number | null;
  nom: string;
  prenom: string;
  palanquee: number;
}

/**
 * Dupliquer une séance depuis sa fiche de sécurité : `ordre` null = n° de
 * plongée suivant du jour ; `infoOrigine` null = info de la séance inchangée ;
 * `palanquees` : numéros des palanquées déplacées vers la nouvelle séance.
 */
export interface DemandeDuplicationSeance {
  dpId: number;
  ordre: number | null;
  info: string | null;
  infoOrigine: string | null;
  palanquees: number[];
}

export interface SeanceDupliqueeVue {
  seanceId: number;
  ordre: number;
}

export interface SeanceLieeVue {
  seanceId: number;
  date: string;
  ordre: number | null;
  lieu: string | null;
  site: string | null;
  ficheEtablie: boolean;
  plongeursPlaces: PlongeurPlaceVue[];
}

/** Un plongeur au sein d'un GroupePlongeursVue : même logique d'instantané éditable que PlongeurConnuVue. */
export interface MembreGroupeVue {
  /** Gardé à l'enregistrement : le plongeur garde son lien aux participants d'un séjour. Vide pour un nouveau. */
  id?: number | null;
  eleveId: number | null;
  utilisateurId: number | null;
  nom: string;
  prenom: string;
  /** Niveau de plongeur (N2, PE40…). */
  aptitude: string | null;
  /** Niveau d'encadrement (E1, MF1…), distinct du niveau de plongeur (V90). */
  niveauEncadrement?: string | null;
  /** Niveau préparé. */
  qualificationPreparee: string | null;
  /** Pour l'envoi des paramètres en fin de séjour ; vide, `emailDossier` sert à la place. */
  email?: string | null;
  /** E-mail du dossier de l'élève ou de l'encadrant (lecture seule). */
  emailDossier?: string | null;
}

/** Bilan de l'envoi par e-mail des paramètres d'un séjour aux plongeurs d'un groupe. */
export interface BilanEnvoiParametres {
  envoyes: { nom: string; email: string; nombrePlongees: number }[];
  sansEmail: string[];
  sansPlongee: string[];
  echecs: string[];
}

/**
 * Groupe nommé et réutilisable de plongeurs (typiquement composé pour un
 * séjour), glissé-déposé ensuite dans les palanquées de plusieurs fiches de
 * sécurité successives — voir fiche-securite.component.ts.
 */
/** Le créateur d'un groupe de plongeurs et les organisateurs qu'il a désignés (V81). */
export interface OrganisateurGroupeVue {
  id: number;
  nomComplet: string;
  createur: boolean;
}

export interface GroupePlongeursVue {
  id: number;
  nom: string;
  saisonId: number;
  membres: MembreGroupeVue[];
  /** Le créateur d'abord ; vide pour un groupe d'avant V81 (un administrateur en désigne). */
  organisateurs: OrganisateurGroupeVue[];
  /** Peut modifier ou supprimer : le créateur et les organisateurs qu'il a désignés. */
  gere: boolean;
  /** Choisit les organisateurs : le créateur, ou un administrateur. */
  peutDesigner: boolean;
}

export type StatutPresence = 'PRESENT' | 'ABSENT' | 'EXCUSE';
export type Atelier = 'NAGE' | 'BLOC' | 'THEORIE' | 'PLONGEE';

/** Une ligne de la feuille de présence ; statut null : rien de saisi pour cette séance. */
export interface LignePresence {
  cursusId: number;
  eleveId: number;
  eleve: string;
  niveau: 'N1' | 'N2' | 'N3';
  /** Version du MFT figée sur le cursus ; absente d'une feuille embarquée hors ligne avant son ajout. */
  referentielId?: number;
  statut: StatutPresence | null;
  atelier: Atelier | null;
  /**
   * Théorie faite pendant la séance : seule (atelier THEORIE) ou en plus de la
   * nage ou du bloc ; absent d'une feuille embarquée hors ligne avant son ajout.
   */
  theorie?: boolean;
  aPhoto: boolean;
  autorisationImage: boolean;
  /**
   * Notes reçues sur cette séance (entraînement compris) ; absent d'une
   * feuille embarquée hors ligne avant son ajout : on ne dit alors rien.
   */
  evaluations?: number;
}

export interface FeuillePresence {
  seance: SeanceVue;
  eleves: LignePresence[];
}

/**
 * Notation groupée des présents d'une séance : le serveur ne fait jamais
 * reculer un élève (acquis reste acquis, en cours reste en cours, non abordé
 * passe en cours) et ajoute le commentaire, obligatoire, de chaque critère.
 */
export interface DemandeNotationGroupee {
  cursusIds: number[];
  /** `exerciceId` : exercice de la base travaillé, facultatif. */
  criteres: { critereId: number; commentaire: string; exerciceId?: number | null }[];
}

export interface BilanNotationGroupee {
  eleves: number;
  passesEnCours: number;
  commentairesAjoutes: number;
}

// ----------------------------------------------------------------
//  Progressions types : l'année d'un niveau découpée en périodes (mois).
// ----------------------------------------------------------------

export interface BlocResume {
  id: number;
  ordre: number;
  intitule: string;
}

export interface PeriodeProgressionVue {
  id: number;
  rang: number;
  intitule: string;
  /**
   * 1 = janvier ... 12 = décembre ; une période peut enjamber le changement d'année.
   * Null dans une progression découpée par plongées.
   */
  moisDebut: number | null;
  moisFin: number | null;
  /** Numéros de plongée de l'élève (1 = sa première en milieu naturel) ; null si découpée par mois. */
  plongeeDebut?: number | null;
  plongeeFin?: number | null;
  milieu: 'ARTIFICIEL' | 'NATUREL' | null;
  note: string | null;
  blocs: BlocResume[];
  /** Exercices de la base prévus dans la période, rangés par compétence. Absent d'une copie gardée avant. */
  exercices?: ExerciceResume[];
}

export interface ExerciceResume {
  id: number;
  blocId: number;
  numero: string;
  intitule: string;
  phase: PhaseExercice;
  actif: boolean;
  /** Exercice de maîtrise à acquérir pour valider la compétence. Absent d'une copie gardée avant. */
  obligatoire?: boolean;
}

/** Exercice obligatoire que la progression ne prévoit pas, ou (N2/N3) seulement hors milieu naturel. */
export interface ObligatoireManquantVue {
  exercice: ExerciceResume;
  raison: string;
}

export interface ProgressionResume {
  id: number;
  nom: string;
  referentielId: number;
  niveau: 'N1' | 'N2' | 'N3';
  versionMft: string;
  decoupage?: DecoupageProgression;
  nombrePeriodes: number;
}

/**
 * MOIS : périodes de la saison (club associatif) ; PLONGEES : étapes lues au
 * numéro de plongée en milieu naturel de l'élève (centre de plongée en mer).
 */
export type DecoupageProgression = 'MOIS' | 'PLONGEES';

export interface ProgressionVue {
  id: number;
  nom: string;
  description: string | null;
  referentielId: number;
  niveau: 'N1' | 'N2' | 'N3';
  versionMft: string;
  /** Absent d'une copie gardée avant son arrivée : MOIS. */
  decoupage?: DecoupageProgression;
  periodes: PeriodeProgressionVue[];
  /** Exercices obligatoires pour valider une compétence que la progression ne mène pas à faire. */
  obligatoiresManquants?: ObligatoireManquantVue[];
}

/** id null : nouvelle période. L'ordre de la liste donne le rang. Mois ou plongées selon le découpage. */
export interface DemandePeriodeProgression {
  id: number | null;
  intitule: string;
  moisDebut: number | null;
  moisFin: number | null;
  plongeeDebut: number | null;
  plongeeFin: number | null;
  milieu: 'ARTIFICIEL' | 'NATUREL' | null;
  note: string | null;
  blocIds: number[];
  /** Exercices de la base prévus dans la période. */
  exerciceIds: number[];
}

/** Ce qu'a installé le modèle « centre de plongée en mer ». */
export interface ResultatModeleCentreMer {
  progressions: number;
  exercicesMer: number;
  exercicesDesactives: number;
}

/** referentielId et decoupage ne sont lus qu'à la création. */
export interface DemandeProgression {
  referentielId: number | null;
  nom: string;
  description: string | null;
  decoupage: DecoupageProgression;
  periodes: DemandePeriodeProgression[];
}

// ----------------------------------------------------------------
//  Planning du bassin : espaces (lignes d'eau, fosse) et groupes
//  d'entraînement de la saison.
// ----------------------------------------------------------------

export interface EspaceBassinVue {
  id: number;
  nom: string;
  type: 'LIGNE' | 'FOSSE';
  ordre: number;
  profondeurMax: number | null;
  /** Plongeurs admis en même temps, encadrants compris. */
  capacite: number | null;
  actif: boolean;
}

export type DemandeEspaceBassin = Omit<EspaceBassinVue, 'id'>;

export interface GroupeEntrainementVue {
  id: number;
  saisonId: number;
  nom: string;
  ordre: number;
  niveauPrepare: 'N1' | 'N2' | 'N3' | null;
  /** Lignes attitrées, dans l'ordre du bassin ; un groupe nombreux peut en occuper plusieurs. */
  espaceAttitreIds: number[];
  /** « Ligne 5 + Ligne 6 » ; null sans ligne attitrée. */
  espacesAttitres: string | null;
  /** Référents d'abord : un référent est aussi un encadrant attitré. */
  encadrants: { id: number; nomComplet: string; niveauEncadrement: string | null; referent: boolean }[];
  eleves: { id: number; nom: string; prenom: string }[];
}

export interface DemandeGroupeEntrainement {
  saisonId: number;
  nom: string;
  niveauPrepare: 'N1' | 'N2' | 'N3' | null;
  espaceAttitreIds: number[];
  /** Encadrants attitrés qui ne sont pas référents. */
  encadrantIds: number[];
  referentIds: number[];
}

/** Un élève de la saison vu depuis l'écran de rangement. */
export interface EleveSaisonGroupeVue {
  eleveId: number;
  nom: string;
  prenom: string;
  niveauxEnCours: string[];
  /** Adhérent sans formation cette saison. */
  adhesionSeule: boolean;
  groupeId: number | null;
  groupeSuggereId: number | null;
}

/** Place d'un groupe un soir donné (ATTITREE : sa ligne attitrée, rien d'enregistré). */
export interface CasePlanningVue {
  groupeId: number;
  type: 'ATTITREE' | 'ESPACE' | 'ACTIVITE' | 'ABSENT' | 'AUCUN';
  espaceId: number | null;
  espace: string | null;
  espaceType: 'LIGNE' | 'FOSSE' | null;
  /**
   * Tous les espaces occupés ce soir-là (plusieurs pour un groupe attitré à
   * plusieurs lignes) ; espaceId, espace et espaceType décrivent le premier.
   * Peut manquer dans un planning mis en cache avant cette évolution.
   */
  espaces?: { id: number; nom: string; type: 'LIGNE' | 'FOSSE' }[];
  profondeurLimitee: number | null;
  activite: string | null;
  /** En clair : « Ligne 3 », « Ligne 5 + Ligne 6 », « Fosse (limitée à 6 m) », « Baptêmes », « Absent ». */
  libelle: string;
  /**
   * Encadrants du groupe ce soir-là : les attitrés, moins ceux mis dans un
   * autre groupe, plus ceux qu'on y a mis. Peut manquer dans un planning mis
   * en cache avant cette évolution (on retombe alors sur les attitrés).
   */
  encadrants?: EncadrantCasePlanningVue[];
}

/** Un encadrant d'un groupe un soir donné. */
export interface EncadrantCasePlanningVue extends EncadrantPlanningVue {
  /** Pas encadrant attitré du groupe : l'admin l'y a mis pour cette soirée seulement. */
  affecteCeSoir: boolean;
}

/** Un encadrant mis un soir dans un autre groupe que ses groupes attitrés. */
export interface ChangementEncadrantVue {
  utilisateurId: number;
  nomComplet: string;
  groupeId: number;
  groupe: string;
}

/** Un encadrant tel que le planning l'affiche. */
export interface EncadrantPlanningVue {
  id: number;
  nomComplet: string;
  niveauEncadrement: string | null;
  /** Référent du groupe ; toujours faux dans les présences d'une soirée. */
  referent: boolean;
}

export interface SoireePlanningVue {
  date: string;
  dpFosseId: number | null;
  dpFosse: string | null;
  dpPiscineId: number | null;
  dpPiscine: string | null;
  note: string | null;
  /** Réponses des encadrants ; qui n'est dans aucune des deux listes n'a pas répondu. */
  presents: EncadrantPlanningVue[];
  absents: EncadrantPlanningVue[];
  cases: CasePlanningVue[];
  avertissements: string[];
  /** Encadrants mis ce soir-là dans un autre groupe ; peut manquer dans un planning mis en cache avant. */
  changementsEncadrants?: ChangementEncadrantVue[];
}

export interface GroupePlanningVue {
  id: number;
  nom: string;
  niveauPrepare: string | null;
  espaceAttitreIds: number[];
  /** « Ligne 5 + Ligne 6 » ; null sans ligne attitrée. */
  espacesAttitres: string | null;
  nombreEleves: number;
  /** Élèves et encadrants attitrés : ce que le groupe pèse dans la fosse. */
  effectif: number;
  encadrants: EncadrantPlanningVue[];
}

export type ReponseDisponibilite = 'PRESENT' | 'ABSENT';

export interface PlanningVue {
  saisonId: number;
  saison: string;
  groupes: GroupePlanningVue[];
  espaces: { id: number; nom: string; type: 'LIGNE' | 'FOSSE'; profondeurMax: number | null; capacite: number | null }[];
  soirees: SoireePlanningVue[];
  /** Groupes dont l'utilisateur connecté est encadrant attitré. */
  mesGroupeIds: number[];
  /** L'utilisateur connecté, pour retrouver ses réponses dans les soirées. */
  utilisateurId: number;
}

export interface DemandeCasePlanning {
  type: 'ATTITREE' | 'ESPACE' | 'ACTIVITE' | 'ABSENT';
  espaceId?: number | null;
  /** Une ou plusieurs lignes d'eau (la fosse se donne seule, par espaceId). */
  espaceIds?: number[];
  profondeurLimitee?: number | null;
  activite?: string | null;
}

// ----------------------------------------------------------------
//  Matériel du club et prêts : domaine du directeur technique.
//  Échéances et alertes calculées par le serveur (EcheancesEquipement).
// ----------------------------------------------------------------

export type TypeEquipement = 'BLOC' | 'DETENDEUR' | 'GILET' | 'COMBINAISON';

export const TYPES_EQUIPEMENT: { valeur: TypeEquipement; libelle: string; pluriel: string }[] = [
  { valeur: 'BLOC', libelle: 'Bloc', pluriel: 'Blocs' },
  { valeur: 'DETENDEUR', libelle: 'Détendeur', pluriel: 'Détendeurs' },
  { valeur: 'GILET', libelle: 'Gilet stabilisateur', pluriel: 'Gilets' },
  { valeur: 'COMBINAISON', libelle: 'Combinaison', pluriel: 'Combinaisons' }
];

/**
 * A_REGULARISER : une alerte bloque le prêt (TIV dépassée, contrôle non conforme...).
 * A_REPARER : un problème signalé pendant une séance, pas encore déclaré réparé.
 */
export type StatutEquipement = 'DISPONIBLE' | 'PRETE' | 'A_REGULARISER' | 'HORS_SERVICE' | 'REBUTE' | 'A_REPARER';

export const LIBELLES_STATUT_EQUIPEMENT: Record<StatutEquipement, string> = {
  DISPONIBLE: 'Disponible',
  PRETE: 'Prêté',
  A_REGULARISER: 'À régulariser',
  HORS_SERVICE: 'Hors service',
  REBUTE: 'Au rebut',
  A_REPARER: 'À réparer'
};

/** Un problème constaté sur un matériel pendant une séance, pas encore déclaré réparé. */
export interface SignalementMaterielVue {
  id: number;
  equipementId: number;
  type: TypeEquipement;
  designation: string;
  date: string;
  description: string;
  signalePar: string | null;
  signaleLe: string;
}

/** Ce qu'un moniteur voit d'un matériel qu'il scanne : ce qu'il est, et ses problèmes en cours. */
export interface ResumeEquipementVue {
  id: number;
  type: TypeEquipement;
  typeLibelle: string;
  designation: string;
  rebute: boolean;
  signalements: SignalementMaterielVue[];
}

export interface AlerteEquipement {
  gravite: 'BLOQUANT' | 'AVERTISSEMENT';
  message: string;
}

/** Champs saisis de la fiche de gestion (Code du sport, annexe III-27). */
export interface ChampsEquipement {
  reference: string;
  ancienneReference: string | null;
  /** Null = le club. */
  proprietaire: string | null;
  constructeur: string | null;
  marque: string | null;
  modele: string | null;
  numeroSerie: string | null;
  taille: string | null;
  dateFabrication: string | null;
  dateAchat: string | null;
  dateMiseEnService: string | null;
  dateRebutPrevue: string | null;
  notice: string | null;
  consignesEntretien: string | null;
  periodiciteRevisionMois: number | null;
  volumeLitres: number | null;
  pressionServiceBar: number | null;
  pressionEpreuveBar: number | null;
  matiere: 'ACIER' | 'ALUMINIUM' | null;
  robinetterie: string | null;
  numeroRobinet: string | null;
  datePremiereEpreuve: string | null;
  nitrox: boolean;
  regimeTiv: boolean;
  composition: string | null;
  epaisseurMm: number | null;
  horsService: boolean;
  remarques: string | null;
}

export interface EquipementVue extends ChampsEquipement {
  id: number;
  type: TypeEquipement;
  typeLibelle: string;
  dateRebut: string | null;
  motifRebut: string | null;
  statut: StatutEquipement;
  derniereInspection: string | null;
  prochaineInspection: string | null;
  derniereRequalification: string | null;
  prochaineRequalification: string | null;
  derniereRevision: string | null;
  prochaineRevision: string | null;
  alertes: AlerteEquipement[];
  pretEnCours: { id: number; emprunteur: string; dateRetourPrevue: string | null } | null;
}

/** Les trois dernières dates ne servent qu'à la création : reprise de l'historique au journal. */
export interface DemandeEquipement extends ChampsEquipement {
  type: TypeEquipement;
  derniereInspectionVisuelle?: string | null;
  derniereRequalification?: string | null;
  derniereRevision?: string | null;
}

/** Compte rendu de la reprise du classeur Excel du matériel. */
export interface RapportImportMateriel {
  blocs: number;
  gilets: number;
  interventions: number;
  auRebut: number;
  dejaPresents: string[];
  remarques: string[];
}

/** Une étiquette à coller sur le matériel : son QR code ouvre la fiche. */
export interface EtiquetteMateriel {
  equipementId: number;
  typeLibelle: string;
  reference: string;
  ancienneReference: string | null;
  adresse: string;
  /** Lignes du QR code, « 1 » = carré noir, sans marge autour. */
  modules: string[];
}

export type TypeIntervention ='INSPECTION_VISUELLE' | 'REQUALIFICATION' | 'REVISION' | 'REPARATION'
  | 'REMPLACEMENT_PIECE' | 'CONTROLE' | 'DESINFECTION' | 'INCIDENT' | 'SIGNALEMENT';

export const TYPES_INTERVENTION: { valeur: TypeIntervention; libelle: string; blocSeulement?: boolean }[] = [
  { valeur: 'INSPECTION_VISUELLE', libelle: 'Inspection visuelle (TIV)', blocSeulement: true },
  { valeur: 'REQUALIFICATION', libelle: 'Requalification (épreuve hydraulique)', blocSeulement: true },
  { valeur: 'REVISION', libelle: 'Révision' },
  { valeur: 'REPARATION', libelle: 'Réparation' },
  { valeur: 'REMPLACEMENT_PIECE', libelle: "Remplacement d'une pièce" },
  { valeur: 'CONTROLE', libelle: 'Contrôle' },
  { valeur: 'DESINFECTION', libelle: 'Désinfection' },
  { valeur: 'INCIDENT', libelle: 'Incident' }
];

export interface InterventionVue {
  id: number;
  type: TypeIntervention;
  typeLibelle: string;
  dateIntervention: string;
  intervenant: string | null;
  resultat: 'CONFORME' | 'NON_CONFORME' | null;
  description: string | null;
  pretId: number | null;
  saisiPar: string | null;
  saisiLe: string;
  /** La fiche d'inspection TIV détaillée, quand la ligne en a une. */
  inspectionTivId: number | null;
}

export interface DemandeIntervention {
  type: TypeIntervention;
  dateIntervention: string;
  intervenant: string | null;
  resultat: 'CONFORME' | 'NON_CONFORME' | null;
  description: string | null;
}

export interface PretVue {
  id: number;
  emprunteurType: 'ELEVE' | 'ENCADRANT' | null;
  emprunteurId: number | null;
  emprunteur: string;
  sortieId: number | null;
  sortieNom: string | null;
  sortieLieu: string | null;
  sortieDebut: string | null;
  sortieFin: string | null;
  nombrePlongees: number;
  motif: string | null;
  datePret: string;
  dateRetourPrevue: string | null;
  dateRetour: string | null;
  enRetard: boolean;
  pretePar: string | null;
  recuPar: string | null;
  remarques: string | null;
  equipements: { id: number; type: TypeEquipement; typeLibelle: string; reference: string;
    ancienneReference: string | null; description: string }[];
  photosAvant: number;
  photosApres: number;
  /** Détendeur déclaré depuis un séjour par son emprunteur : sa désinfection s'atteste au retour. */
  desinfectionAuRetour: boolean;
}

export type MomentPhotoPret = 'AVANT' | 'APRES';

/** Photo de l'état du matériel à la remise ou au retour ; le contenu se lit à part. */
export interface PhotoPretVue {
  id: number;
  moment: MomentPhotoPret;
  /** Null : la photo montre tout le lot. */
  equipementId: number | null;
  equipementReference: string | null;
  equipementAncienneReference: string | null;
  legende: string | null;
  priseLe: string;
  prisePar: string | null;
}

export interface FicheEquipementVue {
  equipement: EquipementVue;
  journal: InterventionVue[];
  prets: PretVue[];
}

export type MotifInspectionTiv = 'PERIODIQUE' | 'AVANT_REQUALIFICATION' | 'APRES_INCIDENT' | 'AUTRE';
export type DecisionInspectionTiv = 'FAVORABLE' | 'DEFAVORABLE' | 'REBUT';

export const MOTIFS_INSPECTION_TIV: { valeur: MotifInspectionTiv; libelle: string }[] = [
  { valeur: 'PERIODIQUE', libelle: 'Inspection périodique (annuelle)' },
  { valeur: 'AVANT_REQUALIFICATION', libelle: 'Visite avant requalification' },
  { valeur: 'APRES_INCIDENT', libelle: 'Après un incident (choc, chute, eau, vidage complet)' },
  { valeur: 'AUTRE', libelle: 'Autre' }
];

export const DECISIONS_INSPECTION_TIV: { valeur: DecisionInspectionTiv; libelle: string }[] = [
  { valeur: 'FAVORABLE', libelle: 'Favorable au maintien en service' },
  { valeur: 'DEFAVORABLE', libelle: 'Défavorable au maintien en service' },
  { valeur: 'REBUT', libelle: 'Bouteille rebutée' }
];

/** Une question de la fiche d'inspection ; la liste vient du serveur. */
export interface PointInspectionTivVue {
  code: string;
  libelle: string;
  /** La réponse d'une bouteille sans défaut. */
  reponseNormale: boolean;
  /** La décision proposée en cas de défaut (colonne « Décision » de la fiche). */
  actionProposee: string;
  interditAvisFavorable: boolean;
}

export interface ModeleInspectionTivVue {
  bloc: EquipementVue;
  sections: { code: string; libelle: string; points: PointInspectionTivVue[] }[];
  tivNom: string | null;
  tivNumero: string | null;
  filetageBouteille: string | null;
  filetageRobinet: string | null;
}

export interface DemandeConstatTiv {
  point: string;
  reponse: boolean;
  decision: string | null;
  precisions: string | null;
  realiseLe: string | null;
}

export interface DemandeInspectionTiv {
  dateInspection: string;
  motif: MotifInspectionTiv;
  tivNom: string;
  tivNumero: string;
  filetageBouteille: string | null;
  filetageRobinet: string | null;
  marquageRequalification: string | null;
  decision: DecisionInspectionTiv;
  observations: string | null;
  constats: DemandeConstatTiv[];
}

/** Le compte rendu d'inspection, tel qu'émis. */
export interface InspectionTivVue {
  id: number;
  /** Identification unique du compte rendu (« TIV-2026-0042 »). */
  numero: string;
  /** La structure émettrice. */
  club: string;
  bloc: EquipementVue;
  dateInspection: string;
  motif: MotifInspectionTiv;
  motifLibelle: string;
  tivNom: string;
  tivNumero: string;
  proprietaire: string | null;
  filetageBouteille: string | null;
  filetageRobinet: string | null;
  marquageRequalification: string | null;
  decision: DecisionInspectionTiv;
  decisionLibelle: string;
  observations: string | null;
  prochaineInspection: string | null;
  prochaineRequalification: string | null;
  saisiPar: string | null;
  saisiLe: string;
  sections: {
    code: string;
    libelle: string;
    constats: {
      point: string; libelle: string; reponse: boolean; defaut: boolean;
      decision: string | null; precisions: string | null; realiseLe: string | null;
    }[];
  }[];
}

export interface EmprunteurVue {
  type: 'ELEVE' | 'ENCADRANT';
  id: number;
  nomComplet: string;
  /** Niveau d'encadrement (encadrant) ou dernier niveau obtenu (élève). */
  precision: string | null;
}

// ----------------------------------------------------------------
//  Sorties : nom, lieu, dates et séances choisies (admin ou directeur
//  technique). Une séance appartient au plus à une sortie.
// ----------------------------------------------------------------

export interface SeanceSortieVue {
  id: number;
  date: string;
  ordre: number | null;
  milieu: 'ARTIFICIEL' | 'NATUREL';
  lieu: string | null;
  site: string | null;
  commentaire: string | null;
}

export interface SortieVue {
  id: number;
  nom: string;
  lieu: string | null;
  dateDebut: string;
  dateFin: string;
  remarques: string | null;
  /** Deux séances d'une même plongée (deux bateaux) comptent pour une. */
  nombrePlongees: number;
  seances: SeanceSortieVue[];
}

/** Une séance des dates de la sortie : déjà choisie, ou prise par une autre sortie. */
export interface SeancePossibleVue {
  seance: SeanceSortieVue;
  choisie: boolean;
  autreSortie: string | null;
}

export interface DemandeSortie {
  nom: string;
  lieu: string | null;
  dateDebut: string;
  /** Absente : sortie d'une journée. */
  dateFin: string | null;
  remarques: string | null;
}

export interface DemandePret {
  eleveId: number | null;
  utilisateurId: number | null;
  sortieId: number | null;
  motif: string | null;
  datePret: string;
  dateRetourPrevue: string | null;
  equipementIds: number[];
  /** Obligatoire dès qu'un détendeur est prêté (Code du sport, art. A322-81). */
  detendeursDesinfectes: boolean;
  remarques: string | null;
}

export interface DemandeRetour {
  dateRetour: string;
  equipements: { equipementId: number; incident: string | null; horsService: boolean }[];
  remarques: string | null;
  detendeursDesinfectes?: boolean;
}

/** Synthèse des notations d'une séance : dernière note d'un élève sur un critère ce jour-là. */
export interface NoteSyntheseVue {
  cursusId: number;
  eleve: string;
  critereId: number;
  bloc: string;
  savoirFaire: string;
  /** État du critère qui découle de la note. */
  statut: Statut;
  statutExercice: Statut | null;
  /** État montré par la synthèse : celui de l'exercice noté s'il y en a un, sinon celui du critère. */
  statutAffiche: Statut;
  exercice: ExerciceNoteVue | null;
  parQui: string;
  saisiPar: string | null;
  entrainement: boolean;
  /** Tous les commentaires laissés sur ce critère pendant la séance. */
  commentaires: string[];
}

export interface CritereSyntheseVue {
  critereId: number;
  bloc: string;
  regroupement: string | null;
  savoirFaire: string;
  acquis: number;
  enCours: number;
  nonAcquis: number;
  nonAborde: number;
  notes: NoteSyntheseVue[];
}

/** Un élève présent ; `notes` vide : pas encore évalué sur la séance. */
export interface EleveSyntheseVue {
  cursusId: number;
  eleveId: number;
  eleve: string;
  /** Photo consultable (droit à l'image accordé). */
  aPhoto: boolean;
  /** Ce qu'il a fait à la séance (NAGE, BLOC, THEORIE, PLONGEE) ; null si non précisé. */
  atelier: string | null;
  /** Encadrants qui l'ont noté sur la séance, dans l'ordre de leur première note. */
  notePar: string[];
  notes: NoteSyntheseVue[];
}

export interface SyntheseSeanceVue {
  seanceId: number;
  date: string;
  lieu: string | null;
  milieu: string;
  /** Niveaux des élèves présents ; `niveau` : celui de la synthèse (null : aucun présent). */
  niveaux: string[];
  niveau: string | null;
  presents: number;
  presentsNotes: number;
  notes: number;
  criteres: CritereSyntheseVue[];
  eleves: EleveSyntheseVue[];
}

/** Ce qu'un groupe a travaillé pendant une séance, d'après les notes (`groupeId` null : sans groupe). */
export interface TravailGroupeVue {
  groupeId: number | null;
  nom: string;
  elevesNotes: number;
  /** Exercices notés (de la base ou libres), avec le nombre d'élèves notés dessus. */
  exercices: { exercice: ExerciceNoteVue; eleves: number }[];
  /** Critères notés sans exercice (notation groupée, par exemple). */
  criteres: { critereId: number; bloc: string; savoirFaire: string; eleves: number }[];
}

export interface TravailSeanceVue {
  seanceId: number;
  groupes: TravailGroupeVue[];
}

/** État d'une compétence : NT non travaillée, ECA en cours d'acquisition, A acquise (validée). */
export type EtatCompetence = 'NT' | 'ECA' | 'A';

/** Une compétence d'un élève dans la synthèse de son groupe, reprise de sa grille. */
export interface CaseCompetenceVue {
  blocId: number;
  etat: EtatCompetence;
  dateValidation: string | null;
}

export interface EleveCompetencesVue {
  cursusId: number;
  eleveId: number;
  eleve: string;
  /** Photo consultable (droit à l'image accordé). */
  aPhoto: boolean;
  statutCursus: string;
  /** Compétences acquises (validées). */
  acquises: number;
  cases: CaseCompetenceVue[];
}

/** Une colonne : la compétence, et combien d'élèves du groupe en sont à chaque état. */
export interface CompetenceGroupeVue {
  blocId: number;
  intitule: string;
  regroupement: string | null;
  acquises: number;
  enCours: number;
  nonTravaillees: number;
}

/** Les élèves du groupe qui suivent une même version du MFT. */
export interface FormationGroupeVue {
  niveau: string;
  versionMft: string;
  competences: CompetenceGroupeVue[];
  eleves: EleveCompetencesVue[];
}

export interface SyntheseGroupeVue {
  groupeId: number;
  groupe: string;
  saison: string;
  formations: FormationGroupeVue[];
  /** Élèves du groupe sans formation sur la saison. */
  sansFormation: string[];
}

/** Rôle d'un moniteur dans une palanquée de séance au bassin. */
export type RolePalanqueeSeance = 'RESPONSABLE' | 'SECOND' | 'STAGIAIRE';

/** Un encadrant qui a répondu présent à la soirée ; `groupeIds` : ses groupes ce soir-là. */
export interface EncadrantPresentVue {
  utilisateurId: number;
  prenom: string;
  nom: string;
  niveauEncadrement: string | null;
  groupeIds: number[];
}

/** Un élève annoncé présent à la séance ; `groupeId` null s'il n'est rangé dans aucun groupe. */
export interface ElevePresentVue {
  eleveId: number;
  prenom: string;
  nom: string;
  niveau: string;
  groupeId: number | null;
}

/** `present` faux : s'est désisté depuis qu'il a été placé. */
export interface EncadrantPalanqueeVue {
  utilisateurId: number;
  prenom: string;
  nom: string;
  niveauEncadrement: string | null;
  role: RolePalanqueeSeance;
  libelleRole: string;
  present: boolean;
}

export interface ElevePalanqueeVue {
  eleveId: number;
  prenom: string;
  nom: string;
  niveau: string | null;
  present: boolean;
}

export interface PalanqueeSeanceVue {
  numero: number;
  encadrants: EncadrantPalanqueeVue[];
  eleves: ElevePalanqueeVue[];
  /** Exercices du programme que cette palanquée ne fera pas. */
  exercicesExclus: number[];
}

export interface ExercicePalanqueeVue {
  id: number;
  intitule: string;
  dureeMinutes: number | null;
  /** Exercice du programme commun à toute la séance. */
  commun: boolean;
}

export interface GroupePalanqueesVue {
  id: number;
  nom: string;
  niveauPrepare: string | null;
  modifiable: boolean;
  mien: boolean;
  palanquees: PalanqueeSeanceVue[];
  exercices: ExercicePalanqueeVue[];
  envoyeesLe: string | null;
  modifieesDepuisEnvoi: boolean;
}

export interface PalanqueesSeanceVue {
  seanceId: number;
  date: string;
  lieu: string | null;
  groupes: GroupePalanqueesVue[];
  encadrantsPresents: EncadrantPresentVue[];
  elevesPresents: ElevePresentVue[];
}

export interface DemandePalanqueeSeance {
  encadrants: { utilisateurId: number; role: RolePalanqueeSeance }[];
  eleveIds: number[];
  exercicesExclus: number[];
}

export interface BilanEnvoiPalanquees {
  envoyes: string[];
  sansEmail: string[];
  echecs: string[];
  /** Placés mais plus présents (désistés, compte fermé) : rien ne leur est envoyé. */
  nonPresents: string[];
}
