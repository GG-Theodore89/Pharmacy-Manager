package com.pharmacie.ui.controller;

import com.pharmacie.model.StatutVente;
import com.pharmacie.model.Vente;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

final class AffichageVente {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm");

    private AffichageVente() {
    }

    static String date(LocalDateTime date) {
        return date == null ? "—" : DATE.format(date);
    }

    static String montant(BigDecimal montant) {
        return new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.FRANCE))
            .format(montant) + " DH";
    }

    static String statut(Vente vente) {
        return vente.getStatut() == StatutVente.ANNULEE ? "Annulée" : "Validée";
    }
}
