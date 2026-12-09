package com.warzation.application.rules;

import com.warzation.domain.economy.FactoryType;
import com.warzation.domain.economy.Resource;
import com.warzation.domain.province.BuildingType;
import java.util.List;
import com.warzation.domain.skill.Passive;
import java.util.Map;

/**
 * Formato de Backend/data/rules/game-rules.json, versão 2 (regras v0 do
 * Docs/01). Campos numéricos são objetos (Integer) para que a ausência seja
 * detectada pelo validador em vez de virar zero silenciosamente. Cada etapa
 * acrescenta a sua seção (trabalho, habilidades, guerra...).
 */
public record GameRulesFile(
        Integer formatVersion,
        Boolean provisional,
        World world,
        Clock clock,
        Player player,
        Travel travel,
        Skills skills,
        Buildings buildings,
        Economy economy,
        Politics politics,
        Military military,
        Press press,
        Classes classes,
        Profile profile,
        EventWars eventWars,
        StateFactories stateFactories,
        FactoryGrowth factoryGrowth,
        ProvinceIncome provinceIncome) {

    /**
     * Fábrica do Estado (decisão do usuário em 09/12/2026, fora do
     * Diplomacia): uma por província, do tipo com o maior bônus da região,
     * sem dono, sem limite de vagas e sem diamantes. Quem trabalha fica com
     * {@code workerPercent} do turno e o resto vai ao tesouro do país dono da
     * província. Na de recurso, o Estado compra o que foi produzido por
     * {@code resourcePrice} reais a unidade (provisório).
     */
    public record StateFactories(Integer level, Integer workerPercent, Integer resourcePrice) {
    }

    /**
     * Experiência, nome e ícone das fábricas dos jogadores (pedido de 09/12/2026):
     * a fábrica ganha {@code xpPercent}% do XP de cada turno trabalhado nela (o do
     * dono também) e subir do nível N para N+1 pede {@code xpPerLevel} × N de XP,
     * além dos diamantes. O ícone chega reduzido, com até {@code iconMaxBytes}.
     */
    /**
     * Renda própria da província (pedido de 09/12/2026): toda noite produz
     * {@code unitsPerBonusPercent} unidades de cada recurso por ponto percentual
     * do bônus da região, e ganha {@code marketPercent}% de cada venda no mercado
     * feita por quem está nela (dinheiro novo, o vendedor recebe tudo).
     */
    public record ProvinceIncome(Integer unitsPerBonusPercent, Integer marketPercent) {
    }

    public record FactoryGrowth(Integer xpPercent, Integer xpPerLevel, Integer nameMin, Integer nameMax,
            Integer iconMaxBytes) {
    }

    /**
     * Guerras de evento (Docs/01, seção 9.4): o admin abre; o jogador escolhe
     * um lado e não troca. A wiki não tem a página: valores provisórios.
     */
    public record EventWars(
            Integer defaultHours,
            Integer maxHours,
            /** O Docs/01 cita 3x XP. */
            Integer defaultXpMultiplier,
            Integer maxXpMultiplier) {
    }

    /**
     * Perfil de jogador (Docs/01, seção 13.3). A wiki não dá esses números:
     * todos são provisórios.
     */
    public record Profile(
            /** Caracteres da biografia. */
            Integer bioMax,
            /** Linhas dos históricos de partido, doações, artigos e fábricas. */
            Integer historyLimit,
            /** Guerras no histórico de guerras. */
            Integer warHistoryLimit,
            /** Dias do "dano recente". */
            Integer recentDamageDays,
            /** Diamantes para trocar o nome (de graça na tela de boas-vindas, antes da classe). */
            Integer renameDiamonds,
            /** Horas entre trocas de foto. */
            Integer photoEveryHours,
            /** Bytes da foto guardada (o navegador reduz antes de enviar). */
            Integer photoMaxBytes) {
    }

    /**
     * Classes do jogador (Docs/01, seção 5.6, página Sınıf Sistemi). Bônus em
     * pontos-base (100 = 1%).
     */
    public record Classes(
            /** Dias de trava depois de cada escolha, a primeira inclusive. */
            Integer changeLockDays,
            /** Pontos somados à habilidade inicial da classe, só na primeira escolha. */
            Integer startSkillPoints,
            /** Nível a que o Acadêmico sobe na primeira escolha, se estiver abaixo. */
            Integer academicStartLevel,
            /** Militar: multiplicador de dano em toda guerra. */
            Integer militaryDamageBp,
            /** Burocracia: sobre o dinheiro da fábrica de diamante e a produção da de recurso. */
            Integer bureaucracyDiamondBp,
            Integer bureaucracyResourceBp,
            /** Acadêmico: redução no tempo das habilidades, depois dos outros redutores. */
            Integer academicTimeBp,
            /** Rebelde: multiplicador de dano do lado rebelde em revolta e independência. */
            Integer rebelDamageBp,
            /** Rebelde: diamantes para assinar a declaração de independência. */
            Integer rebelIndependenceDiamonds) {
    }

    /**
     * Imprensa (Docs/01, seção 10, página Basın ve Gazeteler): artigos,
     * votos com peso pelo nível, comentários e prêmio diário.
     */
    public record Press(
            Integer articleCooldownMinutes,
            Integer articleMinCooldownMinutes,
            Integer titleMin,
            Integer titleMax,
            Integer bodyMin,
            Integer bodyMax,
            /** Idiomas em que se escreve. */
            List<String> languages,
            /** Idiomas que concorrem ao prêmio diário (parte de {@code languages}). */
            List<String> prizeLanguages,
            Integer voteHours,
            /** Peso do voto: quem tem nível a partir de voteLevels[i] vota com voteWeights[i]. */
            List<Integer> voteLevels,
            List<Integer> voteWeights,
            Integer commentMax,
            Integer prizeMinChars,
            Integer prizeDiamonds,
            Integer prizeTopDiamonds,
            Integer pageSize,
            /** Jornal: nível e custo para criar, nome, lema e convites. */
            Integer newspaperMinLevel,
            Integer newspaperCost,
            Integer newspaperNameMin,
            Integer newspaperNameMax,
            Integer newspaperSloganMax,
            Integer newspaperInviteDays,
            Integer newspaperSubscribeMinLevel,
            /** Textos por membro da equipe a cada dia. */
            Integer newspaperDailyPosts,
            /** Vagas por cargo: editor-chefe, editores, colunistas e repórteres. */
            Integer newspaperChiefSlots,
            Integer newspaperEditorSlots,
            Integer newspaperColumnistSlots,
            Integer newspaperReporterSlots,
            /** Anúncio: preço mínimo e máximo por 24 horas, texto, ativos por jornal e durações. */
            Integer newspaperAdMinPrice,
            Integer newspaperAdMaxPrice,
            Integer newspaperAdTextMax,
            Integer newspaperAdMaxActive,
            List<Integer> newspaperAdHours,
            /** Teto do salário diário de um cargo. */
            Integer newspaperSalaryMax,
            /** Mudar a sede: custo, custo com o jornal selado e intervalo em dias. */
            Integer newspaperMoveCost,
            Integer newspaperMoveSealedCost,
            Integer newspaperMoveDays,
            /** Imprensa do partido: dias de filiação do porta-voz e teto de textos por dia. */
            Integer partyPressMinDays,
            Integer partyPressMaxPosts) {
    }

    /**
     * Exército (Docs/01, seção 9.1, páginas Birimler & Silahlar e Kışla da
     * wiki): custo por unidade, poder, nível de Quartel que libera, capacidade
     * do exército principal ({@code baseCapacity} + nível do Quartel; a
     * reserva tem metade) e as unidades de quem começa.
     */
    public record Military(
            Map<com.warzation.domain.military.UnitType, UnitRule> units,
            Integer baseCapacity,
            Map<com.warzation.domain.military.UnitType, Integer> startingUnits,
            /** Guerra de conquista (página Savaş Mekaniği). */
            Integer warPreparationMinutes,
            Integer warHours,
            Integer freeAttackMinutes,
            Integer attackHpCost,
            Integer minRawPower,
            Integer levelDamageBp,
            Integer defenseMinisterBp,
            Integer xpDamageDivisor,
            Integer xpMin,
            Integer casualtyChancePercent,
            Integer casualtyBp,
            Integer lootPercent,
            Integer peaceDaysAfterIndependence,
            Integer autoHours,
            Integer autoNormalMinutes,
            Integer autoFocusMinutes,
            Integer operationDays,
            Integer operationHitMinutes,
            Integer happinessTaxPercent,
            Integer happinessAttackPenalty,
            Integer happinessDefensePenalty,
            Integer happinessPrestigeDivisor,
            Integer happinessPrestigeMax,
            Integer happinessMajorityBonus,
            Integer revoltBelow,
            Integer revoltPreparationMinutes,
            Integer revoltCooldownDays,
            Integer revoltWarBlockHours,
            Integer revoltMonarchyPrestige,
            Integer prestigeHappyAt,
            Integer prestigeHappyPoints,
            Integer prestigeUnhappyBelow,
            Integer prestigeUnhappyPenalty,
            Integer independenceIndexBelow,
            Integer independenceSignatures,
            Integer independenceMinLevel,
            Integer independenceAccountDays,
            Integer independenceDiamonds,
            Integer independenceOpenHours,
            Integer independencePreparationMinutes,
            Integer independenceCooldownDays,
            Integer independencePrize,
            Integer independenceMottoMax,
            java.util.List<Integer> independenceDistanceKm,
            java.util.List<Integer> independenceDistanceBp) {
    }

    public record UnitRule(Integer power, Integer money,
            Map<com.warzation.domain.economy.Resource, Integer> resources, Integer quartelLevel) {
    }

    /** Política (Docs/01, seção 8). */
    public record Politics(
            Integer partyFoundLevel,
            Integer partyNameMin,
            Integer partyNameMax,
            Integer partyAcronymMax,
            Integer partyManifestoMax,
            Long partyMinDonation,
            Integer partyDissolveShareDays,
            List<String> ideologies,
            Integer voteLevel,
            Integer seatLevel,
            Integer electionCandidacyHours,
            Integer electionVotingHours,
            Integer electionIntervalDays,
            Integer billVotingHours,
            Integer billTitleMax,
            Integer billDescriptionMax,
            List<Integer> parliamentSizes,
            Integer stateNameMin,
            Integer stateNameMax,
            Long partySalaryMax,
            Integer partyEliteDays,
            Integer partyEliteLevel,
            Integer partyDiamondsPerElite,
            Integer partyInactiveDays,
            Integer stateSalaryProvinceBase,
            Integer stateSalaryPerIndexPoint,
            Integer stateSalaryGovernorPercent,
            Integer stateSalaryHeadPercent,
            Integer stateSalaryCabinetPercent,
            List<Long> partyBuildingCosts,
            List<Integer> partyBuildingHours,
            Integer partyMaintenancePermille,
            Integer partyBonusDays,
            Integer partyXpBpPerLevel,
            Integer partyDamageBpPerLevel,
            Integer partyTravelBpPerLevel,
            Integer partyHqMoveDays,
            Long partyHqMoveCostSameCountry,
            Long partyHqMoveCostOtherCountry,
            Integer formLockDays,
            Integer returnedBillMinPercent,
            Integer officeCandidateLevel,
            Integer officeCandidateAccountDays,
            Integer stateSalaryPrimeMinisterPercent,
            Integer stateSalaryPresidentPercent,
            Integer monarchRegentHours,
            Integer monarchInactiveDays,
            Integer prestigeVotedPoints,
            Integer prestigeIdlePenalty,
            Integer titleDukes,
            Integer titleCounts,
            Integer titleBarons,
            Integer stateSalaryMonarchMinPercent,
            Integer stateSalaryMonarchMaxPercent,
            Integer dictatorshipCountryAgeDays,
            Integer dictatorshipSalaryPercent,
            Integer dictatorshipSalaryAfterDays,
            Integer provinceTransferApprovalHours,
            Integer provinceTransferLockHours,
            Integer chatMessageMax,
            Integer chatCooldownSeconds,
            Integer chatHistory,
            Integer announcementMax,
            Integer privateMessageMax,
            Integer inboxHistory,
            Integer stateMessageMax,
            Integer stateMessageIntervalHours,
            Integer foundingDelayHours,
            Integer foundingVotingHours,
            Integer foundingRetryDays,
            Integer independentParliamentSize,
            Integer visaMaxApproved,
            Integer bordersFeePerProvince) {

        /** Nível máximo dos prédios de partido: um custo por nível. */
        public int partyBuildingMaxLevel() {
            return partyBuildingCosts.size();
        }
    }

    /**
     * Com {@code seasonEnabled} falso (Fase A, como no Diplomacia), o mundo não
     * tem fim nem prazo de cadastro; {@code seasonDays} e
     * {@code registrationDays} ficam guardados para a Fase B.
     */
    public record World(
            Boolean seasonEnabled,
            Integer seasonDays,
            Integer registrationDays,
            Integer maxPlayers,
            Integer startingMoney,
            Integer maxHp) {
    }

    /** Virada do dia de cada mundo (Docs/03, prazos). */
    public record Clock(Integer maxCatchUpDays) {
    }

    /**
     * Nível, HP e pílulas (Docs/01, seções 4.2 e 4.3). O XP para subir do nível
     * n é {@code xpPerLevel × n}. O HP regenera a cada {@code hpTickMinutes},
     * conforme o índice de Saúde (seção {@code buildings}); cada pílula devolve 1 HP.
     */
    public record Player(
            /** XP do nível 1 para o 2 (wiki: 250). */
            Long xpFirstLevel,
            /** Faixas da curva, em ordem; a última sem {@code toLevel}. */
            List<XpBand> xpBands,
            Integer hpTickMinutes,
            Integer pillCooldownMinutes,
            /** Missões diárias (página Günlük Rutinler); zeram às 00:00 UTC. */
            List<DailyTask> dailyTasks,
            /** Tarefas de início, em ordem (página Başlangıç Görevleri). */
            List<StarterTask> starterTasks,
            /** Horas do histórico de XP mostrado no perfil. */
            Integer xpHistoryHours) {
    }

    /**
     * Missão diária. {@code kind}: TRABALHO (turnos de trabalho no dia),
     * GUERRA (golpe numa guerra de verdade, fora da operação militar) ou
     * IMPRENSA (curtir artigos de autores diferentes).
     */
    public record DailyTask(String key, String kind, Integer goal, Long money, Integer xp, Integer diamonds,
            Integer minLevel) {
    }

    /** Faixa da curva de XP: multiplicador do custo por nível até {@code toLevel} (nulo = sem fim). */
    public record XpBand(Integer toLevel, Double multiplier) {
    }

    /** Tarefa de início: TRABALHAR, OPERACAO, PARTIDO, EXPLORAR, ARTIGO ou HABILIDADE. */
    public record StarterTask(String key, Long money, Integer diamonds) {
    }

    /**
     * Fábricas e trabalho (Docs/01, seção 5). Bônus em pontos-base por nível
     * (100 = 1%). Do Diplomacia: custo de trabalho, XP por turno, efeitos do
     * Cientista, custo e requisito das fábricas. Provisórios até serem
     * levantados: renda e produção por nível de fábrica, bônus de nível do
     * jogador, cota, armazém, upgrade e vagas (Docs/01, seção 5).
     */
    public record Economy(
            Integer workHpCost,
            /** XP do turno = (base + nível da fábrica × porNível) × percent / 100, arredondado (wiki). */
            Integer workXpBase,
            Integer workXpPerFactoryLevel,
            Integer workXpPercent,
            Integer incomeBonusPerPlayerLevelBp,
            Integer diamondBase,
            Integer diamondBaseGrowthBp,
            Integer diamondBaseMaxLevel,
            Integer diamondsPerTurn,
            Integer provinceDailyDiamondQuota,
            Integer resourceUnitsPerFactoryLevel,
            Integer scientistIncomeBp,
            Integer scientistProductionBp,
            Integer scientistWarehouseBp,
            Integer provinceDailyQuota,
            /** Armazém por recurso: base + nível do jogador × porNível, antes dos bônus (wiki). */
            Integer warehouseBaseCapacity,
            Integer warehousePerPlayerLevel,
            Integer upgradeDiamondsPerLevel,
            Integer workerSlotsBase,
            Map<FactoryType, FactoryRule> factories,
            /** Mercado (Docs/01, seção 5.4): espera entre anúncios do mesmo recurso. */
            Integer marketCooldownMinutes,
            Integer marketMinPrice,
            Integer marketMaxPrice,
            Integer marketMaxUnits,
            /** Gráfico: um ponto a cada tantos minutos, com a média dos N anúncios mais baratos. */
            Integer marketChartMinutes,
            Integer marketChartTop,
            /** Quantos dias de gráfico se guardam e se recuperam. */
            Integer marketChartDays,
            /** Transferência de dinheiro entre jogadores (página Bağış & Para Transferi). */
            Integer transferMinLevel,
            Integer transferMin,
            Long transferMax,
            /** Horas de histórico de transferências mostradas. */
            Integer transferHistoryHours,
            /** Leilão de diamantes: lote, nível para dar lance e lance mínimo em reais. */
            Integer diamondLotSize,
            Integer diamondLotMinLevel,
            Integer diamondLotMinBid,
            /** Leilão de fábricas: nível da fábrica, nível de quem dá lance, hora UTC e quantas por dia. */
            Integer factoryAuctionMinFactoryLevel,
            Integer factoryAuctionBidLevel,
            Integer factoryAuctionHourUtc,
            Integer factoryAuctionPerDay,
            Integer factoryAuctionHours,
            /** Prorrogação: um lance nos últimos N minutos estende o leilão em N minutos. */
            Integer factoryAuctionExtendMinutes,
            Integer factoryAuctionRaisePercent,
            Integer factoryAuctionFeePercent,
            Integer factoryAuctionResaleDays,
            /** Lance mínimo: nível da fábrica vezes este valor, em diamantes. */
            Integer factoryAuctionMinBidPerLevel) {
    }

    /**
     * Habilidades e passivas (Docs/01, seção 6). Do Diplomacia: nível máximo,
     * curva do tempo (dobrar o nível multiplica por ~5,7), carreira acadêmica
     * (índice 10 → −20%), efeitos por nível e máximos das passivas.
     * Provisórios: custo por nível, escala do tempo e efeito do Voo Rápido.
     */
    public record Skills(
            Integer maxLevel,
            Integer costPerLevel,
            Integer timeBaseSeconds,
            Integer timeExponentPermille,
            Integer quartelPowerBp,
            Integer quartelCapacityPerLevel,
            Integer tecnicasDamageBp,
            Integer suprimentoXpBp,
            Integer suprimentoUnitCostBp,
            Map<Passive, Integer> passiveMax,
            Integer propagandaMinutesPerPoint,
            Integer impostosBpPerPoint,
            Integer vooRapidoBpPerPoint,
            Integer armazemGrandeBpPerPoint) {
    }

    /**
     * Prédios e índices (Docs/01, seção 7), todos do Diplomacia. Bônus em
     * pontos-base por ponto de índice; {@code *TopBp} é o valor do 10+.
     * {@code healthRegenByIndex} tem o HP a cada intervalo para os índices 0 a
     * 10; {@code healthRegenTop}, para o 10+.
     */
    public record Buildings(
            Map<BuildingType, BuildingRule> types,
            Integer priceStepPercent,
            Integer priceStepEvery,
            Integer maxPerAction,
            Integer indexBandPercent,
            Integer indexMinBandSize,
            Integer educationBpPerPoint,
            Integer educationTopBp,
            Integer educationMaxBp,
            Integer militaryBpPerPoint,
            Integer militaryTopBp,
            Integer developmentDiamondBpPerPoint,
            Integer developmentDiamondTopBp,
            Integer developmentResourceBpPerPoint,
            Integer developmentResourceTopBp,
            List<Integer> healthRegenByIndex,
            Integer healthRegenTop) {
    }

    public record BuildingRule(Integer money, Map<Resource, Integer> resources) {
    }

    public record FactoryRule(Integer buildCost, Integer scientistRequired) {
    }

    /** Viagem entre províncias (Docs/01, seção 11): custo e tempo por fronteira cruzada. */
    public record Travel(Integer costPerHop, Integer minutesPerHop) {
    }
}
