package com.bolgemana.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ToolRepository extends JpaRepository<Tool, Long> {

    List<Tool> findAllByActiveIsTrue();

    List<Tool> findAllByActiveIsTrueOrderByIdAsc();

}
