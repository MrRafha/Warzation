package com.warzation.domain.world;

import com.warzation.domain.economy.Resource;
import com.warzation.domain.skill.Passive;
import com.warzation.domain.skill.PlayerClass;
import com.warzation.domain.skill.Skill;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.OffsetDateTime;

/** Jogador: o personagem de uma conta dentro de um mundo. */
@Entity
@jakarta.persistence.EntityListeners(MoneyLedgerListener.class)
@Table(name = "world_players")
@IdClass(WorldPlayerKey.class)
public class WorldPlayer {

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Column(name = "level", nullable = false)
    private int level;

    @Column(name = "xp", nullable = false)
    private long xp;

    /** Reputação (İtibar): soma da pontuação dos artigos pessoais (Docs/01, seção 10). */
    @Column(name = "reputation", nullable = false)
    private long reputation;

    @Column(name = "hp", nullable = false)
    private int hp;

    @Column(name = "hp_updated_at", nullable = false)
    private OffsetDateTime hpUpdatedAt;

    @Column(name = "money", nullable = false)
    private long money;

    @Column(name = "diamonds", nullable = false)
    private int diamonds;

    @Column(name = "pills", nullable = false)
    private int pills;

    @Column(name = "citizenship_country_id", nullable = false, length = 10)
    private String citizenshipCountryId;

    @Column(name = "location_province_id", nullable = false, length = 50)
    private String locationProvinceId;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private OffsetDateTime joinedAt;

    @Column(name = "left_at")
    private OffsetDateTime leftAt;

    /** Último uso de pílulas, para a espera entre usos. */
    @Column(name = "pill_used_at")
    private OffsetDateTime pillUsedAt;

    /** Destino da viagem em curso; a localização só muda na chegada. */
    @Column(name = "travel_to_province_id", length = 50)
    private String travelToProvinceId;

    @Column(name = "travel_arrives_at")
    private OffsetDateTime travelArrivesAt;

    /** Fábrica onde o jogador tem emprego (um por vez). */
    @Column(name = "job_factory_id", length = 36)
    private String jobFactoryId;

    // Armazém pessoal (Docs/01, seção 5.2).
    @Column(name = "stock_couro", nullable = false)
    private long stockCouro;

    @Column(name = "stock_trm", nullable = false)
    private long stockTrm;

    @Column(name = "stock_petroleo", nullable = false)
    private long stockPetroleo;

    @Column(name = "stock_ouro", nullable = false)
    private long stockOuro;

    // Habilidades (Docs/01, seção 6.1): começam no 1.
    @Column(name = "skill_quartel", nullable = false)
    private int skillQuartel = 1;

    @Column(name = "skill_tecnicas", nullable = false)
    private int skillTecnicas = 1;

    @Column(name = "skill_cientista", nullable = false)
    private int skillCientista = 1;

    @Column(name = "skill_suprimento", nullable = false)
    private int skillSuprimento = 1;

    /** Habilidade subindo agora (uma por vez); sobe um nível em {@code upgradeEndsAt}. */
    @Enumerated(EnumType.STRING)
    @Column(name = "upgrade_skill", length = 30)
    private Skill upgradeSkill;

    @Column(name = "upgrade_ends_at")
    private OffsetDateTime upgradeEndsAt;

    /** Província da carreira acadêmica (Docs/01, seção 6.1); nula se não há. */
    @Column(name = "academic_province_id", length = 50)
    private String academicProvinceId;

    // Passivas (Docs/01, seção 6.2).
    @Column(name = "passive_propaganda", nullable = false)
    private int passivePropaganda;

    @Column(name = "passive_impostos", nullable = false)
    private int passiveImpostos;

    @Column(name = "passive_voo_rapido", nullable = false)
    private int passiveVooRapido;

    @Column(name = "passive_armazem_grande", nullable = false)
    private int passiveArmazemGrande;

