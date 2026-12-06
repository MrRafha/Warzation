package com.warzation.application.world;

/** Mundo + mapa, enviado pelo canal em tempo real. */
public record WorldSnapshot(WorldView world, WorldMapView map) {
}
