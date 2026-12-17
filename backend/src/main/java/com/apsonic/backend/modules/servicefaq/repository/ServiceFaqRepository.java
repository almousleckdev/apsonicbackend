package com.apsonic.backend.modules.servicefaq.repository;

import com.apsonic.backend.modules.servicefaq.domain.ServiceFaq;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ServiceFaqRepository extends JpaRepository<ServiceFaq, Long> {

    List<ServiceFaq> findAllByOrderByDisplayOrderAsc();

    /** Resetting to the built-in defaults is a full, irreversible replace, not a soft delete. */
    @Modifying
    @Query(value = "DELETE FROM service_faqs", nativeQuery = true)
    void deleteAllHard();
}
