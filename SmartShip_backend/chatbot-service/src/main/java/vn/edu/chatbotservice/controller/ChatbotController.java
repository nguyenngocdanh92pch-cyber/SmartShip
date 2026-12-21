package vn.edu.chatbotservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.chatbotservice.dto.ChatAskRequest;
import vn.edu.chatbotservice.dto.ChatMessageDto;
import vn.edu.chatbotservice.dto.KnowledgeRuleRequest;
import vn.edu.chatbotservice.dto.KnowledgeRuleResponse;
import vn.edu.chatbotservice.security.SmartShipPrincipal;
import vn.edu.chatbotservice.service.ChatbotService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/chatbot")
@RequiredArgsConstructor
public class ChatbotController {

    private final ChatbotService chatbotService;

    @PostMapping("/ask")
    public ResponseEntity<Map<String, String>> askChatbot(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @Valid @RequestBody ChatAskRequest request) {
        String reply = chatbotService.askQuestion(principal.userId(), request.getMessage());
        return ResponseEntity.ok(Map.of("reply", reply));
    }

    @GetMapping("/history/me")
    public ResponseEntity<List<ChatMessageDto>> getMyHistory(
            @AuthenticationPrincipal SmartShipPrincipal principal) {
        return ResponseEntity.ok(chatbotService.getChatHistory(principal.userId()));
    }

    @GetMapping("/history/{userId}")
    public ResponseEntity<List<ChatMessageDto>> getHistory(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @PathVariable Long userId) {
        if (!principal.isAdmin() && !principal.userId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem lịch sử trò chuyện của người khác");
        }
        return ResponseEntity.ok(chatbotService.getChatHistory(userId));
    }

    @GetMapping("/knowledge")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<KnowledgeRuleResponse>> getAllKnowledge() {
        return ResponseEntity.ok(chatbotService.getAllRules());
    }

    @PostMapping("/knowledge")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<KnowledgeRuleResponse> addKnowledge(@Valid @RequestBody KnowledgeRuleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(chatbotService.addRule(request));
    }

    @PutMapping("/knowledge/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<KnowledgeRuleResponse> updateKnowledge(
            @PathVariable Long id,
            @Valid @RequestBody KnowledgeRuleRequest request) {
        return ResponseEntity.ok(chatbotService.updateRule(id, request));
    }

    @DeleteMapping("/knowledge/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> deleteKnowledge(@PathVariable Long id) {
        chatbotService.deleteRule(id);
        return ResponseEntity.ok(Map.of("message", "Đã xóa quy tắc tri thức thành công"));
    }
}
