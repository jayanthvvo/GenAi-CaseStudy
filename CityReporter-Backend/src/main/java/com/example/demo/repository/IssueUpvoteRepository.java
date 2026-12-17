package com.example.demo.repository;

import com.example.demo.model.IssueUpvote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface IssueUpvoteRepository extends JpaRepository<IssueUpvote, Long> {
    Optional<IssueUpvote> findByIssueIdAndUserId(Long issueId, Long userId);
    Boolean existsByIssueIdAndUserId(Long issueId, Long userId);
    void deleteByIssueIdAndUserId(Long issueId, Long userId);
    Long countByIssueId(Long issueId);
    void deleteByIssueId(Long issueId);
}
