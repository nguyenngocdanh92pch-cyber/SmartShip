package vn.edu.shipmentservice.dto;

import lombok.Builder;
import lombok.Data;
import vn.edu.shipmentservice.entity.WalletTransaction;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class WalletResponse {
    private BigDecimal balance;
    private List<WalletTransactionResponse> history;

    @Data
    @Builder
    public static class WalletTransactionResponse {
        private Long id;
        private Long shipmentId;
        private String type;
        private BigDecimal amount;
        private String description;
        private LocalDateTime createdAt;

        public static WalletTransactionResponse fromEntity(WalletTransaction tx) {
            return WalletTransactionResponse.builder()
                    .id(tx.getId())
                    .shipmentId(tx.getShipmentId())
                    .type(tx.getType())
                    .amount(tx.getAmount())
                    .description(tx.getDescription())
                    .createdAt(tx.getCreatedAt())
                    .build();
        }
    }
}
