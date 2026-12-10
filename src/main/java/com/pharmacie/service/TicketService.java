package com.pharmacie.service;

public interface TicketService {

    // Créer et enregistrer un ticket, puis générer son PDF
    void genererTicket(int vente_id);

    // Régénérer le PDF d'un ticket existant
    void reimprimerTicket(int vente_id);
}