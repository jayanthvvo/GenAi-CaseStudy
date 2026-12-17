package com.example.demo.repository;

import com.example.demo.model.IssueComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IssueCommentRepository extends JpaRepository<IssueComment, Long> {
    List<IssueComment> findByIssueIdOrderByCreatedAtAsc(Long issueId);
    List<IssueComment> findByIssueIdAndIsInternalNoteFalseOrderByCreatedAtAsc(Long issueId);
    Long countByIssueId(Long issueId);
    void deleteByIssueId(Long issueId);
}
