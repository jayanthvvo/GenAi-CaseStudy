package com.example.demo.repository;

import com.example.demo.model.IssueStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IssueStatusHistoryRepository extends JpaRepository<IssueStatusHistory, Long> {
    List<IssueStatusHistory> findByIssueIdOrderByCreatedAtAsc(Long issueId);
    void deleteByIssueId(Long issueId);
}
