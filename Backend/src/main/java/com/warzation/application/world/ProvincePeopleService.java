package com.warzation.application.world;

import com.warzation.application.ResourceNotFoundException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Contadores da página de província (Docs/06, T5): quem está nela, os
 * partidos com sede nela e o governador. As fábricas já têm rota própria.
 */
@Service
public class ProvincePeopleService {

    private final JdbcTemplate jdbc;
    private final PlayerService playerService;

    public ProvincePeopleService(JdbcTemplate jdbc, PlayerService playerService) {
        this.jdbc = jdbc;
        this.playerService = playerService;
    }

    public record Person(String accountId, String name, int level, String partyAcronym) {
    }

    public record Party(String id, String name, String acronym, int members) {
    }

    public record People(String provinceId, PoliticsView.Person governor, List<Person> players, List<Party> parties) {
    }

    @Transactional(readOnly = true)
    public People people(String worldId, String provinceId) {
        playerService.require(worldId);
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM world_provinces WHERE world_id = ? AND id = ?",
                Integer.class, worldId, provinceId);
        if (exists == null || exists == 0) {
            throw new ResourceNotFoundException("Província não encontrada: " + provinceId);
        }
        List<PoliticsView.Person> governor = jdbc.query("SELECT g.account_id, a.name FROM province_governors g"
                + " LEFT JOIN accounts a ON a.id = g.account_id WHERE g.world_id = ? AND g.province_id = ?",
                (rs, i) -> new PoliticsView.Person(rs.getString(1), rs.getString(2)), worldId, provinceId);
        List<Person> players = jdbc.query("SELECT p.account_id, a.name, p.level, pa.acronym FROM world_players p"
                + " LEFT JOIN accounts a ON a.id = p.account_id"
                + " LEFT JOIN parties pa ON pa.id = p.party_id AND pa.dissolved_at IS NULL"
                + " WHERE p.world_id = ? AND p.location_province_id = ? AND p.left_at IS NULL"
                + " ORDER BY p.level DESC, p.xp DESC, a.name",
                (rs, i) -> new Person(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getString(4)),
                worldId, provinceId);
        List<Party> parties = jdbc.query("SELECT pa.id, pa.name, pa.acronym,"
                + " (SELECT COUNT(*) FROM world_players p WHERE p.world_id = pa.world_id AND p.party_id = pa.id"
                + " AND p.left_at IS NULL) AS members"
                + " FROM parties pa WHERE pa.world_id = ? AND pa.hq_province_id = ? AND pa.dissolved_at IS NULL"
                + " ORDER BY members DESC, pa.name",
                (rs, i) -> new Party(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4)),
                worldId, provinceId);
        return new People(provinceId, governor.isEmpty() ? null : governor.get(0), players, parties);
    }
}
