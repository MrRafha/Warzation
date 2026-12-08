package com.warzation.application.world;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * Estado do próprio jogador no mundo, no instante da leitura: o HP já vem com a
 * regeneração aplicada e a localização já considera a chegada da viagem.
 */
public record PlayerView(
        String worldId,
        String accountId,
        String name,
        int level,
        long xp,
        long xpToNextLevel,
        int hp,
        int maxHp,
        Regen regen,
        long money,
        int diamonds,
        int pills,
        OffsetDateTime pillReadyAt,
        Place citizenship,
        Place location,
        Travel travel,
        Job job,
        Warehouse warehouse,
        Skills skills,
        /** Partido e cargo do jogador; nulo se não for membro. */
        Party party,
        /** Partido a que o jogador pediu entrada e ainda espera resposta; nulo se não houver. */
        String partyRequestId,
        OffsetDateTime joinedAt,
        /** Reputação: soma da pontuação dos artigos pessoais. */
        long reputation,
        /** Insígnias ganhas, da mais antiga à mais nova, e as guerras vencidas (Docs/01, seção 13.2). */
        Honors honors) {

    public record Honors(List<Badges.Earned> badges, long warWins) {
    }

    public record Party(String id, com.warzation.domain.politics.PartyRole role) {
    }

    public record Place(String id, String name) {
    }

    /**
     * Regeneração do HP: {@code perTick} a cada {@code tickSeconds} (com
     * GAME_SPEED). {@code nextAt} e {@code fullAt} são nulos com o HP cheio.
     */
    public record Regen(int perTick, long tickSeconds, OffsetDateTime nextAt, OffsetDateTime fullAt) {
    }

    /** Emprego atual: a fábrica e a província onde é preciso estar para trabalhar. */
    public record Job(String factoryId, String type, Place province) {
    }

    /** Armazém pessoal: estoque por recurso, total usado e capacidade. */
    public record Warehouse(long couro, long trm, long petroleo, long ouro, long used, long capacity) {
    }

    /**
     * Habilidades: nível atual e custo e tempo (em segundos reais, já com
     * GAME_SPEED) do próximo nível; o upgrade em curso; e os pontos passivos.
     */
    public record Skills(List<SkillLevel> levels, Upgrade upgrade, Passives passives, Academic academic,
            PlayerClassView playerClass) {
    }

    /**
     * Classe: a atual (nula antes da primeira escolha), quando foi escolhida,
     * até quando a troca fica travada e as classes que se pode escolher agora.
     */
    public record PlayerClassView(String current, OffsetDateTime chosenAt, OffsetDateTime lockedUntil,
            List<String> available) {
    }

    /** Carreira acadêmica: província, índice de Educação dela e a redução de tempo (pontos-base). */
    public record Academic(Place province, String educationIndex, long reductionBp) {
    }

    /** {@code nextCost} e {@code nextSeconds} são nulos no nível máximo. */
    public record SkillLevel(String skill, int level, Long nextCost, Long nextSeconds) {
    }

    public record Upgrade(String skill, int toLevel, OffsetDateTime endsAt) {
    }

    /** {@code points} = nível do jogador; {@code values} por passiva; {@code max} de cada uma. */
    public record Passives(int points, int used, Map<String, Integer> values, Map<String, Integer> max) {
    }

    /** Viagem em curso: a localização muda para {@code to} em {@code arrivesAt}. */
    public record Travel(Place to, OffsetDateTime arrivesAt) {
    }
}
