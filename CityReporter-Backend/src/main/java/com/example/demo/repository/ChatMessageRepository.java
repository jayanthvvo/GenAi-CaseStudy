package com.example.demo.repository;

import com.example.demo.model.ChatMessage;
import com.example.demo.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findBySessionIdOrderByCreatedAtAsc(String sessionId);

    List<ChatMessage> findByUserOrderByCreatedAtDesc(User user);

    long countBySessionId(String sessionId);

    @Modifying
    @Query("DELETE FROM ChatMessage c WHERE c.sessionId = :sessionId")
    long deleteBySessionId(@Param("sessionId") String sessionId);
}
