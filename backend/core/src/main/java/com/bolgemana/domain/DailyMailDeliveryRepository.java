package com.bolgemana.domain;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DailyMailDeliveryRepository extends JpaRepository<DailyMailDelivery, Long> {

    Optional<DailyMailDelivery> findBySubscriberIdAndDigestDate(Long subscriberId, LocalDate digestDate);

    @Query("""
            select d.id from DailyMailDelivery d
            where d.digestDate = :date and d.status = com.bolgemana.domain.DeliveryStatus.PENDING
            order by d.id
            """)
    List<Long> findUnconfirmedIds(LocalDate date);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from DailyMailDelivery d where d.id = :id")
    Optional<DailyMailDelivery> findByIdForUpdate(Long id);
}
