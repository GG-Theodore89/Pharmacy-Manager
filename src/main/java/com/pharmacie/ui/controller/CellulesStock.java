package com.pharmacie.ui.controller;

import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.Tooltip;

final class CellulesStock {

    private CellulesStock() {
    }

    static <T> void texteComplet(TableColumn<T, String> colonne) {
        colonne.setCellFactory(source -> new TableCell<>() {
            private final Tooltip aide = new Tooltip();

            @Override
            protected void updateItem(String texte, boolean vide) {
                super.updateItem(texte, vide);
                if (vide || texte == null) {
                    setText(null);
                    setTooltip(null);
                } else {
                    setText(texte);
                    aide.setText(texte);
                    setTooltip(aide);
                }
            }
        });
    }
}
