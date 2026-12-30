// Text through DirectWrite, which knows every script and both directions. Letters are drawn straight into
// the app's own picture, so no graphics card and none of its memory is needed.
#define COBJMACROS
#define INITGUID
#include <windows.h>
#include <dwrite_3.h>
#include <math.h>
#include "system.h"

static IDWriteFactory5 *factory;
static IDWriteFontCollection1 *fonts;
static IDWriteInMemoryFontFileLoader *loader;

typedef struct {
    IDWriteTextRenderer iface;
    uint32_t *pixels;
    int w, h, top, bottom;
    uint32_t color, soft;
} Painter;

static HRESULT WINAPI p_query(IDWriteTextRenderer *t, REFIID id, void **out) {
    if (IsEqualGUID(id, &IID_IUnknown) || IsEqualGUID(id, &IID_IDWritePixelSnapping) || IsEqualGUID(id, &IID_IDWriteTextRenderer)) { *out = t; return S_OK; }
    *out = NULL;
    return E_NOINTERFACE;
}
static ULONG WINAPI p_ref(IDWriteTextRenderer *t) { (void)t; return 1; }
static HRESULT WINAPI p_snap(IDWriteTextRenderer *t, void *c, BOOL *off) { (void)t; (void)c; *off = FALSE; return S_OK; }
static HRESULT WINAPI p_transform(IDWriteTextRenderer *t, void *c, DWRITE_MATRIX *m) { (void)t; (void)c; *m = (DWRITE_MATRIX){1, 0, 0, 1, 0, 0}; return S_OK; }
static HRESULT WINAPI p_scale(IDWriteTextRenderer *t, void *c, FLOAT *s) { (void)t; (void)c; *s = 1; return S_OK; }

static uint32_t over(uint32_t under, uint32_t color, uint32_t a) {
    uint32_t r = 0;
    for (int s = 0; s < 32; s += 8) {
        uint32_t c = s == 24 ? 255 : color >> s & 255, u = under >> s & 255;
        r |= ((c * a + u * (255 - a) + 127) / 255) << s;
    }
    return r;
}

static HRESULT WINAPI p_glyphs(IDWriteTextRenderer *t, void *c, FLOAT x, FLOAT y, DWRITE_MEASURING_MODE mode, const DWRITE_GLYPH_RUN *run, const DWRITE_GLYPH_RUN_DESCRIPTION *d, IUnknown *effect) {
    (void)c; (void)d;
    Painter *p = (Painter *)t;
    IDWriteGlyphRunAnalysis *a;
    HRESULT r = IDWriteFactory_CreateGlyphRunAnalysis((IDWriteFactory *)factory, run, 1, NULL, DWRITE_RENDERING_MODE_CLEARTYPE_NATURAL_SYMMETRIC, mode, x, y, &a);
    if (FAILED(r)) return S_OK;
    RECT b;
    if (SUCCEEDED(IDWriteGlyphRunAnalysis_GetAlphaTextureBounds(a, DWRITE_TEXTURE_CLEARTYPE_3x1, &b)) && b.right > b.left && b.bottom > b.top && b.bottom > p->top && b.top < p->bottom) {
        int w = b.right - b.left, h = b.bottom - b.top;
        BYTE *m = malloc((size_t)w * h * 3);
        if (m && SUCCEEDED(IDWriteGlyphRunAnalysis_CreateAlphaTexture(a, DWRITE_TEXTURE_CLEARTYPE_3x1, &b, m, w * h * 3))) {
            uint32_t color = effect ? p->soft : p->color;
            for (int j = max(0, p->top - b.top); j < h && b.top + j < p->bottom; j++)
                for (int i = max(0, -b.left); i < w && b.left + i < p->w; i++) {
                    BYTE *q = m + (j * w + i) * 3;
                    uint32_t v = (q[0] + q[1] + q[2]) / 3;
                    uint32_t *at = p->pixels + (size_t)(b.top + j) * p->w + b.left + i;
                    if (v) *at = over(*at, color, v);
                }
        }
        free(m);
    }
    IDWriteGlyphRunAnalysis_Release(a);
    return S_OK;
}
static HRESULT WINAPI p_under(IDWriteTextRenderer *t, void *c, FLOAT x, FLOAT y, const DWRITE_UNDERLINE *u, IUnknown *e) { (void)t; (void)c; (void)x; (void)y; (void)u; (void)e; return S_OK; }
static HRESULT WINAPI p_strike(IDWriteTextRenderer *t, void *c, FLOAT x, FLOAT y, const DWRITE_STRIKETHROUGH *u, IUnknown *e) { (void)t; (void)c; (void)x; (void)y; (void)u; (void)e; return S_OK; }
static HRESULT WINAPI p_inline(IDWriteTextRenderer *t, void *c, FLOAT x, FLOAT y, IDWriteInlineObject *o, BOOL s, BOOL r, IUnknown *e) {
    (void)c;
    return IDWriteInlineObject_Draw(o, NULL, t, x, y, s, r, e);
}
static IDWriteTextRendererVtbl painter = {p_query, p_ref, p_ref, p_snap, p_transform, p_scale, p_glyphs, p_under, p_strike, p_inline};

