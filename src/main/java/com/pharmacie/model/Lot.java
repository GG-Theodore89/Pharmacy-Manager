package com.pharmacie.model;
//classe du modele : uniquement des donnees (pas de SQL, pas de workflow). Voir section 6 du document.

import java.time.LocalDate; //dates en LocalDate cote Java, en texte ISO (2027-03-31) cote base (section 5)

public class Lot {

    //0 tant que le lot n'est pas enregistre : l'id est donne par la base (AUTOINCREMENT)
    private int id;
    private int approvisionnementId; //le lot appartient a UNE seule livraison (la date de reception est sur l'approvisionnement)
    private int produitId;           //le lot appartient a UN seul produit
    private String numeroLot;        //unique par produit, y compris entre les lignes d'un meme formulaire (RG-23)
    private LocalDate datePeremption;//doit etre >= dateReception de l'approvisionnement (RG-22, verifie par le service)
    private int quantiteInitiale;    //quantite recue, > 0, ne change jamais : sert a verifier RG-24 et a auditer
    private int quantiteDisponible;  //toujours entre 0 et quantiteInitiale (RG-24)

    //nouveau lot (une ligne du formulaire) : quantite initiale = quantite disponible = quantite recue
    public Lot(int approvisionnementId, int produitId, String numeroLot,
               LocalDate datePeremption, int quantiteRecue) {
        this(0, approvisionnementId, produitId, numeroLot, datePeremption, quantiteRecue, quantiteRecue);
    }

    //lot relu depuis la base (tous les champs)
    public Lot(int id, int approvisionnementId, int produitId, String numeroLot,
               LocalDate datePeremption, int quantiteInitiale, int quantiteDisponible) {
        this.id = id;
        this.approvisionnementId = approvisionnementId;
        this.produitId = produitId;
        this.numeroLot = numeroLot;
        this.datePeremption = datePeremption;
        this.quantiteInitiale = quantiteInitiale;
        this.quantiteDisponible = quantiteDisponible; //le lot deja existant est deja utilise dispo diff a recu
    }
    //getters
    public int getId() { return id; }
    public int getApprovisionnementId() { return approvisionnementId; }
    public int getProduitId() { return produitId; }
    public String getNumeroLot() { return numeroLot; }
    public LocalDate getDatePeremption() { return datePeremption; }
    public int getQuantiteInitiale() { return quantiteInitiale; }
    public int getQuantiteDisponible() { return quantiteDisponible; }

    //le DAO renseigne l'id genere apres l'enregistrement
    //c est fait generalement par autoincrement dans la base
    public void setId(int id) { this.id = id; }

    //utilise par le DAO apres une modification de quantite
    public void setQuantiteDisponible(int quantiteDisponible) { this.quantiteDisponible = quantiteDisponible; }

    //RG-60 : perime si la date de peremption est STRICTEMENT anterieure au jour donne
    //(un lot qui perime aujourd'hui est donc encore vendable : a confirmer par l'equipe)
    public boolean estPerime(LocalDate jour) {
        return datePeremption.isBefore(jour);// si datepremeption suo a jour renvoeie false
    }

    @Override
    public String toString() {
        return "Lot{id=" + id + ", approvisionnementId=" + approvisionnementId + ", produitId=" + produitId
                + ", numeroLot=" + numeroLot + ", peremption=" + datePeremption
                + ", disponible=" + quantiteDisponible + "/" + quantiteInitiale + "}";
    }
}
