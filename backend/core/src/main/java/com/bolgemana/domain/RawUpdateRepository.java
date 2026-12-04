package com.bolgemana.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RawUpdateRepository extends JpaRepository<RawUpdate, Long> {
}
