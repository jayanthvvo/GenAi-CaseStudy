package com.example.demo.service;

import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.model.Issue;
import com.example.demo.model.IssueUpvote;
import com.example.demo.model.User;
import com.example.demo.repository.IssueRepository;
import com.example.demo.repository.IssueUpvoteRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
public class UpvoteService {

    private final IssueUpvoteRepository upvoteRepository;
    private final IssueRepository issueRepository;
    private final UserRepository userRepository;

    public UpvoteService(
            IssueUpvoteRepository upvoteRepository,
            IssueRepository issueRepository,
            UserRepository userRepository) {
        this.upvoteRepository = upvoteRepository;
        this.issueRepository = issueRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Map<String, Object> toggleUpvote(Long issueId, UserPrincipal principal) {
        Issue issue = issueRepository.findById(issueId)
                .orElseThrow(() -> new ResourceNotFoundException("Issue not found with id: " + issueId));

        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + principal.getId()));

        Optional<IssueUpvote> existing = upvoteRepository.findByIssueIdAndUserId(issue.getId(), user.getId());
        boolean hasUpvoted;

        if (existing.isPresent()) {
            upvoteRepository.delete(existing.get());
            issue.setUpvoteCount(Math.max(0, issue.getUpvoteCount() - 1));
            hasUpvoted = false;
        } else {
            IssueUpvote newUpvote = new IssueUpvote(issue, user);
            upvoteRepository.save(newUpvote);
            issue.setUpvoteCount(issue.getUpvoteCount() + 1);
            hasUpvoted = true;
        }

        Issue saved = issueRepository.save(issue);

        Map<String, Object> result = new HashMap<>();
        result.put("issueId", saved.getId());
        result.put("hasUserUpvoted", hasUpvoted);
        result.put("upvoteCount", saved.getUpvoteCount());
        return result;
    }
}
