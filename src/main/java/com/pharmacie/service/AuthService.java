package com.pharmacie.service;

import com.pharmacie.dto.NouvelUtilisateur;
import com.pharmacie.dto.ResultatSetupSecurite;
import com.pharmacie.model.AdminSetupState;
import com.pharmacie.model.Role;
import com.pharmacie.model.Utilisateur;

import java.util.List;

public interface AuthService {
    int LONGUEUR_MINIMALE_MOT_DE_PASSE = 8;
    int LONGUEUR_MOT_DE_PASSE_CONSEILLEE = 8;
    int MAX_TENTATIVES_RECUPERATION = 5;
    int DUREE_VERROUILLAGE_MINUTES = 15;

    Utilisateur authentifier(String username, String motDePasse);

    void deconnecter();

    AdminSetupState getEtatConfigurationAdmin();

    ResultatSetupSecurite initialiserSecuriteAdmin(String motDePasseActuel,
                                                   String nouveauMotDePasse,
                                                   String confirmationMotDePasse);

    ResultatSetupSecurite regenererCodeRecuperationEnAttente();

    Utilisateur confirmerCodeRecuperationAdmin();

    void verifierCodeRecuperationAdmin(String codeRecuperation);

    ResultatSetupSecurite reinitialiserMotDePasseAdminAvecCode(String codeRecuperation,
                                                               String nouveauMotDePasse,
                                                               String confirmationMotDePasse);

    Utilisateur creerUtilisateur(NouvelUtilisateur nouvelUtilisateur);

    Utilisateur changerUsernameAdmin(String nouveauUsername, String motDePasseActuel);

    Utilisateur changerMotDePasseAdmin(String motDePasseActuel,
                                       String nouveauMotDePasse,
                                       String confirmationMotDePasse);

    List<Utilisateur> listerUtilisateurs();

    void modifierRole(int utilisateurId, Role nouveauRole);

    void supprimerUtilisateur(int utilisateurId);
}
