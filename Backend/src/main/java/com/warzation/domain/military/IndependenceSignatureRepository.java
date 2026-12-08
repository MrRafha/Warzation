package com.warzation.domain.military;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IndependenceSignatureRepository
        extends JpaRepository<IndependenceSignature, IndependenceSignature.Key> {

    List<IndependenceSignature> findByDeclarationIdOrderBySignedAt(String declarationId);
}
