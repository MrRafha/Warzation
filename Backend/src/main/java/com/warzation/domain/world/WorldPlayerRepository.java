package com.warzation.domain.world;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorldPlayerRepository extends JpaRepository<WorldPlayer, WorldPlayerKey> {

    /** Jogadores ativos (que não saíram), por ordem de entrada. */
    @Query("select p from WorldPlayer p where p.worldId = :worldId and p.leftAt is null order by p.joinedAt")
    List<WorldPlayer> findActive(@Param("worldId") String worldId);

    /** Bloqueia o jogador: duas ações simultâneas da mesma conta não gastam o mesmo recurso duas vezes. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from WorldPlayer p where p.worldId = :worldId and p.accountId = :accountId")
    Optional<WorldPlayer> findByIdForUpdate(@Param("worldId") String worldId, @Param("accountId") String accountId);

    /**
     * Todos os jogadores do mundo, bloqueados em ordem de conta: a virada do
     * dia bloqueia os partidos antes, como os comandos de partido.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from WorldPlayer p where p.worldId = :worldId order by p.accountId")
    List<WorldPlayer> findAllForUpdate(@Param("worldId") String worldId);

    /**
     * Marca que o jogador abriu o jogo, sem carregar a entidade; só grava se a
     * última marca for anterior a {@code since}, para não escrever a cada leitura.
     */
    @Modifying
    @Query("update WorldPlayer p set p.lastSeenAt = :at where p.worldId = :worldId and p.accountId = :accountId"
            + " and p.leftAt is null and p.lastSeenAt < :since")
    int touch(@Param("worldId") String worldId, @Param("accountId") String accountId,
            @Param("at") java.time.OffsetDateTime at, @Param("since") java.time.OffsetDateTime since);

    @Query("select count(p) from WorldPlayer p where p.worldId = :worldId and p.leftAt is null")
    long countActive(@Param("worldId") String worldId);

    /** Jogadores ativos por província onde estão: a entrada automática vai para a mais vazia. */
    @Query("select p.locationProvinceId, count(p) from WorldPlayer p where p.worldId = :worldId and p.leftAt is null"
            + " group by p.locationProvinceId")
    List<Object[]> countActiveByLocation(@Param("worldId") String worldId);

    /**
     * Fábrica do emprego, sem carregar o jogador: carregá-lo antes de
     * {@link #findByIdForUpdate} faria o bloqueio devolver a cópia já em
     * memória, com valores possivelmente velhos.
     */
    @Query("select p.jobFactoryId from WorldPlayer p where p.worldId = :worldId and p.accountId = :accountId")
    Optional<String> findJobFactoryId(@Param("worldId") String worldId, @Param("accountId") String accountId);

    /** Membros de um partido, por ordem de entrada. */
    List<WorldPlayer> findByPartyIdOrderByPartyJoinedAt(String partyId);

    List<WorldPlayer> findByWorldId(String worldId);

    List<WorldPlayer> findByWorldIdAndCitizenshipCountryId(String worldId, String citizenshipCountryId);

    List<WorldPlayer> findByWorldIdAndAutoWarIdOrderByAccountId(String worldId, String autoWarId);

    /** Membros e quem pediu entrada, sem carregar as entidades antes do bloqueio. */
    @Query("select p.accountId from WorldPlayer p where p.partyId = :partyId or p.partyRequestId = :partyId")
    List<String> findPartyAccountIds(@Param("partyId") String partyId);

    /** Pedidos pendentes de entrada num partido. */
    List<WorldPlayer> findByPartyRequestIdOrderByPartyRequestedAt(String partyRequestId);

    boolean existsByWorldIdAndAccountIdAndLeftAtIsNull(String worldId, String accountId);

    /** Trabalho automático com turno vencido (Docs/06, T3). */
    @Query("select p from WorldPlayer p where p.autoWorkNextAt <= :now")
    List<WorldPlayer> findDueAutoWork(@Param("now") java.time.OffsetDateTime now);

    /** Empregados de uma fábrica (ativos ou não: a vaga só se libera ao pedir demissão). */
    long countByJobFactoryId(String jobFactoryId);
}
