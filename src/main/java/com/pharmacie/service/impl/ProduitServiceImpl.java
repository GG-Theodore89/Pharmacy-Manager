package com.pharmacie.service.impl;

import com.pharmacie.dao.ProduitDao;
import com.pharmacie.dto.ProduitForm;
import com.pharmacie.model.Medicament;
import com.pharmacie.model.Parapharmacie;
import com.pharmacie.model.Produit;
import com.pharmacie.model.TypeProduit;
import com.pharmacie.service.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public class ProduitServiceImpl implements ProduitService {
    private final ProduitDao produitDao;
    public ProduitServiceImpl(ProduitDao produitDao) {
        this.produitDao = Objects.requireNonNull(
                produitDao,
                "Le DAO produit est obligatoire"
        );
    }

//Validation des infos du formulaire pour éviter la répétition pour ajouter et modifier
    private void validerFormulaire(ProduitForm f) {

        if (f == null) {
            throw new IllegalArgumentException(
                    "Un formulaire est obligatoire"
            );
        }

        if (f.getType() == null) {
            throw new IllegalArgumentException(
                    "Le type du produit est obligatoire"
            );
        }

        if (f.getNom() == null || f.getNom().isBlank()) {
            throw new IllegalArgumentException(
                    "Le nom du produit est obligatoire"
            );
        }

        if (f.getPrixVente() == null
                || f.getPrixVente().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "Le prix de vente ne peut pas être null ou négatif"
            );
        }

        if (f.getSeuilAlerte() < 0) {
            throw new IllegalArgumentException(
                    "Le seuil d'alerte ne peut pas être négatif"
            );
        }
    }

    @Override
    public Produit ajouter(ProduitForm f) {
        validerFormulaire(f);
        if (f.getType() == TypeProduit.MEDICAMENT){
            Medicament medicament = new Medicament(f.getNom(),f.getDescription(),f.getPrixVente(),f.getSeuilAlerte(),f.isSurOrdonnance());
            return produitDao.enregistrer(medicament);
        }
        if (f.getType() == TypeProduit.PARAPHARMACIE){
            Parapharmacie parapharmacie = new Parapharmacie(f.getNom(),f.getDescription(),f.getPrixVente(),f.getSeuilAlerte());
            return produitDao.enregistrer(parapharmacie);
        }
        throw new IllegalArgumentException("Type de produit non reconnu");
    }

    public Produit modifier(int id, ProduitForm f) {

        //Vérifier les paramètres
        if (id <= 0) {
            throw new IllegalArgumentException(
                    "L'identifiant doit être strictement positif"
            );
        }

        validerFormulaire(f);

        //Récupérer le produit existant
        Produit produit = produitDao.trouverParId(id);

        if (produit == null) {
            throw new IllegalArgumentException(
                    "Aucun produit trouvé avec l'identifiant " + id
            );
        }

        //Vérifier que le type ne change pas
        if (f.getType() == TypeProduit.MEDICAMENT
                && !(produit instanceof Medicament)) {
            throw new IllegalArgumentException(
                    "Le produit n'est pas un médicament"
            );
        }

        if (f.getType() == TypeProduit.PARAPHARMACIE
                && !(produit instanceof Parapharmacie)) {
            throw new IllegalArgumentException(
                    "Le produit n'est pas un produit de parapharmacie"
            );
        }
        if (!produit.isActif()
                && produit.getPrixVente().compareTo(f.getPrixVente()) != 0) {
            throw new IllegalStateException(
                    "Impossible de modifier le prix d'un produit désactivé"
            );
        }

        //Modifier les attributs communs
        produit.setNom(f.getNom());
        produit.setDescription(f.getDescription());
        produit.setPrixVente(f.getPrixVente());
        produit.setSeuilAlerte(f.getSeuilAlerte());

        //Modifier l'attribut spécifique au médicament
        if (produit instanceof Medicament medicament) {
            medicament.setSurOrdonnance(f.isSurOrdonnance());
        }

        //Enregistrer les modifications dans SQLite via le DAO
        produitDao.mettreAJour(produit);

        //Retourner le produit modifié
        return produit;
    }

    public void desactiver(int id) {
        if (id <= 0) throw new IllegalArgumentException("Id doit etre strictement positif");
        Produit produit = produitDao.trouverParId(id);
        if (produit == null) throw new IllegalArgumentException("Aucun produit trouvé avec l'identifiant " + id);
        produit.setActif(false);
        produitDao.mettreAJour(produit);
    }

    public void activer(int id) {
        if (id <= 0) throw new IllegalArgumentException("Id doit etre strictement positif");
        Produit produit = produitDao.trouverParId(id);
        if (produit == null) throw new IllegalArgumentException("Aucun produit trouvé avec l'identifiant " + id);
        produit.setActif(true);
        produitDao.mettreAJour(produit);
    }

    public List<Produit> rechercher(String texte) {
        if (texte == null )  {texte = "";}
        texte = texte.trim();
        return produitDao.rechercher(texte,true);
    }

    public void definirSeuil(int id, int seuil) {
        if (id <= 0) throw new IllegalArgumentException("Id doit etre strictement positif");
        if (seuil < 0) throw new IllegalArgumentException("Seuil doit etre positif");
        Produit produit = produitDao.trouverParId(id);
        if (produit == null) throw new IllegalArgumentException("Aucun produit trouvé avec l'identifiant " + id);
        produit.setSeuilAlerte(seuil);
        produitDao.mettreAJour(produit);
    }

    public List<Produit> listerDesactives() {
        return produitDao.listerTous()
                .stream()
                .filter(produit -> !produit.isActif())
                .toList();
    }
}