// The typeface travels inside the program. If it cannot be used, the one of Windows is.
static void load_fonts(void) {
    IDWriteFontSetBuilder1 *b;
    IDWriteFontSet *set;
    if (FAILED(IDWriteFactory5_CreateInMemoryFontFileLoader(factory, &loader))) return;
    if (FAILED(IDWriteFactory_RegisterFontFileLoader((IDWriteFactory *)factory, (IDWriteFontFileLoader *)loader))) return;
    if (FAILED(IDWriteFactory5_CreateFontSetBuilder(factory, &b))) return;
    for (int i = 10; i < 12; i++) {
        HRSRC r = FindResourceW(NULL, MAKEINTRESOURCEW(i), RT_RCDATA);
        if (!r) continue;
        IDWriteFontFile *f;
        if (FAILED(IDWriteInMemoryFontFileLoader_CreateInMemoryFontFileReference(loader, (IDWriteFactory *)factory, LockResource(LoadResource(NULL, r)), SizeofResource(NULL, r), NULL, &f))) continue;
        IDWriteFontSetBuilder1_AddFontFile(b, f);
        IDWriteFontFile_Release(f);
    }
    if (SUCCEEDED(IDWriteFontSetBuilder1_CreateFontSet((IDWriteFontSetBuilder *)b, &set))) {
        IDWriteFactory3_CreateFontCollectionFromFontSet((IDWriteFactory3 *)factory, set, &fonts);
        IDWriteFontSet_Release(set);
    }
    IDWriteFontSetBuilder1_Release(b);
}

static IDWriteTextLayout *lay_out(const uint8_t *text, size_t len, float size, uint32_t bold, float width, uint32_t rtl) {
    if (!factory) {
        if (FAILED(DWriteCreateFactory(DWRITE_FACTORY_TYPE_SHARED, &IID_IDWriteFactory5, (IUnknown **)&factory))) { factory = NULL; return NULL; }
        load_fonts();
    }
    IDWriteTextFormat *f;
    DWRITE_FONT_WEIGHT weight = bold ? DWRITE_FONT_WEIGHT_SEMI_BOLD : DWRITE_FONT_WEIGHT_NORMAL;
    if (FAILED(IDWriteFactory_CreateTextFormat((IDWriteFactory *)factory, fonts ? L"Onest" : L"Segoe UI", (IDWriteFontCollection *)fonts, weight, DWRITE_FONT_STYLE_NORMAL, DWRITE_FONT_STRETCH_NORMAL, size, L"en", &f))) return NULL;
    int n = MultiByteToWideChar(CP_UTF8, 0, (const char *)text, (int)len, NULL, 0);
    wchar_t *w = malloc((n + 1) * 2);
    IDWriteTextLayout *l = NULL;
    if (w) {
        MultiByteToWideChar(CP_UTF8, 0, (const char *)text, (int)len, w, n);
        if (FAILED(IDWriteFactory_CreateTextLayout((IDWriteFactory *)factory, w, n, f, width, 1e6f, &l))) l = NULL;
        free(w);
    }
    IDWriteTextFormat_Release(f);
    if (l && rtl) IDWriteTextLayout_SetReadingDirection(l, DWRITE_READING_DIRECTION_RIGHT_TO_LEFT);
    if (l) IDWriteTextLayout_SetLineSpacing(l, DWRITE_LINE_SPACING_METHOD_UNIFORM, roundf(size * 1.55f), roundf(size * 1.14f));
    return l;
}

