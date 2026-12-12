package com.pharmacie.service;

import com.pharmacie.dto.Bilan;
import com.pharmacie.model.Vente;
import java.time.LocalDate;
import java.util.List;

public interface BilanService {
    List<Vente> historique(LocalDate debut, LocalDate fin);
    Vente detailVente(int venteId);
    Bilan genererBilan(LocalDate debut, LocalDate fin);
}
