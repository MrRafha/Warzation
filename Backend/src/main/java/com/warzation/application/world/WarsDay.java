package com.warzation.application.world;

import com.warzation.application.clock.DayStep;
import com.warzation.domain.world.World;
import java.time.OffsetDateTime;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Fecha na virada do dia as guerras que venceram e ninguém abriu; antes das
 * outras etapas, para o salário e a taxa já verem o mapa novo.
 */
@Component
@Order(5)
public class WarsDay implements DayStep {

    private final WarService wars;

    public WarsDay(WarService wars) {
        this.wars = wars;
    }

    @Override
    public void apply(World world, long day, OffsetDateTime at) {
        wars.settleDue(world, at);
    }
}
