package com.pharmacie.transaction;

import com.pharmacie.dao.ApprovisionnementDao;
import com.pharmacie.dao.LotDao;

/**
 * Regroupe les accès aux données d'une réception multi-lots.
 * L'implémentation doit fournir aux deux DAO la même connexion JDBC.
 */
public interface ApprovisionnementUnitOfWork extends AutoCloseable {

    ApprovisionnementDao approvisionnementDao();

    LotDao lotDao();

    /**
     * Vérifie le fournisseur facultatif à l'aide du contrat FournisseurDao
     * (trouverParId), sur la connexion de cette unité de travail.
     */
    boolean fournisseurExiste(int fournisseurId);

    /** Valide ensemble l'en-tête et tous les lots enregistrés. */
    void commit();

    /** Annule ensemble les écritures de la réception en cas d'échec. */
    void rollback();

    /** Ferme les ressources et annule toute transaction non validée. */
    @Override
    void close();
}
