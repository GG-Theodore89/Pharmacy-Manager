package com.pharmacie.service.impl;

import org.junit.jupiter.api.Test;

import com.pharmacie.dao.LotDao;
import com.pharmacie.dao.ProduitDao;
import com.pharmacie.dao.memoire.LotDaoMemoire;
import com.pharmacie.service.StockService;

import org.junit.jupiter.api.BeforeEach;
import static org.junit.jupiter.api.Assertions.*;

class AlerteServiceImplTest {
    private LotDao lotDao;
    private ProduitDao produitDao;
    private StockService stockService;
    private AlerteServiceImpl alerteService;
    @BeforeEach
void setUp() {
    lotDao = new LotDaoMemoire();
}

}