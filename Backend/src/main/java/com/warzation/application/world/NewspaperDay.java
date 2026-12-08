package com.warzation.application.world;

import com.warzation.domain.world.MoneyMove;
import com.warzation.application.clock.DayStep;
import com.warzation.domain.press.Newspaper;
import com.warzation.domain.press.NewspaperRepository;
import com.warzation.domain.press.NewspaperStaff;
import com.warzation.domain.press.NewspaperStaffRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Salários dos jornais (Docs/01, seção 10): na virada, o caixa paga o salário
 * diário de cada cargo nesta ordem: editor-chefe, editores, colunistas,
 * repórteres e, por último, o dono. Quando o caixa não cobre um salário, o
 * pagamento para ali: quem sobrou não recebe e não fica dívida.
 */
@Component
@Order(35)
public class NewspaperDay implements DayStep {

    private final NewspaperRepository newspapers;
    private final NewspaperStaffRepository staff;
    private final WorldPlayerRepository players;
    private final WorldEventLog eventLog;

    public NewspaperDay(NewspaperRepository newspapers, NewspaperStaffRepository staff, WorldPlayerRepository players,
            WorldEventLog eventLog) {
        this.newspapers = newspapers;
        this.staff = staff;
        this.players = players;
        this.eventLog = eventLog;
    }

    @Override
    public void apply(World world, long day, OffsetDateTime at) {
        for (Newspaper paper : newspapers.findOpenForUpdate(world.getId())) {
            List<NewspaperStaff> members = staff.findByNewspaperIdOrderByJoinedAt(paper.getId()).stream()
                    .sorted(Comparator.comparingInt((NewspaperStaff m) -> m.getRole().payOrder())
                            .thenComparing(NewspaperStaff::getJoinedAt))
                    .toList();
            for (NewspaperStaff member : members) {
                long salary = paper.salaryOf(member.getRole());
                if (salary <= 0) {
                    continue;
                }
                if (!paper.withdraw(salary)) {
                    break;
                }
                players.findByIdForUpdate(world.getId(), member.getAccountId())
                        .ifPresent(player -> player.earn(salary, MoneyMove.JORNAL));
                eventLog.record(world.getId(), WorldEvent.NEWSPAPER_SALARY, member.getAccountId(), null, at,
                        Map.of("newspaperId", paper.getId(), "amount", salary));
            }
        }
    }
}
