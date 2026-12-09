package com.warzation.application.world;

/** Ação recusada por uma regra do mundo (mundo cheio, cadastro encerrado...). */
public class WorldRuleException extends RuntimeException {

    public enum Reason {
        WORLD_NOT_OPEN,
        REGISTRATION_CLOSED,
        WORLD_FULL,
        ALREADY_JOINED,
        /** A conta já tem outro mundo ativo. */
        ACTIVE_IN_OTHER_WORLD,
        /** Nenhum mundo aceita jogadores agora (só o admin abre mundos). */
        NO_OPEN_WORLD,
        /** Quem volta a um mundo mantém a cidadania que tinha. */
        CITIZENSHIP_LOCKED,
        /** Ação ou leitura reservada a jogadores ativos do mundo (403). */
        NOT_IN_WORLD,
        /** Conta banida pelo admin (403). */
        BANNED,
        /** Pílulas insuficientes para a quantidade pedida. */
        NOT_ENOUGH_PILLS,
        /** Ainda na espera entre usos de pílulas. */
        PILL_COOLDOWN,
        /** A foto só troca depois do prazo das regras. */
        PHOTO_COOLDOWN,
        /** Outra conta já usa esse nome. */
        NAME_TAKEN,
        NOT_ENOUGH_FACTORY_XP,
        /** O HP já está cheio. */
        HP_FULL,
        NOT_ENOUGH_MONEY,
        /** Uma viagem já está em curso. */
        ALREADY_TRAVELING,
        /** O destino é a província onde o jogador já está. */
        ALREADY_THERE,
        /** Falta o nível de habilidade exigido (ex.: Cientista 100 para fábricas de recurso). */
        SKILL_REQUIRED,
        /** Ação reservada ao dono da fábrica (403). */
        NOT_FACTORY_OWNER,
        /** A fábrica não tem vaga de trabalhador. */
        FACTORY_FULL,
        /** O jogador já tem emprego; precisa sair antes. */
        ALREADY_EMPLOYED,
        NO_JOB,
        /** A ação exige estar na província da fábrica. */
        NOT_AT_FACTORY,
        /** A ação exige não estar em viagem. */
        TRAVELING,
        NOT_ENOUGH_HP,
        NOT_ENOUGH_DIAMONDS,
        /** O caixa da fábrica não cobre o salário fixo ou o saque. */
        NOT_ENOUGH_CASH,
        /** A cota diária do recurso na província acabou. */
        QUOTA_EXHAUSTED,
        /** O armazém do trabalhador não cabe a parte dele. */
        WAREHOUSE_FULL,
        /** Já há uma habilidade subindo (uma por vez). */
        ALREADY_UPGRADING,
        /** A habilidade já está no nível máximo. */
        MAX_LEVEL,
        /** A soma das passivas passa do nível do jogador. */
        NOT_ENOUGH_PASSIVE_POINTS,
        /** A classe foi escolhida há menos de 7 dias. */
        CLASS_LOCKED,
        /** A classe Rebelde só se escolhe depois da primeira classe. */
        CLASS_NOT_AVAILABLE,
        /** Doação maior que o estoque do armazém. */
        NOT_ENOUGH_RESOURCES,
        /** O tesouro da província não cobre os prédios. */
        NOT_ENOUGH_TREASURY,
        /** Só cidadãos do país dono da província constroem nela (provisório até a A2). */
        NOT_CITIZEN,
        /** Falta o nível do jogador exigido (ex.: 20 para fundar partido). */
        LEVEL_REQUIRED,
        /** O jogador já é membro de um partido. */
        ALREADY_IN_PARTY,
        /** O jogador não é membro deste partido. */
        NOT_IN_PARTY,
        /** O cargo no partido não permite a ação (403). */
        PARTY_ROLE_REQUIRED,
        /** Já existe um pedido de entrada pendente (um por vez). */
        PARTY_REQUEST_PENDING,
        NO_PARTY_REQUEST,
        /** O cargo já está ocupado por todas as pessoas que ele comporta. */
        PARTY_ROLE_FULL,
        /** Quem recebe o cargo já tem outro; precisa ser retirado antes. */
        PARTY_ROLE_TAKEN,
        /** O líder não sai: passa a liderança ou dissolve o partido. */
        LEADER_CANNOT_LEAVE,
        PARTY_NAME_TAKEN,
        PARTY_DISSOLVED,
        /** O caixa do partido não cobre o saque. */
        NOT_ENOUGH_PARTY_TREASURY,
        /** Fora do período de votação. */
        ELECTION_NOT_OPEN,
        /** Um voto por eleição, sem troca. */
        ALREADY_VOTED,
        /** O partido não tem candidatura nesta eleição. */
        NOT_A_CANDIDATE,
        /** Só deputados e membros do gabinete propõem e votam projetos (403). */
        NOT_A_LEGISLATOR,
        /** Limite de projetos: 1 em votação por pessoa; deputado, 1 a cada 24 horas. */
        BILL_LIMIT,
        /** Já há um projeto desse tipo em votação no país. */
        BILL_TOPIC_OPEN,
        /** A votação do projeto já terminou. */
        BILL_CLOSED,
        /** O tipo de projeto não aceita veto. */
        NOT_VETOABLE,
        /** Ação reservada ao chefe de Estado (403). */
        NOT_HEAD_OF_STATE,
        /** Só quem propôs retira o projeto (403). */
        NOT_PROPOSER,
        /** O jogador já ocupa um cargo de gabinete. */
        CABINET_TAKEN,
        /** A ação pede um cargo de gabinete (ou de governador) que o jogador não tem. */
        NOT_IN_CABINET,
        NO_ACADEMIC_REQUEST,
        /** Constrói só o governador, o chefe de Estado ou o Ministro de Urbanismo. */
        NOT_A_BUILDER,
        /** O partido já tem uma obra em curso (uma por vez). */
        PARTY_BUILD_IN_PROGRESS,
        /** O partido deve manutenção: não constrói nem muda a sede até uma doação cobrir. */
        PARTY_IN_DEBT,
        /** A sede mudou há menos do intervalo mínimo, ou é a mesma província. */
        PARTY_HQ_LOCKED,
        /** Há votação em curso no país da sede atual ou da nova. */
        ELECTION_IN_PROGRESS,
        /** A forma de governo mudou há menos de 7 dias. */
        FORM_LOCKED,
        /** Só no parlamentarismo e na monarquia (moção de censura, devolução). */
        NOT_PARLIAMENTARY,
        /** Este tipo de projeto não pode ser devolvido, ou já foi. */
        NOT_RETURNABLE,
        /** Só na monarquia (herdeiros, títulos, primeiro-ministro interino). */
        NOT_MONARCHY,
        /** O cargo já está ocupado (primeiro-ministro interino só com o cargo vago). */
        OFFICE_TAKEN,
        /** Os títulos deste grau já estão todos dados. */
        TITLE_LIMIT,
        /** O Estado ainda não tem a idade mínima para declarar ditadura. */
        COUNTRY_TOO_YOUNG,
        /** Espera entre mensagens do chat. */
        CHAT_COOLDOWN,
        /** O destinatário bloqueou quem manda a mensagem. */
        BLOCKED,
        /** Só cidadãos do país leem e escrevem no chat dele (403). */
        NOT_COUNTRY_MEMBER,
        /** Apagar mensagem e escrever o anúncio pedem cargo (403). */
        NOT_MODERATOR,
        ALREADY_REPORTED,
        /** A mensagem de Estado do país já saiu dentro do intervalo. */
        STATE_MESSAGE_SENT,
        /** Não há eleição de fundação em votação nesta província. */
        FOUNDING_NOT_OPEN,
        /** Vota na eleição de fundação quem está na província (403). */
        NOT_IN_PROVINCE,
        /** Entrar num país de fronteiras fechadas exige visto aprovado. */
        VISA_REQUIRED,
        /** Já há pedido em análise ou visto aprovado; ou o pedido não está mais em análise. */
        VISA_STATE,
        /** Só o chefe de Estado e o Ministro das Relações Exteriores decidem vistos (403). */
        NOT_FOREIGN_MINISTER,
        /** A unidade pede nível de Quartel maior. */
        UNIT_LOCKED,
        /** O exército de destino está cheio. */
        ARMY_FULL,
        /** Não há tantas unidades desse tipo para dispensar ou mover. */
        NOT_ENOUGH_UNITS,
        /** A guerra está em preparação ou já acabou. */
        WAR_NOT_ACTIVE,
        /** Para lutar, é preciso estar na província do lado escolhido, sem viajar. */
        NOT_IN_WAR_ZONE,
        /** Depois do primeiro golpe, o lado não muda. */
        WAR_SIDE_LOCKED,
        /** Sem soldado no exército principal, não se contribui. */
        NO_ARMY,
        /** Revolta só com felicidade abaixo de 50, sem outra aberta e fora da espera de 3 dias. */
        REVOLT_NOT_ALLOWED,
        /** Declaração de independência: província, assinante ou momento não servem. */
        INDEPENDENCE_NOT_ALLOWED,
        /** Cessar-fogo: guerra que não é de conquista, fora da luta, sem proposta ou com proposta pendente. */
        CEASEFIRE_NOT_ALLOWED,
        /** Cessar-fogo é do chefe de Estado ou do Ministro das Relações Exteriores de um dos lados. */
        NOT_A_NEGOTIATOR,
        /** Mercado: anúncio já aberto do recurso, espera, estoque, dinheiro, armazém ou anúncio fechado. */
        MARKET_NOT_ALLOWED,
        /** Embargo: alvo inválido, já embargado ou sem embargo para tirar. */
        EMBARGO_NOT_ALLOWED,
        /** Transferência: nível, valor, destino ou dinheiro. */
        TRANSFER_NOT_ALLOWED,
        /** Imprensa: espera entre artigos, voto repetido, fora do prazo, no próprio artigo ou artigo alheio. */
        PRESS_NOT_ALLOWED,
        /** Jornal: nível, dinheiro, vaga, cargo, convite, cota do dia ou jornal fechado. */
        NEWSPAPER_NOT_ALLOWED,
        /** Leilão: nível, lance baixo, dinheiro ou diamantes, fábrica fora das regras ou leilão fechado. */
        AUCTION_NOT_ALLOWED,
        /** Missão diária: não concluída, já resgatada ou nível baixo. */
        TASK_NOT_ALLOWED;

        public boolean isForbidden() {
            return this == NOT_IN_WORLD || this == BANNED || this == NOT_FACTORY_OWNER || this == PARTY_ROLE_REQUIRED
                    || this == NOT_A_LEGISLATOR || this == NOT_HEAD_OF_STATE || this == NOT_PROPOSER
                    || this == NOT_IN_CABINET || this == NOT_A_BUILDER || this == NOT_COUNTRY_MEMBER
                    || this == NOT_MODERATOR || this == NOT_IN_PROVINCE
                    || this == NOT_FOREIGN_MINISTER || this == NOT_A_NEGOTIATOR;
        }
    }

    private final Reason reason;

    public WorldRuleException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
