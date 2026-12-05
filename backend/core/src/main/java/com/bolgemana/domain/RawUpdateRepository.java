package com.bolgemana.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;

@Repository
public interface RawUpdateRepository extends JpaRepository<RawUpdate, Long> {

    @Query("select r.externalId from RawUpdate r where r.toolId = :toolId and r.externalId in :externalIds")
    Set<String> findAllExistingIds(@Param("toolId") Long toolId, @Param("externalIds") List<String> externalIds);
}
