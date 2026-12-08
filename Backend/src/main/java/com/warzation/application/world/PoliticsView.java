package com.warzation.application.world;

import com.warzation.domain.politics.ElectionKind;
import com.warzation.domain.politics.GovernmentForm;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * Política de um país (Docs/01, seções 8.1 e 8.4): forma de governo, chefe
 * de Estado, a eleição em curso, a anterior e o parlamento em vigor. Os votos
 * são públicos, então cada candidatura traz quem votou nela.
 */
public record PoliticsView(
        String countryId,
        String countryName,
        GovernmentForm governmentForm,
        /** Chefe de Estado: presidente, ou o presidente simbólico no parlamentarismo. */
        Person head,
        /** Primeiro-ministro no parlamentarismo e na monarquia; nulo nas outras formas. */
        Person primeMinister,
        /** Até quando a forma de governo não pode mudar de novo; nulo se não há trava. */
        OffsetDateTime formLockedUntil,
        /** Cadeiras a partir da próxima eleição. */
        int parliamentSize,
        ElectionView election,
        ElectionView previous,
        Parliament parliament,
        /** Em que partido o jogador votou na eleição em curso, por tipo. */
        Map<ElectionKind, String> myVotes,
        /** Imposto do país por tipo de fábrica, em %. */
        Map<com.warzation.domain.economy.FactoryType, Integer> taxes,
        /** Ministros por cargo; cargo vago não aparece. */
        Map<com.warzation.domain.politics.CabinetRole, Person> cabinet,
        /** Governador de cada província do país (nulo se vaga), na ordem do cenário. */
        List<Governor> governors,
        /** Pedidos de carreira acadêmica em províncias do país; só para quem pode aprovar. */
        List<AcademicPending> academicRequests,
        /** Monarquia: prestígio, herdeiros, regente e títulos; nulo nas outras formas. */
        MonarchyView monarchy,
        /** Fronteiras fechadas: estrangeiros só entram com visto. */
        boolean bordersClosed,
        /** Censura de imprensa ativa: os jornais com sede no país, menos o oficial, não publicam. */
        boolean pressCensored,
        /** Felicidade do povo, de 0 a 100; abaixo de 50 abre revolta. */
        Happiness.View happiness) {

    /**
     * {@code monarchActiveAt}: último voto do monarca (ou a coroação); sem
     * votar por 48 horas, o 1º herdeiro vira regente.
     */
    public record MonarchyView(int prestige, Person heir1, Person heir2, Person regent,
            OffsetDateTime monarchActiveAt, List<Noble> titles) {
    }

    public record Noble(Person person, com.warzation.domain.politics.NobleTitle.Rank rank) {
    }

    public record Governor(String provinceId, String provinceName, Person governor) {
    }

    public record AcademicPending(Person player, String provinceId, String provinceName,
            java.time.OffsetDateTime requestedAt) {
    }

    public enum Phase {
        /** Candidaturas abertas; a votação ainda não começou. */
        CANDIDATURA,
        VOTACAO,
        ENCERRADA
    }

    public record Person(String accountId, String name) {
    }

    public record ElectionView(
            String id,
            Phase phase,
            OffsetDateTime candidacyAt,
            OffsetDateTime votingStartsAt,
            OffsetDateTime votingEndsAt,
            int seats,
            Person president,
            List<Candidate> presidential,
            List<Candidate> parliamentary) {
    }

    /**
     * Candidatura de um partido. {@code valid} é falso se ela caiu no fim da
     * votação (partido dissolvido, candidato que deixou a liderança); aí os
     * votos não contam.
     */
    public record Candidate(String partyId, String partyName, Person candidate, long votes, Integer seats,
            boolean valid, List<Voter> voters) {
    }

    /** Cidadão ativo de um país, para as nomeações do gabinete e dos governadores. */
    public record Citizen(String accountId, String name, int level) {
    }

    /** Quem votou numa candidatura e quando: o voto é público. */
    public record Voter(String accountId, String name, OffsetDateTime at) {
    }

    public record Parliament(int seats, List<Bench> parties) {
    }

    public record Bench(String partyId, String partyName, int seats, List<Person> deputies, int vacant) {
    }
}
