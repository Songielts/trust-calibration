package com.trustcal.repository;

import com.trustcal.entity.DecisionTask;
import com.trustcal.entity.TaskSet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DecisionTaskRepository extends JpaRepository<DecisionTask, Long> {
    List<DecisionTask> findAllByOrderByDisplayOrderAsc();

    /** The questions of one set, in display order. Rows without a set (created before sets existed) are filled in by DataSeeder. */
    List<DecisionTask> findByTaskSetOrderByDisplayOrderAsc(TaskSet taskSet);
}
