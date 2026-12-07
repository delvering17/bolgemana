package com.bolgemana.domain;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.transaction.annotation.Transactional;

public interface SubscriberRepository extends JpaRepository<Subscriber, Long> {

    @Transactional(readOnly = true)
    @Query("""
            select s.id from Subscriber s
            where s.status = com.bolgemana.domain.SubscriberStatus.ACTIVE
              and exists (
                  select 1 from SubscriberTool st, UpdateSummary u
                  where st.id.subscriberId = s.id and st.id.toolId = u.toolId
                    and u.digestDate = :date and u.content <> ''
              )
            order by s.id
            """)
    List<Long> findDigestRecipientIds(@Param("date") LocalDate date);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Subscriber s where s.id = :id")
    Optional<Subscriber> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Subscriber s where s.email = :email")
    Optional<Subscriber> findByEmailForUpdate(@Param("email") String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Subscriber s where s.verifyToken = :tokenHash")
    Optional<Subscriber> findByVerifyTokenForUpdate(@Param("tokenHash") String tokenHash);

    Optional<Subscriber> findByManageToken(String token);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Subscriber s where s.manageToken = :token")
    Optional<Subscriber> findByManageTokenForUpdate(@Param("token") String token);
}
