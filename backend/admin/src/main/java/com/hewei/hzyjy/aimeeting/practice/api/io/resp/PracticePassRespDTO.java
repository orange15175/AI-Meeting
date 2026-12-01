package com.hewei.hzyjy.aimeeting.practice.api.io.resp;

import lombok.Data;

/**
 * 「过」的返回：如果本轮还有下一题，session 里带回下一题。
 */
@Data
public class PracticePassRespDTO {

    private Long passedQuestionId;

    /**
     * true 表示本轮已经刷完，未完成进度已清理。
     */
    private Boolean finished;

    private PracticeSessionRespDTO session;
}
