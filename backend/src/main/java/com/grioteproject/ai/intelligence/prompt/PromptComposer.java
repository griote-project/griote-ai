package com.grioteproject.ai.intelligence.prompt;

import com.grioteproject.ai.intelligence.context.ContextWindow;
import com.grioteproject.ai.intelligence.context.HistoryTurn;
import com.grioteproject.ai.intelligence.context.Speaker;
import com.grioteproject.ai.intelligence.intent.Intent;
import com.grioteproject.ai.intelligence.llm.LlmMessage;
import com.grioteproject.ai.intelligence.retrieval.Passage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Builds the messages of a request from a profile, the history, the passages and the question.
 * Three published results shape it; docs/references.md details each one.
 * <ul>
 *   <li>Retrieved text is untrusted: it is delimited as data and its own markup is neutralised,
 *       the "delimiting" defence of Spotlighting (Hines et al., 2024) against indirect prompt
 *       injection (Greshake et al., 2023).</li>
 *   <li>Passages are numbered by relevance and the model must cite them as {@code [n]}, so every
 *       citation can be checked against what was actually provided (Gao et al., 2023, ALCE).</li>
 *   <li>The most relevant passages are placed at the start and the end of the block, where models
 *       use them best (Liu et al., 2024, "Lost in the Middle").</li>
 * </ul>
 */
public final class PromptComposer {

    static final String SOURCES_RULE = "Appuie-toi sur les documents fournis et cite-les sous la forme [n], "
            + "n étant le numéro du document. Ne cite aucun numéro qui ne figure pas parmi eux. "
            + "Si les documents ne suffisent pas, dis-le avant de compléter avec tes connaissances générales.";
    static final String NO_SOURCES_RULE = "Aucun document de Griote n'accompagne cette question : réponds avec tes "
            + "connaissances générales, sans aucune citation de la forme [n], et précise que ta réponse ne "
            + "s'appuie pas encore sur les travaux publiés sur Griote.";

    public ComposedPrompt compose(PromptProfile profile, Intent intent, ContextWindow context,
                                  List<Passage> passages, String question, String canary) {
        List<Passage> ranked = passages.stream().sorted(Comparator.comparingDouble(Passage::score).reversed()).toList();
        String system = profile.template()
                .replace("{{intent}}", intent.kind().description())
                .replace("{{sources_rule}}", ranked.isEmpty() ? NO_SOURCES_RULE : SOURCES_RULE)
                .replace("{{canary}}", canary);

        List<LlmMessage> messages = new ArrayList<>();
        messages.add(LlmMessage.system(system));
        for (HistoryTurn turn : context.turns()) {
            messages.add(turn.speaker() == Speaker.USER ? LlmMessage.user(turn.text()) : LlmMessage.assistant(turn.text()));
        }
        messages.add(LlmMessage.user(ranked.isEmpty() ? question : withSources(ranked, question)));
        return new ComposedPrompt(profile, messages, ranked, canary);
    }

    private static String withSources(List<Passage> ranked, String question) {
        StringBuilder block = new StringBuilder("<sources>\n");
        for (int position : edgesFirst(ranked.size())) {
            Passage passage = ranked.get(position);
            block.append("<document id=\"").append(position + 1)
                    .append("\" titre=\"").append(neutralise(passage.title())).append('"');
            if (passage.locator() != null) {
                block.append(" emplacement=\"").append(neutralise(passage.locator())).append('"');
            }
            block.append(">\n").append(neutralise(passage.excerpt())).append("\n</document>\n");
        }
        return block.append("</sources>\n\nQuestion : ").append(question).toString();
    }

    /**
     * Ranks laid out so that the best ones sit at both ends: 0, 2, 4 … 5, 3, 1 for six passages.
     */
    static List<Integer> edgesFirst(int count) {
        List<Integer> front = new ArrayList<>();
        List<Integer> back = new ArrayList<>();
        for (int rank = 0; rank < count; rank++) {
            (rank % 2 == 0 ? front : back).add(rank);
        }
        List<Integer> order = new ArrayList<>(front);
        for (int index = back.size() - 1; index >= 0; index--) {
            order.add(back.get(index));
        }
        return order;
    }

    /** A document cannot close its own delimiter or open a new one. */
    static String neutralise(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
