package com.smarthealth.model.repo;

import com.smarthealth.model.WhitelistEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface WhitelistEntryRepository extends JpaRepository<WhitelistEntry, Long> {
    Optional<WhitelistEntry> findFirstByEntryTypeAndIdCardHashAndStatus(String entryType, String idCardHash, String status);
    List<WhitelistEntry> findAllByOrderByCreatedAtDesc();
}
