package com.addf.backend.armature.help.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class EnglishStemmerTest {

    @Test
    void theFormsOfAWordMeet() {
        assertThat(EnglishStemmer.stem("share")).isEqualTo(EnglishStemmer.stem("sharing"))
                .isEqualTo(EnglishStemmer.stem("shared")).isEqualTo(EnglishStemmer.stem("shares"));
        assertThat(EnglishStemmer.stem("locked")).isEqualTo(EnglishStemmer.stem("lock"));
        assertThat(EnglishStemmer.stem("stopped")).isEqualTo(EnglishStemmer.stem("stop"));
        assertThat(EnglishStemmer.stem("libraries")).isEqualTo(EnglishStemmer.stem("library"));
        assertThat(EnglishStemmer.stem("boards")).isEqualTo("board");
    }

    @Test
    void shortWordsNumbersAndWordsEndingInSsAreLeftAlone() {
        assertThat(EnglishStemmer.stem("use")).isEqualTo("use");
        assertThat(EnglishStemmer.stem("409")).isEqualTo("409");
        assertThat(EnglishStemmer.stem("access")).isEqualTo("access");
        assertThat(EnglishStemmer.stem("status")).isEqualTo("status");
    }
}
