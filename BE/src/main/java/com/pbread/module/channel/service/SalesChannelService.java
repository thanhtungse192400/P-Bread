package com.pbread.module.channel.service;

import com.pbread.module.channel.dto.request.CreateSalesChannelRequest;
import com.pbread.module.channel.dto.request.UpdateSalesChannelRequest;
import com.pbread.module.channel.dto.response.SalesChannelResponse;

import java.util.List;
import java.util.UUID;

public interface SalesChannelService {

    List<SalesChannelResponse> listChannels(Boolean activeOnly);

    SalesChannelResponse getById(UUID id);

    SalesChannelResponse create(CreateSalesChannelRequest request);

    SalesChannelResponse update(UUID id, UpdateSalesChannelRequest request);
}
