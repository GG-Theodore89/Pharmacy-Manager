package com.pharmacie.service.impl;
import com.pharmacie.dao.VenteDao;
import com.pharmacie.model.Vente;
import com.pharmacie.service.TicketService;

import javafx.scene.Scene;
import javafx.scene.control.TextArea;
import javafx.scene.control.Button;
import javafx.scene.layout.VBox;
import javafx.geometry.Insets;
import javafx.stage.Stage;
import com.pharmacie.model.LigneVente;

<<<<<<< Updated upstream
public class TicketServiceImpl implements TicketService {}
=======
import javafx.print.PrinterJob;


public class TicketServiceImpl implements TicketService {
    private final VenteDao venteDao;

    public TicketServiceImpl(VenteDao venteDao) {
        this.venteDao = venteDao;
    }
    @Override
    public void genererTicket(int vente_id) {
        //1 recuperer la vente 
        Vente vente = venteDAO.trouverParId(vente_id);
        //2 verifier que la vente existe 
        if (vente == null){
            throw new IllegalArgumentException("Aucune vente trouvee avec l idenetifiant : " + vente_id);
        }
        //verifier que la vente contiwnt des lignes 
        if (vente.getLignes() == null || vente.getLignes().isEmpty()){
        throw new IllegalStateException(
            "Cette vente ne contient aucune ligne."
        );         
        }

        //preparer le contenu du ticket 
        StringBuilder contenu = new StringBuilder();

contenu.append("================================\n");
contenu.append("          PHARMACIE\n");
contenu.append("================================\n");

contenu.append("Ticket N° : ").append(vente.getId()).append("\n");
contenu.append("Date : ").append(vente.getDateVente()).append("\n");

contenu.append("--------------------------------\n");
contenu.append("PRODUIT       QTE      PRIX\n");
contenu.append("--------------------------------\n");

for (LigneVente ligne : vente.getLignes()) {

    contenu.append(ligne.getNomProduit())
           .append("   ")
           .append(ligne.getQuantite())
           .append("   ")
           .append(ligne.getPrixUnitaire())
           .append(" DH\n");
}

contenu.append("--------------------------------\n");
contenu.append("TOTAL : ")
       .append(vente.getMontantTotal())
       .append(" DH\n");

contenu.append("================================\n");
contenu.append("       MERCI DE VOTRE VISITE\n");
contenu.append("================================\n");

    //afficher le ticket dans une fenetre javafx
    TextArea textArea = new TextArea(contenu.toString());
textArea.setEditable(false);
textArea.setWrapText(false);

Button btnImprimer = new Button("Imprimer");

VBox layout = new VBox(10, textArea, btnImprimer);
layout.setPadding(new Insets(15));

Scene scene = new Scene(layout, 450, 550);

Stage stage = new Stage();
stage.setTitle("Aperçu du ticket");
stage.setScene(scene);
stage.show();

//fonctionnalite imprimer 
btnImprimer.setOnAction(event -> {

    PrinterJob job = PrinterJob.createPrinterJob();

    if (job != null) {

        boolean continuer = job.showPrintDialog(stage);

        if (continuer) {
            boolean imprime = job.printPage(textArea);

            if (imprime) {
                job.endJob();
            }
        }
    }
});
    }

    @Override
    public void reimprimerTicket(int vente_id) {
        genererTicket(vente_id);
    }
}
>>>>>>> Stashed changes
