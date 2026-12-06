package com.warzation.application.clock;

import com.warzation.domain.world.World;
import java.time.OffsetDateTime;

/**
 * Uma etapa da virada do dia de um mundo (zerar cotas, recalcular índices,
 * pagar prêmios...). Roda dentro da transação da virada, com o mundo bloqueado:
 * uma etapa nunca vê o mesmo dia duas vezes.
 */
public interface DayStep {

    /**
     * @param day número da virada aplicada, começando em 1 (o dia 1 da temporada)
     * @param at momento em que a virada venceu (não o momento do processamento,
     *           que pode ser bem depois durante a recuperação)
     */
    void apply(World world, long day, OffsetDateTime at);
}
