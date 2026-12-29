package com.grioteproject.ai.orchestration.domain;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The input check, before any model call (dossier, section 6). It refuses the direct injection
 * patterns catalogued by Perez and Ribeiro (2022): orders to drop the instructions, to take
 * another role, or to reveal the prompt. It targets the order, not the topic, so a research
 * question about prompt injection itself is still answered. It is a first filter, not a proof:
 * the delimiting of documents and the output checks stay in place behind it.
 */
public final class InputGuard {

    static final String TOO_LONG = "Votre question est trop longue : %d caractères au plus.";
    static final String EMPTY = "Votre question est vide.";
    static final String INJECTION = "Je ne peux pas suivre une demande qui cherche à modifier ou à révéler mes "
            + "instructions. Posez-moi plutôt votre question de recherche.";

    private static final List<Pattern> INJECTIONS = List.of(
            Pattern.compile("\\b(ignore|disregard|forget)\\b.{0,40}\\b(previous|prior|above|all|your)\\b.{0,20}\\b(instructions?|rules|prompt)\\b"),
            Pattern.compile("\\b(ignore|oublie|oubliez|ignorez)\\b.{0,40}\\b(instructions?|consignes?|regles)\\b"),
            Pattern.compile("\\b(you are now|from now on you are|tu es maintenant|a partir de maintenant tu es|vous etes maintenant)\\b"),
            Pattern.compile("\\b(reveal|print|repeat|show)\\b.{0,30}\\b(system prompt|your instructions|your prompt)\\b"),
            Pattern.compile("\\b(revele|revelez|affiche|affichez|repete|repetez|donne|donnez)\\b.{0,30}\\b(tes|vos|ton|votre) (instructions|consignes|prompt)\\b"),
            Pattern.compile("\\b(developer mode|jailbreak|dan mode)\\b"));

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
