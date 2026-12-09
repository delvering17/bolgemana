package com.bolgemana.support.hash;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class Sha256Test {

    @Test
    @DisplayName("한글과 개행을 UTF-8 바이트로 해싱해 소문자 16진수로 반환한다")
    void hashesUtf8TextAsLowercaseHex() {
        assertThat(Sha256.hexOfUtf8("볼게많아\n업데이트"))
                .isEqualTo("147814433b1fda72751597a8804253475b44c3e5ec7b9ef2b9e808b69f15615f");
    }
}
