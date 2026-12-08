package com.pharmacie.dto;
import lombok.Data;

@Data 
public class ClientForm {
    private Integer id;
    private String nom;
    private String prenom;
    private String adresse;
    private String telephone;
    private String email;
    private boolean actif;
    private String Ordonence;

    public ClientForm(Integer id,String nom,String prenom,String adresse,String telephone,String email,boolean actif,String Ordonence){
        this.id=id;
        this.nom=nom;
        this.prenom=prenom;
        this.adresse=adresse;
        this.telephone=telephone;
        this.email=email;
        this.actif=actif;
        this.Ordonence=Ordonence;
    }
        public ClientForm(String nom,String prenom,String adresse,String telephone,String email,boolean actif,String Ordonence){
        this.nom=nom;
        this.prenom=prenom;
        this.adresse=adresse;
        this.telephone=telephone;
        this.email=email;
        this.actif=actif;
        this.Ordonence=Ordonence;
    }
}
