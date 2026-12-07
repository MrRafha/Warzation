package com.warzation.domain.politics;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcademicRequestRepository extends JpaRepository<AcademicRequest, AcademicRequest.Key> {

    List<AcademicRequest> findByWorldIdOrderByRequestedAt(String worldId);
}
