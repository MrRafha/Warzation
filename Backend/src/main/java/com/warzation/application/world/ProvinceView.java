package com.warzation.application.world;

import java.util.List;

/** Painel de uma província do mundo. */
public record ProvinceView(
        String id,
        String name,
        String countryId,
        String countryName,
        String terrain,
        boolean coastal,
        List<Deposit> deposits,
        int playersHere) {

    public record Deposit(String resource, String abundance) {
    }
}
