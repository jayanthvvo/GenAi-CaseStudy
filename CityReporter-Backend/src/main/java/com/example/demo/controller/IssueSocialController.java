package com.example.demo.controller;

import com.example.demo.dto.request.CommentRequest;
import com.example.demo.dto.response.ApiResponse;
import com.example.demo.dto.response.CommentDto;
import com.example.demo.security.UserPrincipal;
import com.example.demo.service.CommentService;
import com.example.demo.service.UpvoteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/issues/{id}")
@Tag(name = "Issue Engagement", description = "Endpoints for upvoting and commenting on city issues")
public class IssueSocialController {

    private final UpvoteService upvoteService;
    private final CommentService commentService;

    public IssueSocialController(UpvoteService upvoteService, CommentService commentService) {
        this.upvoteService = upvoteService;
        this.commentService = commentService;
    }

    @PostMapping("/upvote")
    @Operation(summary = "Toggle upvote/support on an issue")
    public ResponseEntity<ApiResponse<Map<String, Object>>> toggleUpvote(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        Map<String, Object> result = upvoteService.toggleUpvote(id, principal);
        return ResponseEntity.ok(ApiResponse.ok("Upvote status updated", result));
    }

    @PostMapping("/comments")
    @Operation(summary = "Post a comment or internal staff note on an issue")
    public ResponseEntity<ApiResponse<CommentDto>> addComment(
            @PathVariable Long id,
            @Valid @RequestBody CommentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        CommentDto comment = commentService.addComment(id, request, principal);
        return new ResponseEntity<>(ApiResponse.created("Comment posted successfully", comment), HttpStatus.CREATED);
    }
}
