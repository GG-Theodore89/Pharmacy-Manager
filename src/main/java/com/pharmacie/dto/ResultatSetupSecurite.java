package com.pharmacie.dto;

import com.pharmacie.model.AdminSetupState;
import com.pharmacie.model.Utilisateur;

public record ResultatSetupSecurite(
    Utilisateur administrateur,
    String codeRecuperationEnClair,
    AdminSetupState etatConfiguration
) {
}
