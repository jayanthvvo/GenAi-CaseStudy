package com.example.demo.repository;

import com.example.demo.model.AttachmentType;
import com.example.demo.model.IssueAttachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IssueAttachmentRepository extends JpaRepository<IssueAttachment, Long> {
    List<IssueAttachment> findByIssueId(Long issueId);
    List<IssueAttachment> findByIssueIdAndAttachmentType(Long issueId, AttachmentType attachmentType);
    long countByFileKey(String fileKey);
    void deleteByIssueId(Long issueId);
}
