package com.apsonic.backend.modules.servicefeaturecard.repository;

import com.apsonic.backend.modules.servicefeaturecard.domain.ServiceFeatureCard;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ServiceFeatureCardRepository extends JpaRepository<ServiceFeatureCard, Long> {

    List<ServiceFeatureCard> findAllByOrderByDisplayOrderAsc();

    /** Resetting to the built-in defaults is a full, irreversible replace, not a soft delete. */
    @Modifying
    @Query(value = "DELETE FROM service_feature_cards", nativeQuery = true)
    void deleteAllHard();
}
