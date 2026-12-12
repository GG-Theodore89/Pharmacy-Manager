package com.pharmacie.exception;

import com.pharmacie.model.Vente;

/** La vente est enregistrée. Seul l'affichage du ticket a échoué. */
public final class VenteValideeSansTicketException extends PharmacieException {

    private final Vente vente;

    public VenteValideeSansTicketException(Vente vente, Throwable cause) {
        super("Vente n° " + vente.getId()
            + " validée. Le ticket est indisponible. Utilisez « Réafficher le ticket ».", cause);
        this.vente = vente;
    }

    public Vente getVente() {
        return vente;
    }
}
