package com.bolgemana.domain;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface RawUpdateRepository extends JpaRepository<RawUpdate, Long> {

    boolean existsByToolId(Long toolId);

    @Query("select r.externalId from RawUpdate r where r.toolId = :toolId and r.externalId in :externalIds")
    Set<String> findAllExistingIds(@Param("toolId") Long toolId, @Param("externalIds") List<String> externalIds);

    @Query("""
            select r from RawUpdate r
            where r.toolId = :toolId and substring(r.externalId, 1, 10) in :dates
            """)
    List<RawUpdate> findDatedChangelogHistory(@Param("toolId") Long toolId, @Param("dates") List<String> dates);

    @Transactional(readOnly = true)
    @Query("""
            select r.id from RawUpdate r
            where (r.summarizeStatus = com.bolgemana.domain.SummarizeStatus.PENDING
                or (r.summarizeStatus = com.bolgemana.domain.SummarizeStatus.FAILED and r.retryCount < :maxFailures))
              and not exists (select 1 from UpdateSummary s where s.rawUpdateId = r.id)
            order by r.collectedAt, r.id
            """)
    List<Long> findIdsToSummarize(@Param("maxFailures") int maxFailures);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RawUpdate r where r.id = :id")
    Optional<RawUpdate> findByIdForUpdate(@Param("id") Long id);
}
