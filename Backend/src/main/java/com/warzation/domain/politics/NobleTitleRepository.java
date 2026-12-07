package com.warzation.domain.politics;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NobleTitleRepository extends JpaRepository<NobleTitle, NobleTitle.Key> {

    List<NobleTitle> findByWorldIdAndCountryIdOrderByGrantedAt(String worldId, String countryId);
}
