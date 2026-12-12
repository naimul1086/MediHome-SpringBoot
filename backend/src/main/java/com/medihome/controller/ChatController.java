package com.medihome.controller;

import com.medihome.dto.AdminAndChatDtos;
import com.medihome.security.MediHomeUserDetails;
import com.medihome.service.ChatService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @GetMapping("/chat/history")
    public ResponseEntity<List<AdminAndChatDtos.ChatMessagePayload>> customerHistory(
            @AuthenticationPrincipal MediHomeUserDetails principal
    ) {
        return ResponseEntity.ok(chatService.getCustomerHistory(principal.getId()));
    }

    @GetMapping("/admin/chat/customers")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<AdminAndChatDtos.ChatCustomerSummaryDto>> adminCustomers() {
        return ResponseEntity.ok(chatService.getAdminCustomerList());
    }

    @GetMapping("/admin/chat/messages/{customerId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<AdminAndChatDtos.ChatMessagePayload>> adminConversation(@PathVariable Long customerId) {
        return ResponseEntity.ok(chatService.getAdminConversationAndMarkRead(customerId));
    }
}