    /** Partido do jogador (um por vez) e o cargo nele (Docs/01, seção 8.2). */
    @Column(name = "party_id", length = 36)
    private String partyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "party_role", length = 20)
    private com.warzation.domain.politics.PartyRole partyRole;

    @Column(name = "party_joined_at")
    private OffsetDateTime partyJoinedAt;

    /** Pedido pendente de entrada num partido fechado (um por vez). */
    @Column(name = "party_request_id", length = 36)
    private String partyRequestId;

    @Column(name = "party_requested_at")
    private OffsetDateTime partyRequestedAt;

    /**
     * Última vez que o jogador apareceu no mundo (abriu o jogo ou agiu).
     * Decide quem é membro de elite do partido e quem cai por inatividade.
     */
    @Column(name = "last_seen_at", nullable = false)
    private OffsetDateTime lastSeenAt;

    protected WorldPlayer() {
    }

    public WorldPlayer(String worldId, String accountId, String citizenshipCountryId, String locationProvinceId,
            long startingMoney, int maxHp, OffsetDateTime joinedAt) {
        this.worldId = worldId;
        this.accountId = accountId;
        this.level = 1;
        this.xp = 0;
        this.hp = maxHp;
        this.hpUpdatedAt = joinedAt;
        this.money = startingMoney;
        this.citizenshipCountryId = citizenshipCountryId;
        this.locationProvinceId = locationProvinceId;
        this.joinedAt = joinedAt;
        this.lastSeenAt = joinedAt;
    }

    public boolean isActive() {
        return leftAt == null;
    }

    public void leave(OffsetDateTime at) {
        this.leftAt = at;
    }

    /** Volta ao mundo com o mesmo personagem. */
    public void rejoin(OffsetDateTime at) {
        this.leftAt = null;
        seen(at);
    }

    /** Registra que o jogador apareceu no mundo; nunca volta no tempo. */
    public void seen(OffsetDateTime at) {
        if (lastSeenAt == null || at.isAfter(lastSeenAt)) {
            this.lastSeenAt = at;
        }
    }

    public OffsetDateTime getLastSeenAt() {
        return lastSeenAt;
    }

    /**
     * Aplica o que o tempo já resolveu: a regeneração do HP e a chegada da
     * viagem. Chamado com a linha bloqueada, antes de cada ação.
     */
    public void settle(OffsetDateTime now, int maxHp, int perTick, Duration tick) {
        seen(now);
        Energy.State state = Energy.regenerate(hp, hpUpdatedAt, now, maxHp, perTick, tick);
        this.hp = state.hp();
        this.hpUpdatedAt = state.since();
        if (travelArrivesAt != null && !now.isBefore(travelArrivesAt)) {
            this.locationProvinceId = travelToProvinceId;
            this.travelToProvinceId = null;
            this.travelArrivesAt = null;
        }
        if (upgradeEndsAt != null && !now.isBefore(upgradeEndsAt)) {
            setSkill(upgradeSkill, skill(upgradeSkill) + 1);
            this.upgradeSkill = null;
            this.upgradeEndsAt = null;
        }
    }

    /** Nível gravado da habilidade, sem o upgrade em curso. */
    public int skill(Skill skill) {
        return switch (skill) {
            case QUARTEL -> skillQuartel;
            case TECNICAS_DE_GUERRA -> skillTecnicas;
            case CIENTISTA -> skillCientista;
            case SUPRIMENTO -> skillSuprimento;
        };
    }

    /** Nível da habilidade no instante pedido: conta o upgrade que já terminou. */
    public int skillAt(Skill skill, OffsetDateTime now) {
        boolean finished = upgradeSkill == skill && upgradeEndsAt != null && !now.isBefore(upgradeEndsAt);
        return skill(skill) + (finished ? 1 : 0);
    }

    public boolean isUpgradingAt(OffsetDateTime now) {
        return upgradeEndsAt != null && now.isBefore(upgradeEndsAt);
    }

    /** Começa a subir a habilidade depois de {@link #settle}, já pagando o custo. */
    public void startUpgrade(Skill skill, OffsetDateTime endsAt, long cost) {
        pay(cost, MoneyMove.HABILIDADE);
        this.upgradeSkill = skill;
        this.upgradeEndsAt = endsAt;
    }

    public Skill getUpgradeSkill() {
        return upgradeSkill;
    }

    public OffsetDateTime getUpgradeEndsAt() {
        return upgradeEndsAt;
    }

    public String getAcademicProvinceId() {
        return academicProvinceId;
    }

    public void setAcademicProvince(String provinceId) {
        this.academicProvinceId = provinceId;
    }

    /** Tira recurso do armazém (doação ao tesouro da província). */
    public void take(Resource resource, long units) {
        if (units > stock(resource)) {
            throw new IllegalArgumentException("Estoque insuficiente");
        }
        store(resource, -units);
    }

    public int passive(Passive passive) {
        return switch (passive) {
            case PROPAGANDA -> passivePropaganda;
            case IMPOSTOS -> passiveImpostos;
            case VOO_RAPIDO -> passiveVooRapido;
            case ARMAZEM_GRANDE -> passiveArmazemGrande;
        };
    }

    /** Troca a distribuição dos pontos passivos (resetar é grátis). */
    public void setPassives(int propaganda, int impostos, int vooRapido, int armazemGrande) {
        this.passivePropaganda = propaganda;
        this.passiveImpostos = impostos;
        this.passiveVooRapido = vooRapido;
        this.passiveArmazemGrande = armazemGrande;
    }

    private void setSkill(Skill skill, int level) {
        switch (skill) {
            case QUARTEL -> skillQuartel = level;
            case TECNICAS_DE_GUERRA -> skillTecnicas = level;
            case CIENTISTA -> skillCientista = level;
            case SUPRIMENTO -> skillSuprimento = level;
        }
    }

    /** HP no instante pedido, sem alterar o que está gravado. */
    public Energy.State energyAt(OffsetDateTime now, int maxHp, int perTick, Duration tick) {
        return Energy.regenerate(hp, hpUpdatedAt, now, maxHp, perTick, tick);
    }

    /** Onde o jogador está no instante pedido (a viagem conta só depois da chegada). */
    public String locationAt(OffsetDateTime now) {
        return isTravelingAt(now) || travelArrivesAt == null ? locationProvinceId : travelToProvinceId;
    }

    public boolean isTravelingAt(OffsetDateTime now) {
        return travelArrivesAt != null && now.isBefore(travelArrivesAt);
    }

    /** Usa pílulas depois de {@link #settle}: 1 pílula = 1 HP. */
    public void usePills(int amount, int maxHp, OffsetDateTime now) {
        if (amount < 1 || amount > pills) {
            throw new IllegalArgumentException("Quantidade de pílulas inválida");
        }
        this.pills -= amount;
        this.hp = Math.min(maxHp, hp + amount);
        if (hp == maxHp) {
            this.hpUpdatedAt = now;
        }
        this.pillUsedAt = now;
    }

    public void addPills(int amount) {
        this.pills += amount;
    }

    /** Começa uma viagem depois de {@link #settle}, já pagando o custo. */
    public void startTravel(String provinceId, OffsetDateTime arrivesAt, long cost) {
        if (cost > money) {
            throw new IllegalArgumentException("Dinheiro insuficiente");
        }
        this.money -= cost;
        moved(MoneyMove.VIAGEM, -cost);
        this.travelToProvinceId = provinceId;
        this.travelArrivesAt = arrivesAt;
    }

    public void gainXp(long amount, Progression curve) {
        Progression.Level next = curve.gain(level, xp, amount);
        this.level = next.level();
        this.xp = next.xp();
    }

    /** Gasta HP depois de {@link #settle}. */
    public void spendHp(int amount) {
        if (amount > hp) {
            throw new IllegalArgumentException("HP insuficiente");
        }
        this.hp -= amount;
    }

    /** Recebe dinheiro; {@code reason} é um dos motivos de {@link MoneyMove} (histórico econômico). */
    public void earn(long amount, String reason) {
        this.money += amount;
        moved(reason, amount);
    }

    /** Paga; {@code reason} é um dos motivos de {@link MoneyMove} (histórico econômico). */
    public void pay(long amount, String reason) {
        if (amount > money) {
            throw new IllegalArgumentException("Dinheiro insuficiente");
        }
        this.money -= amount;
        moved(reason, -amount);
    }

    /** Movimentos de dinheiro ainda não gravados no histórico (o {@link MoneyLedgerListener} grava). */
    @jakarta.persistence.Transient
    private final java.util.List<MoneyMove> pendingMoney = new java.util.ArrayList<>();

    private void moved(String reason, long amount) {
        if (amount != 0) {
            pendingMoney.add(new MoneyMove(reason, amount));
        }
    }

    /** Entrega e esvazia os movimentos pendentes. */
    public java.util.List<MoneyMove> drainMoneyMoves() {
        java.util.List<MoneyMove> moves = java.util.List.copyOf(pendingMoney);
        pendingMoney.clear();
        return moves;
    }

    public void addDiamonds(int amount) {
        this.diamonds += amount;
    }

    public void spendDiamonds(int amount) {
        if (amount > diamonds) {
            throw new IllegalArgumentException("Diamantes insuficientes");
        }
        this.diamonds -= amount;
    }

    public void takeJob(String factoryId) {
        this.jobFactoryId = factoryId;
    }

    public void leaveJob() {
        this.jobFactoryId = null;
    }

    public String getJobFactoryId() {
        return jobFactoryId;
    }

    public long stock(Resource resource) {
        return switch (resource) {
            case COURO -> stockCouro;
            case TRM -> stockTrm;
            case PETROLEO -> stockPetroleo;
            case OURO -> stockOuro;
        };
    }

    /** Total guardado no armazém, somando todos os recursos. */
    public long stockTotal() {
        return stockCouro + stockTrm + stockPetroleo + stockOuro;
    }

    public void store(Resource resource, long units) {
        switch (resource) {
            case COURO -> stockCouro += units;
            case TRM -> stockTrm += units;
            case PETROLEO -> stockPetroleo += units;
            case OURO -> stockOuro += units;
        }
    }

    public OffsetDateTime getPillUsedAt() {
        return pillUsedAt;
    }

    public String getTravelToProvinceId() {
        return travelToProvinceId;
    }

    public OffsetDateTime getTravelArrivesAt() {
        return travelArrivesAt;
    }

    public void joinParty(String partyId, com.warzation.domain.politics.PartyRole role, OffsetDateTime at) {
        this.partyId = partyId;
        this.partyRole = role;
        this.partyJoinedAt = at;
        this.partyRequestId = null;
        this.partyRequestedAt = null;
    }

    /** Último ataque grátis numa guerra: há um por hora (Docs/01, seção 9.3). */
    @Column(name = "free_attack_at")
    private OffsetDateTime freeAttackAt;

    public OffsetDateTime getFreeAttackAt() {
        return freeAttackAt;
    }

    public void useFreeAttack(OffsetDateTime at) {
        this.freeAttackAt = at;
    }

    /** Tarefas de início já feitas (0 a 6). */
    @Column(name = "starter_step", nullable = false)
    private int starterStep;

    /** Quando a tarefa de início atual abriu; nulo na primeira. */
    @Column(name = "starter_step_at")
    private OffsetDateTime starterStepAt;

    /** Telas já vistas na tarefa de explorar, separadas por vírgula. */
    @Column(name = "starter_explored", length = 100)
    private String starterExplored;

    public int getStarterStep() {
        return starterStep;
    }

    public OffsetDateTime getStarterStepAt() {
        return starterStepAt;
    }

    public java.util.Set<String> getStarterExplored() {
        return starterExplored == null || starterExplored.isEmpty() ? java.util.Set.of()
                : java.util.Set.of(starterExplored.split(","));
    }

    public void explored(String page) {
        java.util.Set<String> pages = new java.util.TreeSet<>(getStarterExplored());
        pages.add(page);
        this.starterExplored = String.join(",", pages);
    }

    public void starterDone(OffsetDateTime at) {
        this.starterStep++;
        this.starterStepAt = at;
        this.starterExplored = null;
    }

    /** Classe do jogador; nula até a primeira escolha (Docs/01, seção 5.6). */
    @Column(name = "player_class", length = 20)
    @Enumerated(EnumType.STRING)
    private PlayerClass playerClass;

    /** Quando a classe atual foi escolhida; a troca fica travada por 7 dias. */
    @Column(name = "class_chosen_at")
    private OffsetDateTime classChosenAt;

    public PlayerClass getPlayerClass() {
        return playerClass;
    }

    public OffsetDateTime getClassChosenAt() {
        return classChosenAt;
    }

    public boolean hasClass(PlayerClass value) {
        return playerClass == value;
    }

    /**
     * Grava a classe. Na primeira escolha, soma {@code startSkill} pontos à
     * habilidade inicial da classe (até {@code maxSkill}) e, se for
     * Acadêmico, sobe ao nível {@code academicLevel} quem está abaixo dele.
     * Nas trocas, os bônus iniciais não se repetem.
     */
    public void chooseClass(PlayerClass value, OffsetDateTime at, int startSkill,
            int maxSkill, int academicLevel) {
        boolean first = playerClass == null;
        this.playerClass = value;
        this.classChosenAt = at;
        if (!first) {
            return;
        }
        Skill start = switch (value) {
            case MILITAR -> Skill.TECNICAS_DE_GUERRA;
            case BUROCRACIA -> Skill.QUARTEL;
            case ACADEMICO -> Skill.CIENTISTA;
            case REBELDE -> null;
        };
        if (start != null) {
            setSkill(start, Math.min(maxSkill, skill(start) + startSkill));
        }
        if (value == PlayerClass.ACADEMICO && level < academicLevel) {
            this.level = academicLevel;
            this.xp = 0;
        }
    }

    /** Biografia escrita pelo jogador (perfil). */
    @Column(name = "bio", length = 500)
    private String bio;

    /** Nome no Telegram, sem o @; nulo se não cadastrou. */
    @Column(name = "telegram", length = 32)
    private String telegram;

    /** Mostra a sigla do partido antes do nome ([SIGLA] Nome). */
    @Column(name = "show_party_prefix", nullable = false)
    private boolean showPartyPrefix;

    public String getBio() {
        return bio;
    }

    public String getTelegram() {
        return telegram;
    }

    public boolean isShowPartyPrefix() {
        return showPartyPrefix;
    }

    public void profileSettings(String bio, String telegram, boolean showPartyPrefix) {
        this.bio = bio;
        this.telegram = telegram;
        this.showPartyPrefix = showPartyPrefix;
    }

    /** Guerra automática ou operação militar em curso (só uma por vez). */
    @Column(name = "auto_war_id", length = 36)
    private String autoWarId;

    @Column(name = "auto_side", length = 10)
    private String autoSide;

    @Column(name = "auto_mode", length = 10)
    private String autoMode;

    @Column(name = "auto_until")
    private OffsetDateTime autoUntil;

    @Column(name = "auto_next_at")
    private OffsetDateTime autoNextAt;

    public void startAuto(String warId, String side, String mode, OffsetDateTime nextAt, OffsetDateTime until) {
        this.autoWarId = warId;
        this.autoSide = side;
        this.autoMode = mode;
        this.autoNextAt = nextAt;
        this.autoUntil = until;
    }

    public void stopAuto() {
        startAuto(null, null, null, null, null);
    }

    public void scheduleAuto(OffsetDateTime nextAt) {
        this.autoNextAt = nextAt;
    }

    public String getAutoWarId() {
        return autoWarId;
    }

    public String getAutoSide() {
        return autoSide;
    }

    public String getAutoMode() {
        return autoMode;
    }

    public OffsetDateTime getAutoUntil() {
        return autoUntil;
    }

    public OffsetDateTime getAutoNextAt() {
        return autoNextAt;
    }

    /** Trabalho automático na fábrica (Docs/06, T3); nulo quando desligado. */
    @Column(name = "auto_work_until")
    private OffsetDateTime autoWorkUntil;

    @Column(name = "auto_work_next_at")
    private OffsetDateTime autoWorkNextAt;

    @Column(name = "auto_work_turns", nullable = false)
    private int autoWorkTurns;

    /** Por que o último automático parou antes do fim; nulo se não parou ou terminou as 24 horas. */
    @Column(name = "auto_work_stop", length = 30)
    private String autoWorkStop;

    public void startAutoWork(OffsetDateTime nextAt, OffsetDateTime until) {
        this.autoWorkNextAt = nextAt;
        this.autoWorkUntil = until;
        this.autoWorkTurns = 0;
        this.autoWorkStop = null;
    }

    /** Desliga; {@code reason} nulo quando o jogador desliga ou as 24 horas acabam. */
    public void stopAutoWork(String reason) {
        this.autoWorkNextAt = null;
        this.autoWorkUntil = null;
        this.autoWorkStop = reason;
    }

    public void autoWorked(OffsetDateTime nextAt, boolean worked) {
        this.autoWorkNextAt = nextAt;
        if (worked) {
            this.autoWorkTurns++;
        }
    }

    public OffsetDateTime getAutoWorkUntil() {
        return autoWorkUntil;
    }

    public OffsetDateTime getAutoWorkNextAt() {
        return autoWorkNextAt;
    }

    public int getAutoWorkTurns() {
        return autoWorkTurns;
    }

    public String getAutoWorkStop() {
        return autoWorkStop;
    }


    /** Nova cidadania: entrar num país fundado por independência (Docs/01, seção 8.7). */
    public void changeCitizenship(String countryId) {
        this.citizenshipCountryId = countryId;
    }

    public void leaveParty() {
        this.partyId = null;
        this.partyRole = null;
        this.partyJoinedAt = null;
    }

    public void setPartyRole(com.warzation.domain.politics.PartyRole role) {
        this.partyRole = role;
    }

    public void requestParty(String partyId, OffsetDateTime at) {
        this.partyRequestId = partyId;
        this.partyRequestedAt = at;
    }

    public void clearPartyRequest() {
        this.partyRequestId = null;
        this.partyRequestedAt = null;
    }

    public String getPartyId() {
        return partyId;
    }

    public com.warzation.domain.politics.PartyRole getPartyRole() {
        return partyRole;
    }

    public OffsetDateTime getPartyJoinedAt() {
        return partyJoinedAt;
    }

    public String getPartyRequestId() {
        return partyRequestId;
    }

    public OffsetDateTime getPartyRequestedAt() {
        return partyRequestedAt;
    }

    public String getWorldId() {
        return worldId;
    }

    public String getAccountId() {
        return accountId;
    }

    public int getLevel() {
        return level;
    }

    public long getReputation() {
        return reputation;
    }

    public void addReputation(long points) {
        this.reputation += points;
    }

    public long getXp() {
        return xp;
    }

    public int getHp() {
        return hp;
    }

    public OffsetDateTime getHpUpdatedAt() {
        return hpUpdatedAt;
    }

    public long getMoney() {
        return money;
    }

    public int getDiamonds() {
        return diamonds;
    }

    public int getPills() {
        return pills;
    }

    public String getCitizenshipCountryId() {
        return citizenshipCountryId;
    }

    public String getLocationProvinceId() {
        return locationProvinceId;
    }

    public OffsetDateTime getJoinedAt() {
        return joinedAt;
    }

    public OffsetDateTime getLeftAt() {
        return leftAt;
    }
}
