package com.medihome.service;

import com.medihome.dto.AdminAndChatDtos;
import com.medihome.entity.ChatMessage;
import com.medihome.mapper.MediHomeMapper;
import com.medihome.repository.ChatMessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class ChatService {

    private final ChatMessageRepository chatRepository;
    private final MediHomeMapper mapper;

    public ChatService(ChatMessageRepository chatRepository, MediHomeMapper mapper) {
        this.chatRepository = chatRepository;
        this.mapper = mapper;
    }

    @Transactional
    public AdminAndChatDtos.ChatMessagePayload saveMessage(Long senderId, String senderName, String receiver, String message) {
        ChatMessage entity = new ChatMessage();
        entity.setSenderId(senderId);
        entity.setSenderName(senderName);
        entity.setReceiver(receiver);
        entity.setMessage(message.trim());
        entity.setRead(senderId == 0L);
        return mapper.toChatPayload(chatRepository.save(entity));
    }

    public List<AdminAndChatDtos.ChatMessagePayload> getCustomerHistory(Long customerId) {
        return chatRepository.findConversationWithCustomer(customerId, String.valueOf(customerId))
                .stream().map(mapper::toChatPayload).toList();
    }

    public List<AdminAndChatDtos.ChatCustomerSummaryDto> getAdminCustomerList() {
        List<ChatMessage> messages = chatRepository.findAllCustomerMessagesToAdmin();
        Map<Long, AdminAndChatDtos.ChatCustomerSummaryDto> grouped = new LinkedHashMap<>();

        for (ChatMessage m : messages) {
            AdminAndChatDtos.ChatCustomerSummaryDto existing = grouped.get(m.getSenderId());
            long unreadDelta = m.isRead() ? 0L : 1L;
            if (existing == null) {
                grouped.put(m.getSenderId(), new AdminAndChatDtos.ChatCustomerSummaryDto(
                        m.getSenderId(), m.getSenderName(), unreadDelta
                ));
            } else {
                grouped.put(m.getSenderId(), new AdminAndChatDtos.ChatCustomerSummaryDto(
                        existing.senderId(), existing.senderName(), existing.unreadCount() + unreadDelta
                ));
            }
        }
        return new ArrayList<>(grouped.values());
    }

    @Transactional
    public List<AdminAndChatDtos.ChatMessagePayload> getAdminConversationAndMarkRead(Long customerId) {
        List<ChatMessage> messages = chatRepository.findConversationWithCustomer(customerId, String.valueOf(customerId));
        chatRepository.markCustomerMessagesAsRead(customerId);
        return messages.stream().map(mapper::toChatPayload).toList();
    }
}
