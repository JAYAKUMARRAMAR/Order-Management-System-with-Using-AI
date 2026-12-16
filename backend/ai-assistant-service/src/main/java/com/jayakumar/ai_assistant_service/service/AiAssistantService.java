package com.jayakumar.ai_assistant_service.service;

import com.jayakumar.ai_assistant_service.dto.AiAssistantRequest;
import com.jayakumar.ai_assistant_service.dto.AiAssistantResponse;

public interface AiAssistantService {

    AiAssistantResponse execute(AiAssistantRequest request);
}
