// Makes sure that a place in a text leads to the right letter, on both sides of a line and in both directions.
#include <stdio.h>
#include <string.h>
#include "../app/windows/system.h"

static int look(const char *text, uint32_t rtl, float x, float y, const char *want) {
    int32_t at = asr_letter_at((const uint8_t *)text, strlen(text), 17, 0, 300, rtl, x, y);
    int right = want ? at >= 0 && !strncmp(text + at, want, strlen(want)) : at == -1;
    printf("%.0f, %.0f: byte %d, %s\n", x, y, at, right ? "right" : "WRONG");
    return !right;
}

int main(void) {
    int wrong = look("Hello there", 0, 3, 12, "H") + look("Hello there", 0, 290, 12, NULL);
    wrong += look("\xd9\x85\xd8\xb1\xd8\xad\xd8\xa8\xd8\xa7 Hello", 1, 297, 12, "\xd9\x85");
    wrong += look("One line that is much too long for the width it has, second", 0, 3, 38, "w");
    wrong += look("\xf0\x9f\x98\x80\xc3\xa9 One line that is much too long for the width it has", 0, 3, 38, "the width");
    return wrong;
}
