package vn.edu.shipmentservice.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;
import lombok.Data;
import vn.edu.shipmentservice.entity.Voucher;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
public class VoucherResponse {
    private Long id;
    private String code;
    private BigDecimal discountAmount;
    private Integer usageLimit;
    private Integer usedCount;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime validUntil;
    private Boolean isActive;

    public static VoucherResponse fromEntity(Voucher v) {
        return VoucherResponse.builder()
                .id(v.getId())
                .code(v.getCode())
                .discountAmount(v.getDiscountAmount())
                .usageLimit(v.getUsageLimit())
                .usedCount(v.getUsedCount())
                .validUntil(v.getValidUntil())
                .isActive(v.getIsActive())
                .build();
    }
}
