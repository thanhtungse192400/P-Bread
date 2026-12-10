package com.pbread.module.ledger.dto.response;

import com.pbread.common.constant.FundType;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Getter
@Builder
public class FundResponse {

    private final UUID id;
    private final String code;
    private final String name;
    private final FundType fundType;
    private final UUID channelId;
    private final String channelName;
    private final BigDecimal balance;
    private final boolean active;
    private final Instant updatedAt;
}
