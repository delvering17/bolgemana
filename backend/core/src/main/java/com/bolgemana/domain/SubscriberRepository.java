package com.bolgemana.domain;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SubscriberRepository extends JpaRepository<Subscriber, Long> {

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
