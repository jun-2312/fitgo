package com.gs.fitgo.feedback.application;

import com.gs.fitgo.common.api.dto.FeedbackDTO;
import com.gs.fitgo.common.api.dto.QuestionDTO;
import com.gs.fitgo.common.api.dto.ReplyDTO;

/** M-06 写操作唯一入口：API-23 / 24 / 25。 */
public interface FeedbackCommandService {
    Long post(Long operatorId, String role, FeedbackDTO dto);
    Long ask(Long studentId, QuestionDTO dto);
    Long reply(Long coachId, Long questionId, ReplyDTO dto);
}
