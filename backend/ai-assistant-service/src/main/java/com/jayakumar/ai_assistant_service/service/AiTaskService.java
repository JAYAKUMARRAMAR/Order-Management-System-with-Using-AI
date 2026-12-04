package com.jayakumar.ai_assistant_service.service;

import com.jayakumar.ai_assistant_service.dto.AiTaskRequest;
import com.jayakumar.ai_assistant_service.dto.AiTaskResponse;

public interface AiTaskService {

    AiTaskResponse executeTask(AiTaskRequest request);
}
