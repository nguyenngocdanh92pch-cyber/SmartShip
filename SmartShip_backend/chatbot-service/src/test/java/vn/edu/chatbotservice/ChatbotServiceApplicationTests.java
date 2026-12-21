package vn.edu.chatbotservice;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.chatbotservice.dto.KnowledgeRuleRequest;
import vn.edu.chatbotservice.dto.KnowledgeRuleResponse;
import vn.edu.chatbotservice.entity.KnowledgeRule;
import vn.edu.chatbotservice.repository.KnowledgeRuleRepository;
import vn.edu.chatbotservice.service.impl.ChatbotServiceImpl;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatbotServiceApplicationTests {

    @Mock private ChatClient.Builder chatClientBuilder;
    @Mock private ChatClient chatClient;
    @Mock private ChatClient.ChatClientRequestSpec requestSpec;
    @Mock private ChatClient.CallResponseSpec callResponseSpec;
    @Mock private VectorStore vectorStore;
    @Mock private KnowledgeRuleRepository ruleRepository;
    @Mock private JdbcTemplate jdbcTemplate;
    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ListOperations<String, String> listOps;

    private ChatbotServiceImpl chatbotService;

    @BeforeEach
    void setUp() {
        when(chatClientBuilder.build()).thenReturn(chatClient);
        chatbotService = new ChatbotServiceImpl(
                chatClientBuilder, vectorStore, ruleRepository, jdbcTemplate, redisTemplate, new ObjectMapper());
    }

    @Test
    void askQuestion_shouldTrimRedisHistoryAndSaveOnlyAfterLlmSucceeds() {
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(new Document("Giá cơ bản là 20.000đ cho km đầu.")));
        when(redisTemplate.opsForList()).thenReturn(listOps);
        when(listOps.range("chat:history:5", -6, -1)).thenReturn(List.of());
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callResponseSpec);
        when(callResponseSpec.content()).thenReturn("Giá cước tối thiểu là 20.000đ ạ.");

        String reply = chatbotService.askQuestion(5L, "Giá cước thế nào?");

        assertThat(reply).contains("20.000đ");
        verify(listOps, times(2)).rightPush(eq("chat:history:5"), anyString());
        verify(listOps, times(2)).trim("chat:history:5", -50, -1);
    }

    @Test
    void addUpdateDeleteRule_shouldSyncDbAndVectorStoreAndThrow404OnMissingId() {
        when(ruleRepository.save(any(KnowledgeRule.class))).thenAnswer(inv -> {
            KnowledgeRule r = inv.getArgument(0);
            if (r.getId() == null) r.setId(1L);
            return r;
        });

        KnowledgeRuleResponse added = chatbotService.addRule(new KnowledgeRuleRequest("Phí ship", "Tối thiểu 20.000đ"));
        assertThat(added.getId()).isEqualTo(1L);
        verify(vectorStore, times(1)).add(anyList());

        when(ruleRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> chatbotService.updateRule(999L, new KnowledgeRuleRequest("A", "B")))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.NOT_FOUND);

        when(ruleRepository.existsById(1L)).thenReturn(true);
        chatbotService.deleteRule(1L);
        verify(ruleRepository).deleteById(1L);
        verify(jdbcTemplate).update(contains("DELETE FROM vector_store"), eq("1"));
    }
}
