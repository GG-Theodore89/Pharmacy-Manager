package com.pharmacie.dao.memoire;
//implementation du contrat LotDao SANS base de donnees : une liste Java (pour les tests des services).

//Elle doit se comporter exactement comme LotDaoJdbc : memes regles, memes tris, memes refus.

import com.pharmacie.dao.LotDao;
import com.pharmacie.dao.LotValidation;
import com.pharmacie.model.Lot;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator; //sert a definir un ordre de tri entre deux objets
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class LotDaoMemoire implements LotDao {

    // ordre FEFO : peremption croissante, puis id (meme ordre que ORDER BY
    // date_peremption, id)
    private static final Comparator<Lot> PAR_PEREMPTION_PUIS_ID = Comparator.comparing(Lot::getDatePeremption)
            .thenComparingInt(Lot::getId);

    private final List<Lot> lots = new ArrayList<>(); // la "table lot" le type fonal òur proteger la liste de se
                                                      // remplace et perdre les lots
    private int prochainId = 1; // simule AUTOINCREMENT

    @Override
    public void enregistrer(Lot lot) {
        // throw illegal arg exception en cas d arg non accepte
        LotValidation.verifierNouveauLot(lot);
        // verifie si un lot avec le mem num existe dj si oui throw illegalarg exception
        LotValidation.verifierNumeroUnique(lot, lots);
        // on ne stock que la copie dans la liste pour proteger les qte de ne se
        // modifier sans passer par le DAO
        lots.add(new Lot(prochainId, lot.getApprovisionnementId(), lot.getProduitId(), lot.getNumeroLot(),
                lot.getDatePeremption(), lot.getQuantiteInitiale(), lot.getQuantiteDisponible()));
        lot.setId(prochainId); // comme la cle generee par la base
        prochainId++;
    }

    // retrouver un lot par son identifiant.
    @Override
    public Optional<Lot> trouverParId(int id) {
        Lot lot = chercher(id);
        return lot == null ? Optional.empty() : Optional.of(copie(lot));
        // un optional.empty est un conteneur vide sans
    }

    // lister TOUS les lots d'un produit (périmés et vides compris), par péremption
    // croissante puis par id
    @Override
    public List<Lot> trouverParProduit(int produitId) {
        return lots.stream() // fait passer les elemnts a travers un pipeline doperation
                .filter(l -> l.getProduitId() == produitId)
                // flterer: l lot courant passe a letpae suivante que si son id egale a l id
                // cherche
                .sorted(PAR_PEREMPTION_PUIS_ID) // Trie les éléments
                .map(this::copie) // transforme le lot en copie avec une autre ref pour protoger loriginale
                .collect(Collectors.toList()); // declanche le pipeline et rassemble les lots transfere
    }

    // lister les lots d'une livraison (un approvisionnement), par id.
    @Override
    public List<Lot> trouverParApprovisionnement(int approvisionnementId) {
        return lots.stream()
                .filter(l -> l.getApprovisionnementId() == approvisionnementId)
                .sorted(Comparator.comparingInt(Lot::getId))
                .map(this::copie)
                .collect(Collectors.toList());
    }

    // donner les lots VENDABLES d'un produit, dans l'ordre FEFO (RG-32)
    // vendables: qte dispo >0 && non perime cad sa date de peremption apres
    // aujourdhui RG-60
    @Override
    public List<Lot> trouverDisponiblesFefo(int produitId, LocalDate aujourdhui) {
        if (aujourdhui == null) {
            throw new IllegalArgumentException("La date du jour est obligatoire.");
        }
        return lots.stream()
                .filter(l -> l.getProduitId() == produitId
                        && l.getQuantiteDisponible() > 0 // dispo?
                        && !l.estPerime(aujourdhui)) // RG-60 : peremption >= aujourd'hui
                .sorted(PAR_PEREMPTION_PUIS_ID)
                .map(this::copie)
                .collect(Collectors.toList());
    }

    @Override
    public boolean retirerQuantite(int lotId, int qte) {
        Lot lot = chercher(lotId);
        if (qte <= 0 || lot == null || lot.getQuantiteDisponible() < qte) {
            return false; // rien n'est modifie
        }
        lot.setQuantiteDisponible(lot.getQuantiteDisponible() - qte);
        return true;
    }

    @Override
    public boolean ajouterQuantite(int lotId, int qte) {
        Lot lot = chercher(lotId);
        if (qte <= 0 || lot == null || lot.getQuantiteDisponible() + qte > lot.getQuantiteInitiale()) {
            return false; // RG-24 : on ne depasse pas la quantite initiale
        }
        lot.setQuantiteDisponible(lot.getQuantiteDisponible() + qte);
        return true;
    }

    @Override
    public List<Lot> listerAvecQuantitePositive() {
        return lots.stream()
                .filter(l -> l.getQuantiteDisponible() > 0) // perimes compris (RG-64)
                .sorted(PAR_PEREMPTION_PUIS_ID)
                .map(this::copie)
                .collect(Collectors.toList());
    }

    // le lot "stocke" (celui qu'on modifie)
    private Lot chercher(int id) {
        for (Lot l : lots) {
            if (l.getId() == id) {
                return l;
            }
        }
        return null;
    }

    // on renvoie des COPIES, comme la base renvoie de nouveaux objets a chaque
    // lecture :
    // modifier un Lot recu ne modifie pas le "stock" tant qu'on ne passe pas par le
    // DAO
    private Lot copie(Lot l) {
        return new Lot(l.getId(), l.getApprovisionnementId(), l.getProduitId(), l.getNumeroLot(),
                l.getDatePeremption(), l.getQuantiteInitiale(), l.getQuantiteDisponible());
    }
}