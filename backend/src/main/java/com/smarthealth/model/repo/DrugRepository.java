package com.smarthealth.model.repo;

import com.smarthealth.model.Drug;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface DrugRepository extends JpaRepository<Drug, Long> {
    Optional<Drug> findByDrugCode(String drugCode);
}
