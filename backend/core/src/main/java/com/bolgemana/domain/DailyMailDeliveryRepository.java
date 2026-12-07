package com.bolgemana.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface DailyMailDeliveryRepository extends JpaRepository<DailyMailDelivery, Long> {

    Optional<DailyMailDelivery> findBySubscriberIdAndDigestDate(Long subscriberId, LocalDate digestDate);
}
