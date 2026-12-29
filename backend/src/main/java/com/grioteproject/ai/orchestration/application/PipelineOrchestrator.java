package com.grioteproject.ai.orchestration.application;

import com.grioteproject.ai.intelligence.context.ContextAssembler;
import com.grioteproject.ai.intelligence.context.ContextWindow;
import com.grioteproject.ai.intelligence.context.HistoryTurn;
import com.grioteproject.ai.intelligence.intent.Intent;
import com.grioteproject.ai.intelligence.intent.IntentClassifier;
import com.grioteproject.ai.intelligence.llm.FinishReason;
import com.grioteproject.ai.intelligence.llm.LlmCompletion;
import com.grioteproject.ai.intelligence.llm.LlmGateway;
import com.grioteproject.ai.intelligence.llm.LlmMessage;
import com.grioteproject.ai.intelligence.llm.LlmRequest;
import com.grioteproject.ai.intelligence.llm.LlmTokenListener;
import com.grioteproject.ai.intelligence.llm.LlmUnavailableException;
import com.grioteproject.ai.intelligence.prompt.ComposedPrompt;
import com.grioteproject.ai.intelligence.prompt.PromptComposer;
import com.grioteproject.ai.intelligence.prompt.PromptProfile;
import com.grioteproject.ai.intelligence.prompt.PromptRepository;
import com.grioteproject.ai.intelligence.retrieval.KnowledgeRetriever;
import com.grioteproject.ai.intelligence.retrieval.Passage;
import com.grioteproject.ai.intelligence.retrieval.RetrievalQuery;
import com.grioteproject.ai.intelligence.retrieval.RetrievalResult;
import com.grioteproject.ai.intelligence.validation.ResponseValidator;
import com.grioteproject.ai.intelligence.validation.ValidationInput;
import com.grioteproject.ai.intelligence.validation.Verdict;
import com.grioteproject.ai.intelligence.validation.Violation;
import com.grioteproject.ai.orchestration.AiOrchestrator;
import com.grioteproject.ai.orchestration.AnswerEvent;
import com.grioteproject.ai.orchestration.AnswerResult;
import com.grioteproject.ai.orchestration.AnswerSink;
import com.grioteproject.ai.orchestration.AnswerTrace;
import com.grioteproject.ai.orchestration.Outcome;
import com.grioteproject.ai.orchestration.PipelineTelemetry;
import com.grioteproject.ai.orchestration.ResearchTask;
import com.grioteproject.ai.orchestration.SourceRef;
import com.grioteproject.ai.orchestration.Speaker;
import com.grioteproject.ai.orchestration.Turn;
import com.grioteproject.ai.orchestration.domain.Budget;
import com.grioteproject.ai.orchestration.domain.GuardDecision;
import com.grioteproject.ai.orchestration.domain.InputGuard;
import com.grioteproject.ai.orchestration.domain.Messages;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * The pipeline of the dossier, section 6: input check, intent, context, retrieval when the intent
 * needs it, prompt, streamed generation, validation, one rewrite, then a reasoned refusal.
 *
 * <p>It is a fixed workflow, not a free agent loop: the routing of Adaptive-RAG (Jeong et al.,
 * 2024) decides retrieval, the generate-check-rewrite loop is Self-Refine (Madaan et al., 2023)
 * with external rather than self-generated feedback, as in Reflexion (Shinn et al., 2023). A
 * ReAct agent (Yao et al., 2023) choosing its own tools is the place the workflows of Evolution 2
 * take, behind this same interface. docs/references.md explains each choice.
 */
public class PipelineOrchestrator implements AiOrchestrator {

    private final InputGuard guard;
    private final IntentClassifier intents;
    private final ContextAssembler contexts;
    private final KnowledgeRetriever retriever;
    private final PromptRepository prompts;
    private final PromptComposer composer;
    private final LlmGateway llm;
    private final ResponseValidator validator;
    private final Budget budget;
    private final PipelineTelemetry telemetry;
    private final Clock clock;
    private final Supplier<String> canaries;

