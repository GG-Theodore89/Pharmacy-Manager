package com.pharmacie.dao;

import com.pharmacie.model.Fournisseur;

import java.util.List;
import java.util.Optional;

public interface FournisseurDao {
    Fournisseur enregistrer(Fournisseur fournisseur); //insere et renvoie avec l'id genere
    
    List<Fournisseur> lister();//fournisseurs tries par nom 
    
    Optional<Fournisseur> trouverParId(int id); //pour approvisionnement, verifier l'existence du fournisseur

    //les methodes qui suivent sont des ajouts 

    Optional<Fournisseur> trouverParNom(String nom); //verifier unicite du nom en ignorant la casse

    void mettreAJour(Fournisseur fournisseur); //modifier un fournisseur existant

    List<Fournisseur> rechercher(String texte); //recherche ; texte vide = tous


}
