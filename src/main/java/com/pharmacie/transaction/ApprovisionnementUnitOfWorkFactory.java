package com.pharmacie.transaction;

/** Ouvre une unité de travail transactionnelle pour une réception. */
public interface ApprovisionnementUnitOfWorkFactory {

    /** Ouvre la connexion partagée et démarre la transaction. */
    ApprovisionnementUnitOfWork commencer();
}
