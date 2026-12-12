package com.medihome.repository;

import com.medihome.entity.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    @Query("""
        SELECT m FROM ChatMessage m
        WHERE (m.senderId = :customerId AND m.receiver = 'admin')
           OR (m.senderId = 0 AND m.receiver = :customerIdStr)
        ORDER BY m.timestamp ASC
    """)
    List<ChatMessage> findConversationWithCustomer(Long customerId, String customerIdStr);

    @Query("""
        SELECT m FROM ChatMessage m
        WHERE m.senderId <> 0 AND m.receiver = 'admin'
        ORDER BY m.timestamp DESC
    """)
    List<ChatMessage> findAllCustomerMessagesToAdmin();

    @Modifying
    @Query("""
        UPDATE ChatMessage m SET m.read = true
        WHERE m.senderId = :customerId AND m.receiver = 'admin' AND m.read = false
    """)
    int markCustomerMessagesAsRead(Long customerId);
}
