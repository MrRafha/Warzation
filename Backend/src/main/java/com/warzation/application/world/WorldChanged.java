package com.warzation.application.world;

/** Publicado quando o estado público de um mundo muda; difundido depois do commit. */
public record WorldChanged(String worldId) {
}
