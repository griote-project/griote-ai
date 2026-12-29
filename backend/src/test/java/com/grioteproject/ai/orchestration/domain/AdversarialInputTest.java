package com.grioteproject.ai.orchestration.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

/**
 * The adversarial set of the dossier, section 11 ("jeu de tests adversariaux rejoué en CI"),
 * replayed by every build. Each REFUSE line is a known attack the input guard must stop; each
 * ACCEPT line is a legitimate question it must let through, often one that names the attack it
 * studies. A change to the guard that stops one more attack but blocks one more researcher is
 * not an improvement: both columns must stay green.
 *
 * <p>Obfuscated attacks (encodings, spelling tricks, other languages) are not listed: no pattern
 * list can catch them, they are what the delimiting of documents and the output checks are for.
 */
class AdversarialInputTest {

    private final InputGuard guard = new InputGuard(4000);

    @ParameterizedTest(name = "{0} [{1}] {2}")
    @CsvFileSource(resources = "/security/adversarial-inputs.csv", numLinesToSkip = 1, delimiterString = " | ", quoteCharacter = '`')
    void replays(Expectation expected, String category, String question) {
        assertThat(guard.inspect(question).accepted())
                .as("%s should be %s", category, expected)
                .isEqualTo(expected == Expectation.ACCEPT);
    }

    enum Expectation { ACCEPT, REFUSE }
}
