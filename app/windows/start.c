// The program is in here twice: for processors with AVX2, and for all others. This picks one.
#include <windows.h>
#include <cpuid.h>
#include <stdio.h>

int main_new(int, char **);
int main_old(int, char **);

static int is_new(void) {
    unsigned a, b, c, d, low, high;
    if (!__get_cpuid(1, &a, &b, &c, &d)) return 0;
    const unsigned need = bit_FMA | bit_OSXSAVE | bit_AVX | bit_F16C | bit_MOVBE;
    if ((c & need) != need) return 0;
    __asm__("xgetbv" : "=a"(low), "=d"(high) : "c"(0)); // Windows must save the long registers too
    if ((low & 6) != 6 || !__get_cpuid_count(7, 0, &a, &b, &c, &d)) return 0;
    const unsigned more = bit_AVX2 | bit_BMI | bit_BMI2;
    if ((b & more) != more) return 0;
    return __get_cpuid(0x80000001, &a, &b, &c, &d) && c & bit_LZCNT;
}

// A program without a console would otherwise end without a word.
static LONG WINAPI on_crash(EXCEPTION_POINTERS *e) {
    wchar_t text[256];
    swprintf(text, 256, L"BloodASR had to stop. Please report this number:\n\n%08lX at %llX",
             e->ExceptionRecord->ExceptionCode, (unsigned long long)((char *)e->ExceptionRecord->ExceptionAddress - (char *)GetModuleHandleW(NULL)));
    MessageBoxW(NULL, text, L"BloodASR", MB_ICONERROR);
    return EXCEPTION_EXECUTE_HANDLER;
}

int main(int count, char **args) {
    SetUnhandledExceptionFilter(on_crash);
    char old[2];
    return is_new() && !GetEnvironmentVariableA("BLOODASR_OLD", old, 2) && GetLastError() == ERROR_ENVVAR_NOT_FOUND ? main_new(count, args) : main_old(count, args);
}
