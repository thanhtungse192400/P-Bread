package com.pbread.module.channel.validation;

import com.pbread.module.channel.dto.request.CreateSalesChannelRequest;
import com.pbread.module.channel.dto.request.UpdateSalesChannelRequest;
import com.pbread.module.channel.entity.SalesChannel;

import java.util.UUID;

public interface ChannelValidation {

    String validateCreateChannel(CreateSalesChannelRequest request);

    SalesChannel validateUpdateChannel(UUID channelId, UpdateSalesChannelRequest request);

    SalesChannel validateGetChannel(UUID channelId);
}
