package com.warzation.domain.world;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** País de um mundo; no começo, um por estado do cenário. */
@Entity
@Table(name = "world_countries")
@IdClass(WorldKey.class)
public class WorldCountry {

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Column(name = "id", nullable = false, length = 10)
    private String id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "treasury", nullable = false)
    private long treasury;

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(name = "government_form", nullable = false, length = 30)
    private com.warzation.domain.politics.GovernmentForm governmentForm =
            com.warzation.domain.politics.GovernmentForm.REPUBLICA;

    /** Chefe de Estado; nulo até a primeira eleição. */
    @Column(name = "head_account_id", length = 50)
    private String headAccountId;

    /** Primeiro-ministro no parlamentarismo e na monarquia (Docs/01, seção 8.1). */
    @Column(name = "prime_minister_account_id", length = 50)
    private String primeMinisterAccountId;

    /** Última troca de forma de governo: trava a próxima por 7 dias. */
    @Column(name = "form_changed_at")
    private java.time.OffsetDateTime formChangedAt;

    @Column(name = "announcement", length = 500)
    private String announcement;

    @Column(name = "announcement_by", length = 50)
    private String announcementBy;

    @Column(name = "announcement_at")
    private java.time.OffsetDateTime announcementAt;

    /** Fronteiras fechadas: estrangeiros só entram com visto (Docs/01, seção 8.8). */
    @Column(name = "borders_closed", nullable = false)
    private boolean bordersClosed;

    /** Censura de imprensa: sela os jornais com sede no país, menos o oficial (Docs/01, seção 10). */
    @Column(name = "press_censored", nullable = false)
    private boolean pressCensored;

    /** Jornal oficial do Estado; só vale enquanto a sede dele está no país. */
    @Column(name = "official_newspaper_id", length = 36)
    private String officialNewspaperId;

    /** Jornal convidado pelo chefe de Estado para ser o oficial. */
    @Column(name = "official_invite_newspaper_id", length = 36)
    private String officialInviteNewspaperId;

    /** País sem províncias: acabou numa guerra e ficou na história. */
    @Column(name = "extinct_at")
    private java.time.OffsetDateTime extinctAt;

    /** Última revolta vencida: por 48 horas o país não declara guerra de conquista. */
    @Column(name = "revolt_won_at")
    private java.time.OffsetDateTime revoltWonAt;

    public java.time.OffsetDateTime getRevoltWonAt() {
        return revoltWonAt;
    }

    public void revoltWon(java.time.OffsetDateTime at) {
        this.revoltWonAt = at;
    }

    @Column(name = "capital_province_id", length = 50)
    private String capitalProvinceId;

    @Column(name = "independent_since")
    private java.time.OffsetDateTime independentSince;

    @Column(name = "founded_at")
    private java.time.OffsetDateTime foundedAt;

    /** Fim da última ditadura: os salários do Estado seguem pela metade por 7 dias. */
    @Column(name = "dictatorship_ended_at")
    private java.time.OffsetDateTime dictatorshipEndedAt;

    /** Prestígio dinástico da monarquia, de 0 a 100 (Docs/01, seção 8.1). */
    @Column(name = "dynasty_prestige", nullable = false)
    private int dynastyPrestige;

    /** Herdeiros aprovados do monarca; o 2º só existe com o 1º. */
    @Column(name = "heir1_account_id", length = 50)
    private String heir1AccountId;

    @Column(name = "heir2_account_id", length = 50)
    private String heir2AccountId;

    /** Último voto do monarca (ou a coroação): sem votar por 48 h, o 1º herdeiro vira regente. */
    @Column(name = "monarch_active_at")
    private java.time.OffsetDateTime monarchActiveAt;

    /** Cadeiras do parlamento a partir da próxima eleição (lei Tamanho do parlamento). */
    @Column(name = "parliament_size", nullable = false)
    private int parliamentSize = 50;

    /** Imposto por tipo de fábrica, em % (lei de Imposto, Docs/01, seção 8.5). */
    @Column(name = "tax_diamante", nullable = false)
    private int taxDiamante;

    @Column(name = "tax_couro", nullable = false)
    private int taxCouro;

    @Column(name = "tax_trm", nullable = false)
    private int taxTrm;

    @Column(name = "tax_petroleo", nullable = false)
    private int taxPetroleo;

    @Column(name = "tax_ouro", nullable = false)
    private int taxOuro;

    protected WorldCountry() {
    }

    public WorldCountry(String worldId, String id, String name) {
        this.worldId = worldId;
        this.id = id;
        this.name = name;
    }

    /**
     * Província independente por lei (Docs/01, seção 8.7): vira um país sem
     * governo até a eleição de fundação, com ela de capital.
     */
    public static WorldCountry independent(String worldId, String id, String name, String capitalProvinceId,
            java.time.OffsetDateTime at) {
        WorldCountry country = new WorldCountry(worldId, id, name);
        country.capitalProvinceId = capitalProvinceId;
        country.independentSince = at;
        return country;
    }

    /** A eleição de fundação escolheu o chefe de Estado: o país passa a ter governo. */
    public void found(String name, String head, int parliamentSeats, java.time.OffsetDateTime at) {
        this.name = name;
        this.headAccountId = head;
        this.parliamentSize = parliamentSeats;
        this.foundedAt = at;
    }

    /** Província independente esperando a eleição de fundação: sem governo, leis nem eleição. */
    public boolean isAwaitingFounding() {
        return independentSince != null && foundedAt == null;
    }

    public boolean isExtinct() {
        return extinctAt != null;
    }

    public void extinguish(java.time.OffsetDateTime at) {
        this.extinctAt = at;
        this.headAccountId = null;
        this.primeMinisterAccountId = null;
    }

    /** A capital caiu: a província restante passa a ser a capital. */
    public void moveCapital(String provinceId) {
        this.capitalProvinceId = provinceId;
    }

    public boolean isBordersClosed() {
        return bordersClosed;
    }

    public void setBordersClosed(boolean closed) {
        this.bordersClosed = closed;
    }

    public boolean isPressCensored() {
        return pressCensored;
    }

    public void setPressCensored(boolean censored) {
        this.pressCensored = censored;
    }

    public String getOfficialNewspaperId() {
        return officialNewspaperId;
    }

    public void setOfficialNewspaperId(String newspaperId) {
        this.officialNewspaperId = newspaperId;
    }

    public String getOfficialInviteNewspaperId() {
        return officialInviteNewspaperId;
    }

    public void setOfficialInviteNewspaperId(String newspaperId) {
        this.officialInviteNewspaperId = newspaperId;
    }

    /** Capital de um país nascido de independência; nula nos países do cenário (vale a do estado). */
    public String getCapitalProvinceId() {
        return capitalProvinceId;
    }

    public java.time.OffsetDateTime getIndependentSince() {
        return independentSince;
    }

    public java.time.OffsetDateTime getFoundedAt() {
        return foundedAt;
    }

    public String getWorldId() {
        return worldId;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int tax(com.warzation.domain.economy.FactoryType type) {
        return switch (type) {
            case DIAMANTE -> taxDiamante;
            case COURO -> taxCouro;
            case TRM -> taxTrm;
            case PETROLEO -> taxPetroleo;
            case OURO -> taxOuro;
        };
    }

    public void setTax(com.warzation.domain.economy.FactoryType type, int percent) {
        switch (type) {
            case DIAMANTE -> taxDiamante = percent;
            case COURO -> taxCouro = percent;
            case TRM -> taxTrm = percent;
            case PETROLEO -> taxPetroleo = percent;
            case OURO -> taxOuro = percent;
        }
    }

    public void rename(String name) {
        this.name = name;
    }

    public void setParliamentSize(int seats) {
        this.parliamentSize = seats;
    }

    public void setHead(String accountId) {
        this.headAccountId = accountId;
    }

    public void setPrimeMinister(String accountId) {
        this.primeMinisterAccountId = accountId;
    }

    /** Troca a forma de governo; fora do parlamentarismo e da monarquia não há primeiro-ministro. */
    public void changeForm(com.warzation.domain.politics.GovernmentForm form, java.time.OffsetDateTime at) {
        if (this.governmentForm == com.warzation.domain.politics.GovernmentForm.DITADURA
                && form != com.warzation.domain.politics.GovernmentForm.DITADURA) {
            this.dictatorshipEndedAt = at;
        }
        this.governmentForm = form;
        this.formChangedAt = at;
        if (!form.parliamentary()) {
            this.primeMinisterAccountId = null;
        }
        if (form != com.warzation.domain.politics.GovernmentForm.MONARQUIA_CONSTITUCIONAL) {
            this.dynastyPrestige = 0;
            this.heir1AccountId = null;
            this.heir2AccountId = null;
            this.monarchActiveAt = null;
        }
    }

    /** Põe o monarca no trono; a dinastia nova começa com prestígio 0. */
    public void crown(String accountId, java.time.OffsetDateTime at, boolean newDynasty) {
        if (!accountId.equals(headAccountId) || crownedAt == null) {
            this.crownedAt = at;
        }
        this.headAccountId = accountId;
        this.monarchActiveAt = at;
        if (newDynasty) {
            this.dynastyPrestige = 0;
        }
    }

    /** Quando o monarca atual foi coroado (coroa do rei no perfil); nulo nas coroações antigas. */
    @jakarta.persistence.Column(name = "crowned_at")
    private java.time.OffsetDateTime crownedAt;

    public java.time.OffsetDateTime getCrownedAt() {
        return crownedAt;
    }

    public void setHeirs(String first, String second) {
        this.heir1AccountId = first;
        this.heir2AccountId = first == null ? null : second;
    }

    public void monarchVoted(java.time.OffsetDateTime at) {
        this.monarchActiveAt = at;
    }

    public void addPrestige(int delta) {
        this.dynastyPrestige = Math.max(0, Math.min(100, dynastyPrestige + delta));
    }

    /** Anúncio fixo do país (Docs/01, seção 12), escrito pelo governo. */
    public void announce(String text, String by, java.time.OffsetDateTime at) {
        this.announcement = text;
        this.announcementBy = text == null ? null : by;
        this.announcementAt = text == null ? null : at;
    }

    public String getAnnouncement() {
        return announcement;
    }

    public String getAnnouncementBy() {
        return announcementBy;
    }

    public java.time.OffsetDateTime getAnnouncementAt() {
        return announcementAt;
    }

    public java.time.OffsetDateTime getDictatorshipEndedAt() {
        return dictatorshipEndedAt;
    }

    public int getDynastyPrestige() {
        return dynastyPrestige;
    }

    public String getHeir1AccountId() {
        return heir1AccountId;
    }

    public String getHeir2AccountId() {
        return heir2AccountId;
    }

    public java.time.OffsetDateTime getMonarchActiveAt() {
        return monarchActiveAt;
    }

    public String getPrimeMinisterAccountId() {
        return primeMinisterAccountId;
    }

    public java.time.OffsetDateTime getFormChangedAt() {
        return formChangedAt;
    }

    /**
     * Quem exerce os poderes do chefe de Estado da república: o primeiro-ministro
     * no parlamentarismo e na monarquia; o chefe de Estado nas demais.
     */
    public String getRulerAccountId() {
        return governmentForm.parliamentary() ? primeMinisterAccountId : headAccountId;
    }

    public com.warzation.domain.politics.GovernmentForm getGovernmentForm() {
        return governmentForm;
    }

    public String getHeadAccountId() {
        return headAccountId;
    }

    public int getParliamentSize() {
        return parliamentSize;
    }

    public long getTreasury() {
        return treasury;
    }
}
