package com.pharmacie.dao;

import com.pharmacie.model.Lot;
import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.exception.RegleMetierException;

public final class LotValidation {

    private LotValidation() {}

    public static void verifierNouveauLot(Lot lot) {

        if (lot == null)
            throw new DonneeInvalideException(
                "Le lot est obligatoire."
            );

        if (lot.getId() != 0)
            throw new DonneeInvalideException(
                "Un nouveau lot doit avoir un id egal a 0."
            );

        if (lot.getApprovisionnementId() <= 0
                || lot.getProduitId() <= 0)
            throw new DonneeInvalideException(
                "Les identifiants doivent etre positifs."
            );

        if (lot.getNumeroLot() == null
                || lot.getNumeroLot().isBlank())
            throw new DonneeInvalideException(
                "Le numero du lot est obligatoire."
            );

        if (lot.getDatePeremption() == null)
            throw new DonneeInvalideException(
                "La date de peremption est obligatoire."
            );

        if (lot.getQuantiteInitiale() <= 0
                || lot.getQuantiteDisponible()
                   != lot.getQuantiteInitiale())
            throw new DonneeInvalideException(
                "Quantites invalides pour un nouveau lot."
            );
    }

    public static RegleMetierException numeroDejaUtilise(Lot lot) {
        return new RegleMetierException(
            "Numero de lot deja utilise pour ce produit : "
            + lot.getNumeroLot()
        );
    }
}