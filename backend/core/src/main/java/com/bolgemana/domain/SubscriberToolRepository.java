package com.bolgemana.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SubscriberToolRepository extends JpaRepository<SubscriberTool, SubscriberTool.Id> {

    List<SubscriberTool> findAllByIdSubscriberIdOrderByIdToolId(Long subscriberId);

    @Modifying
    @Query("delete from SubscriberTool st where st.id.subscriberId = :subscriberId")
    void deleteSelection(@Param("subscriberId") Long subscriberId);
}
