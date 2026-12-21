package vn.edu.chatbotservice.dto;

import lombok.Builder;
import lombok.Data;
import vn.edu.chatbotservice.entity.KnowledgeRule;

@Data
@Builder
public class KnowledgeRuleResponse {
    private Long id;
    private String title;
    private String content;

    public static KnowledgeRuleResponse fromEntity(KnowledgeRule rule) {
        return KnowledgeRuleResponse.builder()
                .id(rule.getId())
                .title(rule.getTitle())
                .content(rule.getContent())
                .build();
    }
}
