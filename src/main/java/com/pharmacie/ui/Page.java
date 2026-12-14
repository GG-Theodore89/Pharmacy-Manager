package com.pharmacie.ui;

public enum Page {

    ACCUEIL("Accueil", "/fxml/AccueilView.fxml"),
    COMPTE("Compte et accès", "/fxml/CompteView.fxml"),
    PRODUITS("Catalogue des produits", "/fxml/ProduitsView.fxml"),
    STOCK("Stock", "/fxml/StockWorkspaceView.fxml"),
    FOURNISSEURS("Fournisseurs", "/fxml/FournisseursView.fxml"),
    APPROVISIONNEMENTS("Approvisionnements", "/fxml/ApprovisionnementsView.fxml"),
    PANIER("Nouvelle vente", "/fxml/PanierView.fxml"),
    VENTES("Annulation de vente", "/fxml/VentesView.fxml"),
    TICKETS("Tickets", "/fxml/TicketsView.fxml"),
    CLIENTS("Clients", "/fxml/ClientsView.fxml"),
    NOUVEAU_CLIENT("Nouveau client", "/fxml/ClientsView.fxml"),
    ALERTES("Alertes", "/fxml/AlertesView.fxml"),
    BILANS("Historique et bilans", "/fxml/BilansView.fxml");

    private final String titre;
    private final String ressource;

    Page(String titre, String ressource) {
        this.titre = titre;
        this.ressource = ressource;
    }

    public String getTitre() {
        return titre;
    }

    public String getRessource() {
        return ressource;
    }
}
