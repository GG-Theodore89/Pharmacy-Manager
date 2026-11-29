package com.pharmacie.model;

public class VenteLot {

    private int id;
    private final Lot lot;
    private final int quantitePrelevee;

    public VenteLot(Lot lot, int quantitePrelevee) {

        if (lot == null)
            throw new IllegalArgumentException(
                "Le lot est obligatoire."
            );

        if (quantitePrelevee <= 0)
            throw new IllegalArgumentException(
                "La quantite prelevee doit etre positive."
            );

        this.lot = lot;
        this.quantitePrelevee = quantitePrelevee;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public Lot getLot() {
        return lot;
    }

    public int getQuantitePrelevee() {
        return quantitePrelevee;
    }
}