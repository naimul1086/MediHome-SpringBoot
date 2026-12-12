package com.medihome.websocket;

import com.medihome.dto.AdminAndChatDtos;
import com.medihome.exception.BadRequestException;
import com.medihome.exception.UnauthorizedException;
import com.medihome.security.MediHomeUserDetails;
import com.medihome.service.ChatService;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Controller
public class ChatWebSocketController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatWebSocketController(ChatService chatService, SimpMessagingTemplate messagingTemplate) {
        this.chatService = chatService;
        this.messagingTemplate = messagingTemplate;
    }

    @MessageMapping("/chat.send")
    public void sendMessage(@Payload AdminAndChatDtos.ChatSendRequest request, Principal principal) {
        if (!(principal instanceof UsernamePasswordAuthenticationToken auth)
                || !(auth.getPrincipal() instanceof MediHomeUserDetails user)) {
            throw new UnauthorizedException("Authentication required for chat");
        }
        if (request == null || request.message() == null || request.message().isBlank()) {
            throw new BadRequestException("Message cannot be empty");
        }

        boolean isAdmin = "admin".equalsIgnoreCase(user.getRole());
        if (isAdmin) {
            if (request.receiver() == null || request.receiver().isBlank()) {
                throw new BadRequestException("Customer receiver ID is required");
            }
            AdminAndChatDtos.ChatMessagePayload saved = chatService.saveMessage(
                    0L,
                    user.getName(),
                    request.receiver().trim(),
                    request.message()
            );
            messagingTemplate.convertAndSend("/topic/user." + request.receiver().trim(), saved);
            messagingTemplate.convertAndSend("/topic/admin", saved);
        } else {
            AdminAndChatDtos.ChatMessagePayload saved = chatService.saveMessage(
                    user.getId(),
                    user.getName(),
                    "admin",
                    request.message()
            );
            messagingTemplate.convertAndSend("/topic/admin", saved);
            messagingTemplate.convertAndSend("/topic/user." + user.getId(), saved);
        }
    }
}
