package com.daktariassist.web;

import com.daktariassist.ai.AiClient;
import com.daktariassist.analysis.AnalysisResponse;
import com.daktariassist.analysis.AnalysisService;
import com.daktariassist.analysis.ChatRequest;
import com.daktariassist.analysis.FollowupRequest;
import com.daktariassist.analysis.FollowupResponse;
import com.daktariassist.clinical.CaseRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AnalysisController {

    private final AnalysisService analysis;
    private final AiClient ai;
    private final BuildProperties build;

    public AnalysisController(AnalysisService analysis, AiClient ai, ObjectProvider<BuildProperties> build) {
        this.analysis = analysis;
        this.ai = ai;
        this.build = build.getIfAvailable();
    }

    /** Rule-based early-warning checks plus the AI second opinion. */
    @PostMapping("/analyse")
    public AnalysisResponse analyse(@Valid @RequestBody CaseRequest request) {
        return analysis.analyse(request);
    }

    /** Free-text chat: describe a patient or ask a question without filling in the case form. */
    @PostMapping("/chat")
    public FollowupResponse chat(@Valid @RequestBody ChatRequest request) {
        return analysis.chat(request);
    }

    /** A follow-up question about a case already analysed. */
    @PostMapping("/followup")
    public FollowupResponse followup(@Valid @RequestBody FollowupRequest request) {
        return analysis.followup(request);
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", "UP");
        out.put("aiConfigured", ai.isConfigured());
        out.put("model", ai.modelName());
        if (build != null) {
            out.put("version", build.getVersion());
            out.put("built", build.getTime());
        }
        return out;
    }
}
