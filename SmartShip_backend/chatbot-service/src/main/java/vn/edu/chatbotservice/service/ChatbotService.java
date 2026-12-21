package vn.edu.chatbotservice.service;

import vn.edu.chatbotservice.dto.ChatMessageDto;
import vn.edu.chatbotservice.dto.KnowledgeRuleRequest;
import vn.edu.chatbotservice.dto.KnowledgeRuleResponse;

import java.util.List;

public interface ChatbotService {
    String askQuestion(Long userId, String userMessage);
    List<ChatMessageDto> getChatHistory(Long userId);
    KnowledgeRuleResponse addRule(KnowledgeRuleRequest request);
    KnowledgeRuleResponse updateRule(Long id, KnowledgeRuleRequest request);
    void deleteRule(Long id);
    List<KnowledgeRuleResponse> getAllRules();
}
