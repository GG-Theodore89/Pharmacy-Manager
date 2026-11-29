package com.pharmacie.model;

public class Fournisseur {
    private int id;
    private String nom;
    private String telephone;

    public Fournisseur() {
    }

    public Fournisseur(String nom, String telephone){
        this.nom = nom;
        this.telephone = telephone;
    }

    public int getId(){ return id;}
    public void setId(int id){ this.id = id;}

    public String getNom(){ return nom;}
    public void setNom(String nom){ this.nom = nom; }

    public String getTelephone(){ return telephone; }
    public void setTelephone(String telephone){ this.telephone = telephone;}

    //pour l'affichage du frontend
    @Override 
    public String toString(){
        return nom;
    }


}
