package com.warzation.domain.military;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IndependenceDeclarationRepository extends JpaRepository<IndependenceDeclaration, String> {

    List<IndependenceDeclaration> findByWorldIdAndProvinceIdAndStatusIn(String worldId, String provinceId,
            List<IndependenceDeclaration.Status> statuses);

    Optional<IndependenceDeclaration> findByWarId(String warId);

    Optional<IndependenceDeclaration> findFirstByWorldIdAndNewCountryIdAndStatus(String worldId, String newCountryId,
            IndependenceDeclaration.Status status);
}
