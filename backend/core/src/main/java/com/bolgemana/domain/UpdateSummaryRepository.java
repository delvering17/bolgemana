package com.bolgemana.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface UpdateSummaryRepository extends JpaRepository<UpdateSummary, Long> {

    boolean existsByRawUpdateId(Long rawUpdateId);

    @Query("""
            select u from UpdateSummary u
            where u.digestDate = :date and u.content <> ''
              and u.toolId in (select st.id.toolId from SubscriberTool st where st.id.subscriberId = :subscriberId)
            order by u.toolId, u.id
            """)
    List<UpdateSummary> findDigestEntries(@Param("subscriberId") Long subscriberId, @Param("date") LocalDate date);
}
