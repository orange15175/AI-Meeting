package com.hewei.hzyjy.aimeeting.practice.api;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hewei.hzyjy.aimeeting.common.convention.annotation.CurrentUser;
import com.hewei.hzyjy.aimeeting.common.convention.context.UserContext;
import com.hewei.hzyjy.aimeeting.common.convention.result.Result;
import com.hewei.hzyjy.aimeeting.common.convention.result.Results;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.PracticeStartReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.req.WrongPracticeStartReqDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.PracticePassRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.PracticeSessionRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.PracticeUnknownRespDTO;
import com.hewei.hzyjy.aimeeting.practice.api.io.resp.WrongQuestionRespDTO;
import com.hewei.hzyjy.aimeeting.practice.service.PracticeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 刷题中心 - 刷题与错题本接口。
 *
 * <p>轮次创建后顺序固定，页面刷新只调用 current 恢复进度，不会重新随机或重新计数。</p>
 */
@Validated
@RestController
@RequestMapping("/api/ai-meeting/v1/practice")
@RequiredArgsConstructor
public class PracticeController {

    private final PracticeService practiceService;

    @PostMapping("/sessions")
    public Result<PracticeSessionRespDTO> startRound(
            @Valid @RequestBody PracticeStartReqDTO requestParam,
            @CurrentUser UserContext currentUser) {
        return Results.success(practiceService.startRound(currentUser.getUserId(), requestParam));
    }

    @PostMapping("/sessions/from-wrong")
    public Result<PracticeSessionRespDTO> startWrongRound(
            @RequestBody(required = false) WrongPracticeStartReqDTO requestParam,
            @CurrentUser UserContext currentUser) {
        return Results.success(practiceService.startWrongRound(currentUser.getUserId(), requestParam));
    }

    /**
     * 当前未完成轮次；没有时 data 为 null，前端据此提示“暂无未完成的刷题”。
     */
    @GetMapping("/sessions/current")
    public Result<PracticeSessionRespDTO> currentRound(@CurrentUser UserContext currentUser) {
        return Results.success(practiceService.currentRound(currentUser.getUserId()));
    }

    /**
     * 回看本轮指定题目：下标小于当前进度时答案可见，仅用于“上一题”浏览。
     */
    @GetMapping("/sessions/{roundId}/questions/{index}")
    public Result<PracticeSessionRespDTO> viewQuestion(
            @PathVariable Long roundId,
            @PathVariable Integer index,
            @CurrentUser UserContext currentUser) {
        return Results.success(practiceService.viewQuestion(currentUser.getUserId(), roundId, index));
    }

    @PostMapping("/sessions/{roundId}/unknown")
    public Result<PracticeUnknownRespDTO> markUnknown(
            @PathVariable Long roundId,
            @CurrentUser UserContext currentUser) {
        return Results.success(practiceService.markUnknown(currentUser.getUserId(), roundId));
    }

    @PostMapping("/sessions/{roundId}/pass")
    public Result<PracticePassRespDTO> markPass(
            @PathVariable Long roundId,
            @CurrentUser UserContext currentUser) {
        return Results.success(practiceService.markPass(currentUser.getUserId(), roundId));
    }

    @GetMapping("/wrong-questions")
    public Result<IPage<WrongQuestionRespDTO>> pageWrongQuestions(
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size,
            @CurrentUser UserContext currentUser) {
        return Results.success(practiceService.pageWrongQuestions(currentUser.getUserId(), current, size));
    }
}
