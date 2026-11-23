package fr.club.plongee.evaluation.domain;

/**
 * Les états du classeur du club : NT non travaillé ({@link #NON_ABORDE}, rien
 * d'enregistré d'ordinaire), NA non acquis, ECA en cours d'acquisition, A acquis.
 */
public enum StatutAcquisition {
    NON_ABORDE,
    /** NA : travaillé, mais « ça ne va pas du tout ». */
    NON_ACQUIS,
    EN_COURS,
    ACQUIS
}
