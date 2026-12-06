package com.daktariassist.web;

import com.daktariassist.ai.AiClient;
import com.daktariassist.analysis.AnalysisResponse;
import com.daktariassist.analysis.AnalysisService;
import com.daktariassist.analysis.FollowupRequest;
import com.daktariassist.analysis.FollowupResponse;
import com.daktariassist.clinical.CaseRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class AnalysisController {

    private final AnalysisService analysis;
    private final AiClient ai;

    public AnalysisController(AnalysisService analysis, AiClient ai) {
        this.analysis = analysis;
        this.ai = ai;
    }

    /** Rule-based early-warning checks plus the AI second opinion. */
    @PostMapping("/analyse")
    public AnalysisResponse analyse(@Valid @RequestBody CaseRequest request) {
        return analysis.analyse(request);
    }

    /** A follow-up question about a case already analysed. */
    @PostMapping("/followup")
    public FollowupResponse followup(@Valid @RequestBody FollowupRequest request) {
        return analysis.followup(request);
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of(
                "status", "UP",
                "aiConfigured", ai.isConfigured(),
                "model", ai.modelName());
    }
}
