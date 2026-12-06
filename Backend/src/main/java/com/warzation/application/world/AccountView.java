package com.warzation.application.world;

/** Conta do token enviado e o mundo ativo dela, se houver. */
public record AccountView(String id, String name, String activeWorldId) {
}
