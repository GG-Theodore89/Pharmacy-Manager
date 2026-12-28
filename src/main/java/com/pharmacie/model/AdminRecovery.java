package com.pharmacie.model;

import java.time.Instant;
import java.util.Objects;

public class AdminRecovery {

    private final int id;
    private final int utilisateurId;
    private final String recoveryCodeHash;
    private final boolean confirme;
    private final int tentativesEchouees;
    private final Instant verrouilleJusqua;
    private final Instant misAJourLe;

    public AdminRecovery(int id,
                         int utilisateurId,
                         String recoveryCodeHash,
                         boolean confirme,
                         int tentativesEchouees,
                         Instant verrouilleJusqua,
                         Instant misAJourLe) {
        this.id = id;
        this.utilisateurId = utilisateurId;
        this.recoveryCodeHash = Objects.requireNonNull(
            recoveryCodeHash, "Le hash du code de récupération est obligatoire.");
        this.confirme = confirme;
        this.tentativesEchouees = tentativesEchouees;
        this.verrouilleJusqua = verrouilleJusqua;
        this.misAJourLe = Objects.requireNonNull(
            misAJourLe, "La date de mise à jour est obligatoire.");
    }

    public int getId() {
        return id;
    }

    public int getUtilisateurId() {
        return utilisateurId;
    }

    public String getRecoveryCodeHash() {
        return recoveryCodeHash;
    }

    public boolean isConfirme() {
        return confirme;
    }

    public int getTentativesEchouees() {
        return tentativesEchouees;
    }

    public Instant getVerrouilleJusqua() {
        return verrouilleJusqua;
    }

    public Instant getMisAJourLe() {
        return misAJourLe;
    }

    public boolean estVerrouille(Instant maintenant) {
        return verrouilleJusqua != null && verrouilleJusqua.isAfter(maintenant);
    }
}
