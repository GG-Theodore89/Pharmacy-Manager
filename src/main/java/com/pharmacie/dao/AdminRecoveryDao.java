package com.pharmacie.dao;

import com.pharmacie.model.AdminRecovery;

import java.sql.Connection;
import java.time.Instant;

public interface AdminRecoveryDao {

    AdminRecovery trouver();

    AdminRecovery trouver(Connection connection);

    void enregistrerOuRemplacer(AdminRecovery recovery, Connection connection);

    void marquerConfirme(Connection connection, Instant misAJourLe);

    void reinitialiserTentatives(Connection connection, Instant misAJourLe);

    void enregistrerEchecAtomique(Connection connection,
                                  int maxTentatives,
                                  Instant maintenant,
                                  Instant verrouilleJusquaSiAtteint);
}
