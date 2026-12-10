package com.daktariassist.analysis;

import com.daktariassist.ai.AiClient;
import com.daktariassist.ai.AiResponseParser;
import com.daktariassist.ai.AiUnavailableException;
import com.daktariassist.ai.ChatMessage;
import com.daktariassist.ai.ClinicalTextGuard;
import com.daktariassist.ai.PromptBuilder;
import com.daktariassist.clinical.CaseRequest;
import com.daktariassist.clinical.EarlyWarning;
import com.daktariassist.clinical.EarlyWarningService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class AnalysisService {

    private static final Logger log = LoggerFactory.getLogger(AnalysisService.class);
    private static final int MAX_ANSWER = 2000;
    private static final int MAX_CHAT_ANSWER = 3000;

    private final EarlyWarningService earlyWarning;
    private final AiClient ai;
    private final PromptBuilder prompts;
    private final AiResponseParser parser;

    public AnalysisService(EarlyWarningService earlyWarning, AiClient ai, PromptBuilder prompts, AiResponseParser parser) {
        this.earlyWarning = earlyWarning;
        this.ai = ai;
        this.prompts = prompts;
        this.parser = parser;
    }

    /** Always returns the rule-based assessment; adds the AI opinion when the AI is reachable. */
    public AnalysisResponse analyse(CaseRequest request) {
        EarlyWarning ew = earlyWarning.assess(request);
        Opinion opinion = null;
        String error = null;
        long started = System.nanoTime();
        try {
            String reply = ai.complete(List.of(
                    ChatMessage.system(PromptBuilder.ANALYSIS_SYSTEM_PROMPT),
                    ChatMessage.user(prompts.analysisUserMessage(request, ew))), true);
            opinion = parser.parse(reply);
        } catch (AiUnavailableException e) {
            error = e.getMessage();
        }
        // Log timing only: never log patient details
        log.info("Analysis finished in {} ms (ai={})", (System.nanoTime() - started) / 1_000_000, opinion != null);
        return new AnalysisResponse(ew, opinion, error, ai.modelName(), Instant.now(), AnalysisResponse.DISCLAIMER);
    }

    private static final Pattern DOSE_QUESTION = Pattern.compile(
            "\\b(dose|doses|dosage|dosing|how much|how many|mg|ml|per kg|/kg|regimen|units)\\b",
            Pattern.CASE_INSENSITIVE);

    static boolean asksForDose(String question) {
        return question != null && DOSE_QUESTION.matcher(question).find();
    }

    public FollowupResponse followup(FollowupRequest request) {
        EarlyWarning ew = earlyWarning.assess(request.caseData());
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(ChatMessage.system(PromptBuilder.FOLLOWUP_SYSTEM_PROMPT));
        messages.add(ChatMessage.user(prompts.followupContext(request.caseData(), ew, request.previousOpinion())));
        messages.add(ChatMessage.assistant("Understood. What would you like to know about this patient?"));
        for (ChatTurn turn : request.historyOrEmpty()) {
            messages.add(new ChatMessage(turn.role(), turn.content()));
        }
        messages.add(ChatMessage.user(questionMessage(request.question())));
        return new FollowupResponse(clip(ClinicalTextGuard.clean(ai.complete(messages, false)), MAX_ANSWER), ai.modelName());
    }

    /** Free-text chat with no case form, for problems that don't fit the structured observations. */
    public FollowupResponse chat(ChatRequest request) {
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(ChatMessage.system(PromptBuilder.CHAT_SYSTEM_PROMPT));
        for (ChatTurn turn : request.historyOrEmpty()) {
            messages.add("user".equals(turn.role())
                    ? ChatMessage.user("<question>" + PromptBuilder.safeText(turn.content()) + "</question>")
                    : ChatMessage.assistant(turn.content()));
        }
        messages.add(ChatMessage.user(questionMessage(request.message())));
        long started = System.nanoTime();
        String answer = clip(ClinicalTextGuard.clean(ai.complete(messages, false)), MAX_CHAT_ANSWER);
        // Log timing only: never log what the clinician wrote
        log.info("Chat reply in {} ms (turns={})", (System.nanoTime() - started) / 1_000_000, request.historyOrEmpty().size());
        return new FollowupResponse(answer, ai.modelName());
    }

    private static String questionMessage(String text) {
        String question = "<question>" + PromptBuilder.safeText(text) + "</question>";
        if (asksForDose(text)) {
            question += "\n(This asks about dosing. Do not write any number with a unit. Say that the dose, volume and "
                    + "frequency must be taken from the Kenya Ministry of Health guideline or the facility protocol, "
                    + "then give everything else that is useful: which drug or fluid, route, urgency and monitoring.)";
        }
        return question;
    }

    private static String clip(String answer, int max) {
        return answer.length() > max ? answer.substring(0, max - 1) + "…" : answer;
    }
}
