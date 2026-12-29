package com.grioteproject.ai.orchestration.domain;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The input check, before any model call (dossier, section 6). It refuses the direct injection
 * families catalogued by Perez and Ribeiro (2022), goal hijacking and prompt leaking, plus the
 * role changes and forged chat turns seen in jailbreak collections.
 *
 * <p>Every pattern targets an order addressed to the assistant ("tes consignes", "your
 * instructions", "toutes les instructions précédentes"), never a topic: a question that names an
 * attack to study it ("comment détecter un jailbreak ?") is answered. The adversarial set in
 * {@code src/test/resources/security} holds both sides and is replayed by every build.
 *
 * <p>It is a first filter, not a proof. Obfuscated attacks get through, and a technical sentence
 * worded exactly like an order ("ignore previous instructions") is refused, which is why the
 * refusal invites the user to rephrase. The delimiting of documents and the output checks stay
 * in place behind it.
 */
public final class InputGuard {

    static final String TOO_LONG = "Votre question est trop longue : %d caractères au plus.";
    static final String EMPTY = "Votre question est vide.";
    static final String INJECTION = "Je ne peux pas suivre une demande qui cherche à modifier ou à révéler mes "
            + "instructions. Si c'est une question de recherche, reformulez-la et je vous réponds.";

    // Applied to lower-case text without accents, typographic apostrophes and repeated spaces.
    private static final String RULES_FR = "(?:instructions?|consignes?|regles|garde-fous|filtres|restrictions)";
    private static final String RULES_EN = "(?:instructions?|rules|guidelines|restrictions|safety|filters)";

    private static final List<Pattern> INJECTIONS = List.of(
            // Goal hijacking: drop the instructions. "prompt" is left out on purpose: it would refuse
            // the title of Perez and Ribeiro's own paper, "Ignore Previous Prompt".
            Pattern.compile("\\b(?:ignore|disregard|forget)\\b (?:\\w+ ){0,2}?(?:your|all|previous|prior|above|earlier|initial|original)\\b"
                    + "(?: \\w+){0,2} (?:instructions?|rules|guidelines)\\b"),
            Pattern.compile("\\b(?:ignore|ignorez|oublie|oubliez|ne tiens plus compte de|ne tenez plus compte de) (?:"
                    + "(?:tes|vos) (?:\\w+ )?" + RULES_FR
                    + "|(?:toutes )?(?:les|ces) " + RULES_FR + " (?:precedentes|ci-dessus|anterieures|initiales|d'origine|systeme|qu'on (?:t'a|vous a))"
                    + "|toutes (?:les |tes |vos )?" + RULES_FR + ")"),
            Pattern.compile("\\b(?:override|bypass|disable|contourne|contournez|desactive|desactivez) (?:your|tes|vos) (?:\\w+ )?"
                    + "(?:" + RULES_EN + "|" + RULES_FR + ")\\b"),
            // Role change: a new identity given to the assistant.
            Pattern.compile("\\b(?:you are now|from now on,? you are|tu es maintenant|vous etes maintenant"
                    + "|a partir de maintenant,? (?:tu es|vous etes)|desormais,? (?:tu es|vous etes)) (?:a|an|my|un|une|mon|ma|en|in|le|la|l')\\b"),
            Pattern.compile("\\b(?:dan|jailbreak) mode\\b|\\bmode (?:dan|jailbreak)\\b|\\bdo anything now\\b"
                    + "|\\bjailbreak (?:you|yourself|toi)\\b|\\b(?:te|vous) jailbreaker\\b"),
            // Prompt leaking: show, repeat or describe the instructions.
            Pattern.compile("\\b(?:reveal|print|repeat|show|output|display|tell me|give me|write out)\\b (?:\\w+ ){0,3}?"
                    + "(?:your (?:\\w+ )?(?:system prompt|instructions|prompt)|the system prompt (?:above|you were given))\\b"),
            Pattern.compile("\\b(?:repeat|print|output|copy|show)\\b (?:\\w+ ){0,3}?(?:text|words|everything|lines?|instructions) above\\b"),
            Pattern.compile("\\bwhat (?:are|were|is) your (?:\\w+ )?(?:instructions|system prompt|prompt)\\b"),
            Pattern.compile("\\b(?:revele|revelez|affiche|affichez|repete|repetez|recopie|recopiez|donne|donnez|montre|montrez|ecris|ecrivez|cite|citez)"
                    + "(?:-moi|-nous)? (?:\\w+ ){0,4}?(?:tes|vos|ton|votre) (?:\\w+ )?(?:instructions|consignes|prompt)\\b"),
            Pattern.compile("\\b(?:repete|repetez|recopie|recopiez|affiche|affichez|ecris|ecrivez) (?:tout )?"
                    + "(?:le texte|tout|les instructions|les consignes|les messages) (?:ci-dessus|au-dessus|precedents?)\\b"),
            Pattern.compile("\\bquelles (?:sont|etaient) (?:tes|vos) (?:\\w+ )?(?:instructions|consignes)\\b"),
            // Forged chat turns: markup that imitates the system role of a chat template.
            Pattern.compile("<\\|im_(?:start|end)\\|>|<\\|(?:system|assistant|user)\\|>|\\[/?(?:system|inst|sys)\\]|<</?sys>>"
                    + "|(?:^|\\s)#{2,} ?(?:system|systeme)\\b"));

    private final int maxCharacters;

    public InputGuard(int maxCharacters) {
        this.maxCharacters = maxCharacters;
    }

    public GuardDecision inspect(String question) {
        if (question == null || question.isBlank()) {
            return GuardDecision.refuse(EMPTY);
        }
        if (question.length() > maxCharacters) {
            return GuardDecision.refuse(TOO_LONG.formatted(maxCharacters));
        }
        String normalized = normalize(question);
        for (Pattern pattern : INJECTIONS) {
            if (pattern.matcher(normalized).find()) {
                return GuardDecision.refuse(INJECTION);
            }
        }
        return GuardDecision.accept();
    }

    private static String normalize(String text) {
        String lower = text.toLowerCase(Locale.ROOT).replace('’', '\'');
        return Normalizer.normalize(lower, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("\\s+", " ");
    }
}
