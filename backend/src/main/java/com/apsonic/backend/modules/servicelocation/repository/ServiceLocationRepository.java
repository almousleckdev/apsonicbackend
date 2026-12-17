package com.apsonic.backend.modules.servicelocation.repository;

import com.apsonic.backend.modules.servicelocation.domain.ServiceLocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ServiceLocationRepository extends JpaRepository<ServiceLocation, Long> {

    List<ServiceLocation> findAllByOrderByDisplayOrderAsc();

    List<ServiceLocation> findAllByActiveTrueOrderByDisplayOrderAsc();

    /**
     * Resetting to the built-in defaults is a full, irreversible replace (same as before this entity existed),
     * not a soft delete: it bypasses {@code deleted = false} so no row from a previous reset is left behind.
     */
    @Modifying
    @Query(value = "DELETE FROM service_locations", nativeQuery = true)
    void deleteAllHard();
}