// How large the text is when no line is wider than `width`. Returns the number of lines.
int32_t asr_measure(const uint8_t *text, size_t len, float size, uint32_t bold, float width, uint32_t rtl, float *w, float *h) {
    *w = *h = 0;
    IDWriteTextLayout *l = lay_out(text, len, size, bold, width, rtl);
    if (!l) return 0;
    DWRITE_TEXT_METRICS m;
    IDWriteTextLayout_GetMetrics(l, &m);
    IDWriteTextLayout_Release(l);
    *w = m.widthIncludingTrailingWhitespace;
    *h = m.height;
    return m.lineCount;
}

// Which letter of the text (a byte of it) lies at x, y. -1 if there is none.
int32_t asr_letter_at(const uint8_t *text, size_t len, float size, uint32_t bold, float width, uint32_t rtl, float x, float y) {
    IDWriteTextLayout *l = lay_out(text, len, size, bold, width, rtl);
    if (!l) return -1;
    BOOL behind, inside;
    DWRITE_HIT_TEST_METRICS m;
    HRESULT r = IDWriteTextLayout_HitTestPoint(l, x, y, &behind, &inside, &m);
    IDWriteTextLayout_Release(l);
    if (FAILED(r) || !inside) return -1;
    // Windows counts in 16-bit letters: a long one (4 bytes here) is two of them
    size_t at = 0;
    for (UINT32 n = 0; at < len && n < m.textPosition;) {
        n += text[at] >= 0xf0 ? 2 : 1;
        do at++; while (at < len && (text[at] & 0xc0) == 0x80);
    }
    return (int32_t)at;
}

// look: 1 right to left, 2 centred, 4 one line that ends in "…". Letters from `soft_from` to `soft_to` get the colour `soft`.
void asr_text(uint32_t *pixels, size_t count, int32_t w, int32_t h, const uint8_t *text, size_t len, float size, uint32_t bold,
              float x, float y, float width, uint32_t look, uint32_t color, uint32_t soft, uint32_t soft_from, uint32_t soft_to, int32_t top, int32_t bottom) {
    if (w <= 0 || h <= 0 || (size_t)w * h > count) return;
    IDWriteTextLayout *l = lay_out(text, len, size, bold, width, look & 1);
    if (!l) return;
    if (look & 2) IDWriteTextLayout_SetTextAlignment(l, DWRITE_TEXT_ALIGNMENT_CENTER);
    if (look & 4) {
        IDWriteInlineObject *dots;
        DWRITE_TRIMMING trim = {.granularity = DWRITE_TRIMMING_GRANULARITY_CHARACTER};
        IDWriteTextLayout_SetWordWrapping(l, DWRITE_WORD_WRAPPING_NO_WRAP);
        if (SUCCEEDED(IDWriteFactory_CreateEllipsisTrimmingSign((IDWriteFactory *)factory, (IDWriteTextFormat *)l, &dots))) {
            IDWriteTextLayout_SetTrimming(l, &trim, dots);
            IDWriteInlineObject_Release(dots);
        }
    }
    Painter p = {{&painter}, pixels, w, h, max(0, top), min(h, bottom), color, soft};
    if (soft_from < len) {
        UINT32 from = MultiByteToWideChar(CP_UTF8, 0, (const char *)text, (int)soft_from, NULL, 0);
        UINT32 to = soft_to < len ? (UINT32)MultiByteToWideChar(CP_UTF8, 0, (const char *)text, (int)soft_to, NULL, 0) : 0x7fffffff;
        DWRITE_TEXT_RANGE rest = {from, to - from};
        IDWriteTextLayout_SetDrawingEffect(l, (IUnknown *)&p, rest);
    }
    IDWriteTextLayout_Draw(l, NULL, &p.iface, x, y);
    IDWriteTextLayout_Release(l);
}
