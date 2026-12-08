package com.pharmacie.service.impl;

import com.pharmacie.dao.FournisseurDao;
import com.pharmacie.dto.FournisseurForm;
import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.exception.EntiteIntrouvableException;
import com.pharmacie.model.Fournisseur;
import com.pharmacie.service.FournisseurService;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class FournisseurServiceImpl implements FournisseurService {

    private final FournisseurDao fournisseurDao;

    // Le DAO vient de l'exterieur : memoire pour les tests, JDBC en production.
    public FournisseurServiceImpl(FournisseurDao fournisseurDao) {
        this.fournisseurDao = fournisseurDao;
    }

    @Override
    public Fournisseur ajouter(FournisseurForm form) {
        String nom = nomValide(form);
        if (fournisseurDao.trouverParNom(nom).isPresent()) {
            throw new DonneeInvalideException("Un fournisseur nommé « " + nom + " » existe déjà.");
        }
        Fournisseur f = new Fournisseur(nom,
                nettoyer(form.getTelephone()),
                nettoyer(form.getEmail()),
                nettoyer(form.getAdresse()));
        return fournisseurDao.enregistrer(f);
    }

    @Override
    public Fournisseur modifier(int id, FournisseurForm form) {
        Fournisseur existant = charger(id);
        String nom = nomValide(form);

        // Un AUTRE fournisseur porte-t-il deja ce nom 
        Optional<Fournisseur> memeNom = fournisseurDao.trouverParNom(nom);
        if (memeNom.isPresent() && memeNom.get().getId() != id) {
            throw new DonneeInvalideException("Un fournisseur nommé « " + nom + " » existe déjà.");
        }

        existant.setNom(nom);
        existant.setTelephone(nettoyer(form.getTelephone()));
        existant.setEmail(nettoyer(form.getEmail()));
        existant.setAdresse(nettoyer(form.getAdresse()));
        fournisseurDao.mettreAJour(existant);
        return existant;
    }

    @Override
    public void desactiver(int id) {
        changerEtat(id, false);
    }

    @Override
    public void reactiver(int id) {
        changerEtat(id, true);
    }

    @Override
    public List<Fournisseur> lister() {
        return fournisseurDao.lister();
    }

    @Override
    public List<Fournisseur> listerActifs() {
        return fournisseurDao.lister().stream()
                .filter(Fournisseur::isActif)
                .collect(Collectors.toList());
    }

    //Methodes privees

    private void changerEtat(int id, boolean actif) {
        Fournisseur f = charger(id);
        f.setActif(actif);
        fournisseurDao.mettreAJour(f);
    }

    private Fournisseur charger(int id) {
        return fournisseurDao.trouverParId(id)
                .orElseThrow(() -> new EntiteIntrouvableException("Fournisseur introuvable : " + id));
    }

    private String nomValide(FournisseurForm form) {
        if (form == null || form.getNom() == null || form.getNom().trim().isEmpty()) {
            throw new DonneeInvalideException("Le nom du fournisseur est obligatoire.");
        }
        return form.getNom().trim();
    }

    // Champ facultatif : espaces retires, et un champ vide devient null
    private String nettoyer(String valeur) {
        return (valeur == null || valeur.trim().isEmpty()) ? null : valeur.trim();
    }
}