    public PipelineOrchestrator(InputGuard guard, IntentClassifier intents, ContextAssembler contexts,
                                KnowledgeRetriever retriever, PromptRepository prompts, PromptComposer composer,
                                LlmGateway llm, ResponseValidator validator, Budget budget,
                                PipelineTelemetry telemetry, Clock clock, Supplier<String> canaries) {
        this.guard = guard;
        this.intents = intents;
        this.contexts = contexts;
        this.retriever = retriever;
        this.prompts = prompts;
        this.composer = composer;
        this.llm = llm;
        this.validator = validator;
        this.budget = budget;
        this.telemetry = telemetry;
        this.clock = clock;
        this.canaries = canaries;
    }

    @Override
    public AnswerResult answer(ResearchTask task, AnswerSink sink) {
        Run run = new Run(task, sink, clock.instant());

        GuardDecision decision = run.step("guard", () -> guard.inspect(task.question()));
        if (!decision.accepted()) {
            return run.finish(Outcome.REFUSED_INPUT, decision.reason(), List.of());
        }

        Intent intent = run.step("intent", () -> intents.classify(task.question()));
        run.intent = intent.kind().name();

        ContextWindow context = run.step("context", () -> contexts.assemble(history(task.history()), budget.historyTokenBudget()));
        if (context.omittedTurns() > 0) {
            sink.emit(new AnswerEvent.Notice(AnswerEvent.NoticeCode.HISTORY_TRUNCATED, Messages.HISTORY_TRUNCATED));
        }

        List<Passage> passages = intent.needsSources() ? run.step("retrieval", () -> retrieve(run)) : List.of();

        String canary = canaries.get();
        PromptProfile profile = prompts.active();
        run.promptProfile = profile.id();
        ComposedPrompt prompt = run.step("prompt",
                () -> composer.compose(profile, intent, context, passages, task.question(), canary));
        List<SourceRef> sources = sourceRefs(prompt.sources());
        run.sourceIds = prompt.sources().stream().map(Passage::sourceId).toList();
        if (!sources.isEmpty()) {
            sink.emit(new AnswerEvent.SourcesFound(sources));
        }

        LlmRequest request = new LlmRequest(prompt.messages(), budget.maxOutputTokens(), budget.temperature());
        try {
            return generate(run, request, prompt, sources);
        } catch (LlmUnavailableException exception) {
            return run.finish(Outcome.FAILED, "", sources);
        }
    }

    private AnswerResult generate(Run run, LlmRequest firstRequest, ComposedPrompt prompt, List<SourceRef> sources) {
        LlmRequest request = firstRequest;
        while (true) {
            run.attempts++;
            LlmRequest current = request;
            StreamingListener listener = new StreamingListener(run);
            LlmCompletion completion = run.step("generation", () -> llm.generate(current, listener));
            run.account(completion);
            if (completion.finishReason() == FinishReason.CANCELLED || run.sink.cancelled()) {
                return run.finish(Outcome.STOPPED, completion.text(), sources);
            }

            Verdict verdict = run.step("validation",
                    () -> validator.validate(new ValidationInput(completion.text(),
                            prompt.sources().stream().map(Passage::excerpt).toList(), prompt.canary())));
            if (verdict.isConform()) {
                run.citations = verdict.citations().citations();
                run.supportedCitations = verdict.citations().supported();
                if (completion.finishReason() == FinishReason.LENGTH) {
                    run.sink.emit(new AnswerEvent.Notice(AnswerEvent.NoticeCode.ANSWER_TRUNCATED, Messages.ANSWER_TRUNCATED));
                }
                return run.finish(Outcome.ANSWERED, completion.text(), sources);
            }

            verdict.violations().forEach(violation -> run.violations.add(violation.code().name()));
            // Text already streamed is withdrawn in every case: the user never keeps an unchecked answer.
            run.sink.emit(new AnswerEvent.Retracted(Messages.RETRACTED));
            if (run.attempts >= budget.maxAttempts()) {
                return run.finish(Outcome.REFUSED_OUTPUT, Messages.REFUSED_OUTPUT, List.of());
            }
            String feedback = String.join(" ", verdict.violations().stream().map(Violation::feedback).toList());
            request = request.followedBy(LlmMessage.assistant(completion.text()), LlmMessage.user(Messages.rewriteRequest(feedback)));
        }
    }

