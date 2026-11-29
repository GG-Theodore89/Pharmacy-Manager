package com.pharmacie.dao.memoire;

import com.pharmacie.dao.*;
import com.pharmacie.model.Fournisseur;

import java.util.*;
import java.util.stream.Collectors;

public class FournisseurDaoMemoire implements FournisseurDao {
    private final Map<Integer, Fournisseur> fournisseurs = new HashMap<>();
    private int prochainId = 1;

    @Override 
    public Fournisseur enregistrer(Fournisseur fournisseur){
        fournisseur.setId(prochainId++);
        fournisseurs.put(fournisseur.getId(), fournisseur);
        return fournisseur;
    }
    
    @Override 
    public List<Fournisseur> lister(){
        return rechercher("");
    }
    @Override 
    public Optional<Fournisseur> trouverParId(int id){
        return Optional.ofNullable(fournisseurs.get(id));
    }

    @Override
    public Optional<Fournisseur> trouverParNom(String nom) {
        if (nom == null) {
            return Optional.empty();   // evite un NullPointerException
        }
        return fournisseurs.values().stream()
                .filter(f -> f.getNom().equalsIgnoreCase(nom.trim()))
                .findFirst();
    }
    
    @Override 
    public void mettreAJour(Fournisseur fournisseur){
        if (!fournisseurs.containsKey(fournisseur.getId())){
            throw new IllegalArgumentException("Fournisseur introuvable : " + fournisseur.getId() );
        }
        fournisseurs.put(fournisseur.getId(), fournisseur);
    }

    @Override 
    public List<Fournisseur> rechercher(String texte){
        String t = (texte == null) ? "" : texte.trim().toLowerCase();
        return fournisseurs.values().stream().filter(f -> f.getNom().toLowerCase().contains(t)).sorted(Comparator.comparing(f -> f.getNom().toLowerCase())).collect(Collectors.toList());
    }

}
