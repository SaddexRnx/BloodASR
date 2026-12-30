// Fetches a language, the only time the app uses the internet.
#include <windows.h>
#include <winhttp.h>
#include "system.h"

typedef struct { HINTERNET session, server, request; } Get;

void asr_get_close(uint64_t get) {
    Get *g = (Get *)(uintptr_t)get;
    if (g->request) WinHttpCloseHandle(g->request);
    if (g->server) WinHttpCloseHandle(g->server);
    if (g->session) WinHttpCloseHandle(g->session);
    free(g);
}

// Only https. `size` becomes the number of bytes that will come. 0 if it fails.
uint64_t asr_get_open(const uint8_t *url, size_t len, const uint8_t *range, size_t range_len, uint64_t *size) {
    wchar_t u[1024], host[256], where[1024], head[128] = L"Range: bytes=", length[32];
    u[MultiByteToWideChar(CP_UTF8, 0, (const char *)url, (int)len, u, 1023)] = 0;
    int h = lstrlenW(head);
    head[h + MultiByteToWideChar(CP_UTF8, 0, (const char *)range, (int)range_len, head + h, 127 - h)] = 0;
    URL_COMPONENTS c = {.dwStructSize = sizeof c, .lpszHostName = host, .dwHostNameLength = 256, .lpszUrlPath = where, .dwUrlPathLength = 1024};
    if (!WinHttpCrackUrl(u, 0, 0, &c) || c.nScheme != INTERNET_SCHEME_HTTPS) return 0;
    Get *g = calloc(1, sizeof *g);
    if (!g) return 0;
    DWORD status = 0, n = sizeof status, m = sizeof length;
    g->session = WinHttpOpen(L"BloodASR", WINHTTP_ACCESS_TYPE_AUTOMATIC_PROXY, NULL, NULL, 0);
    if (g->session) g->server = WinHttpConnect(g->session, host, c.nPort, 0);
    if (g->server) g->request = WinHttpOpenRequest(g->server, L"GET", where, NULL, WINHTTP_NO_REFERER, NULL, WINHTTP_FLAG_SECURE);
    if (g->request && WinHttpSendRequest(g->request, range_len ? head : NULL, (DWORD)-1, NULL, 0, 0, 0) && WinHttpReceiveResponse(g->request, NULL)
        && WinHttpQueryHeaders(g->request, WINHTTP_QUERY_STATUS_CODE | WINHTTP_QUERY_FLAG_NUMBER, NULL, &status, &n, NULL) && status == (range_len ? 206 : 200)
        && WinHttpQueryHeaders(g->request, WINHTTP_QUERY_CONTENT_LENGTH, NULL, length, &m, NULL)) {
        *size = _wtoi64(length);
        return (uint64_t)(uintptr_t)g;
    }
    asr_get_close((uint64_t)(uintptr_t)g);
    return 0;
}

int32_t asr_get_read(uint64_t get, uint8_t *out, size_t size) {
    DWORD n = 0;
    return WinHttpReadData(((Get *)(uintptr_t)get)->request, out, (DWORD)size, &n) ? (int32_t)n : -1;
}
