package com.warzation.domain.military;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WarParticipantRepository extends JpaRepository<WarParticipant, WarParticipant.Key> {

    List<WarParticipant> findByWarIdOrderByDamageDesc(String warId);

    /** Golpes do jogador numa guerra de verdade (fora da operação militar) desde um instante. */
    @org.springframework.data.jpa.repository.Query("select count(p) from WarParticipant p, War w"
            + " where w.id = p.warId and w.worldId = :worldId and p.accountId = :accountId"
            + " and w.kind <> com.warzation.domain.military.War.Kind.OPERACAO and p.lastHitAt >= :since")
    long countRealWarHitsSince(@org.springframework.data.repository.query.Param("worldId") String worldId,
            @org.springframework.data.repository.query.Param("accountId") String accountId,
            @org.springframework.data.repository.query.Param("since") java.time.OffsetDateTime since);

    /**
     * Guerras vencidas: o jogador lutou e o lado dele causou mais dano. Não
     * contam cessar-fogo, empate nem a operação militar (Rozetler & Başarımlar).
     */
    @org.springframework.data.jpa.repository.Query("select count(p) from WarParticipant p, War w"
            + " where w.id = p.warId and w.worldId = :worldId and p.accountId = :accountId"
            + " and w.kind not in (com.warzation.domain.military.War.Kind.OPERACAO,"
            + " com.warzation.domain.military.War.Kind.EVENTO)"
            + " and ((w.result = com.warzation.domain.military.War.Result.ATAQUE"
            + " and p.side = com.warzation.domain.military.War.Side.ATAQUE)"
            + " or (w.result = com.warzation.domain.military.War.Result.DEFESA"
            + " and p.side = com.warzation.domain.military.War.Side.DEFESA))")
    long countWins(@org.springframework.data.repository.query.Param("worldId") String worldId,
            @org.springframework.data.repository.query.Param("accountId") String accountId);

    /** Guerras perdidas: o jogador lutou e o outro lado causou mais dano (mesma regra da vitória). */
    @org.springframework.data.jpa.repository.Query("select count(p) from WarParticipant p, War w"
            + " where w.id = p.warId and w.worldId = :worldId and p.accountId = :accountId"
            + " and w.kind not in (com.warzation.domain.military.War.Kind.OPERACAO,"
            + " com.warzation.domain.military.War.Kind.EVENTO)"
            + " and ((w.result = com.warzation.domain.military.War.Result.ATAQUE"
            + " and p.side = com.warzation.domain.military.War.Side.DEFESA)"
            + " or (w.result = com.warzation.domain.military.War.Result.DEFESA"
            + " and p.side = com.warzation.domain.military.War.Side.ATAQUE))")
    long countLosses(@org.springframework.data.repository.query.Param("worldId") String worldId,
            @org.springframework.data.repository.query.Param("accountId") String accountId);

    /** Guerras de verdade em que o jogador golpeou, em curso ou não (fora a operação militar). */
    @org.springframework.data.jpa.repository.Query("select count(p) from WarParticipant p, War w"
            + " where w.id = p.warId and w.worldId = :worldId and p.accountId = :accountId"
            + " and w.kind not in (com.warzation.domain.military.War.Kind.OPERACAO,"
            + " com.warzation.domain.military.War.Kind.EVENTO)")
    long countWars(@org.springframework.data.repository.query.Param("worldId") String worldId,
            @org.springframework.data.repository.query.Param("accountId") String accountId);

    /** Participações do jogador em guerras de verdade, da mais recente à mais antiga (perfil). */
    @org.springframework.data.jpa.repository.Query("select p from WarParticipant p, War w"
            + " where w.id = p.warId and w.worldId = :worldId and p.accountId = :accountId"
            + " and w.kind not in (com.warzation.domain.military.War.Kind.OPERACAO,"
            + " com.warzation.domain.military.War.Kind.EVENTO) order by p.lastHitAt desc")
    List<WarParticipant> findRealWars(@org.springframework.data.repository.query.Param("worldId") String worldId,
            @org.springframework.data.repository.query.Param("accountId") String accountId);

    List<WarParticipant> findByAccountIdAndWarIdIn(String accountId, java.util.Collection<String> warIds);
}
