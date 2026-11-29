package com.pharmacie.dao.memoire;

import com.pharmacie.dao.*;
import com.pharmacie.model.Produit;

import java.util.HashMap;

public class ProduitDaoMemoire implements ProduitDao {
    HashMap<Integer, Produit> hashMap = new HashMap<>();
}