    private List<Passage> retrieve(Run run) {
        RetrievalResult result = retriever.retrieve(new RetrievalQuery(run.task.question(), run.task.subject(), budget.retrievalLimit()));
        run.retrievalStatus = result.status().name();
        switch (result.status()) {
            case UNAVAILABLE -> run.sink.emit(new AnswerEvent.Notice(AnswerEvent.NoticeCode.SOURCES_UNAVAILABLE, Messages.SOURCES_UNAVAILABLE));
            case NO_MATCH -> run.sink.emit(new AnswerEvent.Notice(AnswerEvent.NoticeCode.NO_MATCHING_SOURCES, Messages.NO_MATCHING_SOURCES));
            case FOUND -> {
            }
        }
        return result.passages();
    }

    private static List<HistoryTurn> history(List<Turn> turns) {
        return turns.stream()
                .map(turn -> new HistoryTurn(
                        turn.speaker() == Speaker.USER
                                ? com.grioteproject.ai.intelligence.context.Speaker.USER
                                : com.grioteproject.ai.intelligence.context.Speaker.ASSISTANT,
                        turn.text()))
                .toList();
    }

    private static List<SourceRef> sourceRefs(List<Passage> sources) {
        return IntStream.range(0, sources.size())
                .mapToObj(index -> {
                    Passage passage = sources.get(index);
                    return new SourceRef(index + 1, passage.sourceId(), passage.title(), passage.locator(), passage.url());
                })
                .toList();
    }

    /** Forwards tokens to the user, notes when the first one came, stops generation when they leave. */
    private final class StreamingListener implements LlmTokenListener {

        private final Run run;

        StreamingListener(Run run) {
            this.run = run;
        }

        @Override
        public void onToken(String text) {
            if (run.firstTokenAt == null) {
                run.firstTokenAt = clock.instant();
            }
            run.sink.emit(new AnswerEvent.TextDelta(text));
        }

        @Override
        public boolean cancelled() {
            return run.sink.cancelled();
        }
    }

    /** The state of one answer while it is produced: what the trace will say. */
    private final class Run {

        final ResearchTask task;
        final AnswerSink sink;
        final Instant startedAt;
        // Of the first attempt: what the user waits for, even when that attempt is later rewritten.
        Instant firstTokenAt;
        String intent;
        String model;
        String promptProfile = "none";
        String retrievalStatus = "SKIPPED";
        List<String> sourceIds = List.of();
        final List<String> violations = new ArrayList<>();
        int attempts;
        int tokensIn;
        int tokensOut;
        boolean tokensEstimated;
        int citations;
        int supportedCitations;

        Run(ResearchTask task, AnswerSink sink, Instant startedAt) {
            this.task = task;
            this.sink = sink;
            this.startedAt = startedAt;
        }

        <T> T step(String name, Supplier<T> work) {
            Instant start = clock.instant();
            try {
                return work.get();
            } finally {
                telemetry.stepCompleted(name, Duration.between(start, clock.instant()));
            }
        }

        void account(LlmCompletion completion) {
            model = completion.model();
            tokensIn += completion.usage().input();
            tokensOut += completion.usage().output();
            tokensEstimated |= completion.usage().estimated();
        }

        AnswerResult finish(Outcome outcome, String text, List<SourceRef> sources) {
            Duration total = Duration.between(startedAt, clock.instant());
            Long firstToken = firstTokenAt == null ? null : Duration.between(startedAt, firstTokenAt).toMillis();
            AnswerTrace trace = new AnswerTrace(task.correlationId(), outcome, intent, model, promptProfile, retrievalStatus,
                    sourceIds, attempts, violations, total.toMillis(), firstToken, tokensIn, tokensOut, tokensEstimated,
                    citations, supportedCitations);
            telemetry.answerCompleted(trace);
            return new AnswerResult(outcome, text, sources, trace);
        }
    }
}
