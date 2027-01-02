// The window, the pill, the icon by the clock and the keys. They live on a thread of their own, so that
// moving or resizing the window never waits for the app. What happens is put in a queue for the app.
#include <windows.h>
#include <windowsx.h>
#include <commdlg.h>
#include <dwmapi.h>
#include <shellapi.h>
#include <shlobj.h>
#include <psapi.h>
#include "system.h"

#define QUEUE 512
#define PILL_W 560
#define PILL_H 104
#define BAR 46
enum { TRAY_ICON = WM_APP + 1, DO_SHOW, DO_OPEN, DO_SAVE, DO_QUIT, SECOND_START, WHICH_BUILD, MAKE_ROOM };

#ifndef BUILD
#define BUILD 1
#endif

static HWND window[WINDOWS];
static CRITICAL_SECTION lock;
static HANDLE news;
static Event queue[QUEUE];
static uint32_t first, count;
static uint32_t *picture;
static int picture_w, picture_h;
static wchar_t path[1024], save_name[260];
static uint32_t keys;
static UINT taskbar_made;

static void tell(uint32_t kind, uint32_t w, int x, int y, uint32_t key) {
    EnterCriticalSection(&lock);
    Event *last = count ? &queue[(first + count - 1) % QUEUE] : NULL;
    if (last && last->kind == kind && last->window == w && (kind == MOVED || kind == SIZED || kind == WOKEN)) *last = (Event){kind, w, x, y, key};
    else if (count < QUEUE) queue[(first + count++) % QUEUE] = (Event){kind, w, x, y, key};
    LeaveCriticalSection(&lock);
    SetEvent(news);
}

int32_t asr_next(Event *e, uint32_t wait_ms) {
    for (int turn = 0; turn < 2; turn++) {
        EnterCriticalSection(&lock);
        int some = count > 0;
        if (some) { *e = queue[first]; first = (first + 1) % QUEUE; count--; }
        LeaveCriticalSection(&lock);
        if (some) return 1;
        if (!turn) WaitForSingleObject(news, wait_ms == UINT32_MAX ? INFINITE : wait_ms);
    }
    return 0;
}

void asr_wake(void) { tell(WOKEN, 0, 0, 0, 0); }

static float scale_of(HWND h) { return GetDpiForWindow(h) / 96.0f; }

static void place_pill(void) {
    // On the screen where the person is working.
    HMONITOR m = MonitorFromWindow(GetForegroundWindow(), MONITOR_DEFAULTTOPRIMARY);
    MONITORINFO i = {.cbSize = sizeof i};
    GetMonitorInfoW(m, &i);
    SetWindowPos(window[PILL], HWND_TOPMOST, i.rcWork.left, i.rcWork.top, 0, 0, SWP_NOSIZE | SWP_NOACTIVATE);
    float s = scale_of(window[PILL]);
    int w = (int)(PILL_W * s), h = (int)(PILL_H * s);
    SetWindowPos(window[PILL], HWND_TOPMOST, (i.rcWork.left + i.rcWork.right - w) / 2, i.rcWork.bottom - h - (int)(12 * s), w, h, SWP_NOACTIVATE);
}

static void icon_by_clock(DWORD what) {
    NOTIFYICONDATAW n = {.cbSize = sizeof n, .hWnd = window[MAIN], .uID = 1, .uFlags = NIF_ICON | NIF_MESSAGE | NIF_TIP, .uCallbackMessage = TRAY_ICON, .szTip = L"BloodASR"};
    n.hIcon = LoadImageW(GetModuleHandleW(NULL), MAKEINTRESOURCEW(1), IMAGE_ICON, GetSystemMetrics(SM_CXSMICON), GetSystemMetrics(SM_CYSMICON), LR_SHARED);
    Shell_NotifyIconW(what, &n);
}

static void tray_menu(HWND h) {
    HMENU m = CreatePopupMenu();
    AppendMenuW(m, MF_STRING, 1, L"Open BloodASR");
    AppendMenuW(m, MF_STRING, 2, L"Speak");
    AppendMenuW(m, MF_SEPARATOR, 0, NULL);
    AppendMenuW(m, MF_STRING, 3, L"Quit");
    POINT p;
    GetCursorPos(&p);
    SetForegroundWindow(h);
    int chosen = TrackPopupMenu(m, TPM_RETURNCMD | TPM_RIGHTBUTTON, p.x, p.y, 0, h, NULL);
    DestroyMenu(m);
    if (chosen) tell(TRAY, 0, 0, 0, chosen);
}

static void paint(HWND h) {
    PAINTSTRUCT p;
    HDC dc = BeginPaint(h, &p);
    EnterCriticalSection(&lock);
    if (picture) {
        BITMAPINFO b = {.bmiHeader = {.biSize = sizeof(BITMAPINFOHEADER), .biWidth = picture_w, .biHeight = -picture_h, .biPlanes = 1, .biBitCount = 32}};
        SetDIBitsToDevice(dc, 0, 0, picture_w, picture_h, 0, 0, 0, picture_h, picture, &b, DIB_RGB_COLORS);
    }
    LeaveCriticalSection(&lock);
    EndPaint(h, &p);
}

// The app draws the whole window, title bar included. Edges resize it, the empty part of the bar moves it.
static LRESULT part_at(HWND h, LPARAM at) {
    POINT p = {GET_X_LPARAM(at), GET_Y_LPARAM(at)};
    RECT r;
    ScreenToClient(h, &p);
    GetClientRect(h, &r);
    float s = scale_of(h);
    int edge = IsZoomed(h) ? 0 : (int)(6 * s), bar = (int)(BAR * s), button = (int)(46 * s);
    int left = p.x < edge, right = p.x >= r.right - edge, top = p.y < edge, bottom = p.y >= r.bottom - edge;
    if (top) return left ? HTTOPLEFT : right ? HTTOPRIGHT : HTTOP;
    if (bottom) return left ? HTBOTTOMLEFT : right ? HTBOTTOMRIGHT : HTBOTTOM;
    if (left || right) return left ? HTLEFT : HTRIGHT;
    return p.y < bar && p.x < r.right - 3 * button ? HTCAPTION : HTCLIENT;
}

static LRESULT CALLBACK on_message(HWND h, UINT m, WPARAM w, LPARAM l) {
    uint32_t which = h == window[PILL] ? PILL : MAIN;
    if (m == taskbar_made && taskbar_made && which == MAIN) { icon_by_clock(NIM_ADD); return 0; }
    switch (m) {
    case WM_NCCALCSIZE:
        if (!w || which == PILL) break;
        if (IsZoomed(h)) {
            NCCALCSIZE_PARAMS *n = (NCCALCSIZE_PARAMS *)l;
            UINT dpi = GetDpiForWindow(h);
            int x = GetSystemMetricsForDpi(SM_CXFRAME, dpi) + GetSystemMetricsForDpi(SM_CXPADDEDBORDER, dpi);
            n->rgrc[0].left += x; n->rgrc[0].right -= x; n->rgrc[0].top += x; n->rgrc[0].bottom -= x;
        }
        return 0;
    case WM_NCHITTEST: if (which == MAIN) return part_at(h, l); break;
    case WM_NCACTIVATE: if (which == MAIN) return DefWindowProcW(h, m, w, -1); break;
    case WM_ERASEBKGND: return 1;
    case WM_PAINT: if (which == MAIN) { paint(h); return 0; } break;
    case WM_SIZE: if (w != SIZE_MINIMIZED) tell(SIZED, which, LOWORD(l), HIWORD(l), 0); return 0;
    case WM_DPICHANGED: {
        RECT *r = (RECT *)l;
        if (which == MAIN) SetWindowPos(h, NULL, r->left, r->top, r->right - r->left, r->bottom - r->top, SWP_NOZORDER | SWP_NOACTIVATE);
        tell(SIZED, which, 0, 0, 0);
        return 0;
    }
    case WM_GETMINMAXINFO:
        if (which == MAIN) { float s = window[MAIN] ? scale_of(h) : 1; ((MINMAXINFO *)l)->ptMinTrackSize = (POINT){(LONG)(720 * s), (LONG)(500 * s)}; }
        return 0;
    case WM_MOUSEACTIVATE: if (which == PILL) return MA_NOACTIVATE; break;
    case WM_MOUSEMOVE: {
        TRACKMOUSEEVENT t = {sizeof t, TME_LEAVE, h, 0};
        TrackMouseEvent(&t);
        tell(MOVED, which, GET_X_LPARAM(l), GET_Y_LPARAM(l), 0);
        return 0;
    }
    case WM_MOUSELEAVE: tell(LEFT, which, 0, 0, 0); return 0;
    case WM_LBUTTONDOWN: SetCapture(h); tell(PRESSED, which, GET_X_LPARAM(l), GET_Y_LPARAM(l), 0); return 0;
    case WM_LBUTTONUP: ReleaseCapture(); tell(RELEASED, which, GET_X_LPARAM(l), GET_Y_LPARAM(l), 0); return 0;
    case WM_MOUSEWHEEL: tell(WHEEL, which, 0, GET_WHEEL_DELTA_WPARAM(w), 0); return 0;
    case WM_KEYDOWN: tell(KEY, which, GetKeyState(VK_CONTROL) < 0, GetKeyState(VK_SHIFT) < 0, (uint32_t)w); return 0;
    case WM_DROPFILES:
        EnterCriticalSection(&lock);
        DragQueryFileW((HDROP)w, 0, path, 1024);
        LeaveCriticalSection(&lock);
        DragFinish((HDROP)w);
        tell(DROPPED, which, 0, 0, 0);
        return 0;
    case WM_CLOSE: ShowWindow(h, SW_HIDE); tell(CLOSED, which, 0, 0, 0); return 0;
    case WM_QUERYENDSESSION: return TRUE;
    case WM_DESTROY: if (which == MAIN) { icon_by_clock(NIM_DELETE); PostQuitMessage(0); } return 0;
    case TRAY_ICON:
        if (LOWORD(l) == WM_LBUTTONUP) tell(TRAY, 0, 0, 0, 1);
        if (LOWORD(l) == WM_RBUTTONUP) tray_menu(h);
        return 0;
    case SECOND_START: tell(TRAY, 0, 0, 0, 1); return 0;
    case WHICH_BUILD: return BUILD;
    case MAKE_ROOM: tell(TRAY, 0, 0, 0, 3); return 0;
    case DO_SHOW:
        if (w == PILL) { if (l) place_pill(); ShowWindow(window[PILL], l ? SW_SHOWNOACTIVATE : SW_HIDE); }
        else if (l) { if (IsIconic(h)) ShowWindow(h, SW_RESTORE); ShowWindow(h, SW_SHOW); SetForegroundWindow(h); }
        else ShowWindow(h, SW_HIDE);
        tell(SHOWN, (uint32_t)w, (int)l, 0, 0);
        return 0;
    case DO_QUIT: DestroyWindow(window[PILL]); DestroyWindow(h); return 0;
    case DO_OPEN: case DO_SAVE: {
        wchar_t name[1024] = L"";
        if (m == DO_SAVE) lstrcpynW(name, save_name, 260);
        OPENFILENAMEW o = {.lStructSize = sizeof o, .hwndOwner = h, .lpstrFile = name, .nMaxFile = 1024};
        o.lpstrFilter = m == DO_SAVE ? L"Subtitles\0*.srt\0" : L"Sound and video\0*.mp3;*.m4a;*.wav;*.mp4;*.mov;*.mkv;*.webm;*.wma;*.wmv;*.flac;*.aac;*.avi;*.ogg;*.opus\0All files\0*.*\0";
        o.lpstrDefExt = m == DO_SAVE ? L"srt" : NULL;
        o.Flags = OFN_NOCHANGEDIR | (m == DO_SAVE ? OFN_OVERWRITEPROMPT : OFN_FILEMUSTEXIST);
        if (m == DO_SAVE ? GetSaveFileNameW(&o) : GetOpenFileNameW(&o)) {
            EnterCriticalSection(&lock);
            lstrcpynW(path, name, 1024);
            LeaveCriticalSection(&lock);
            tell(m == DO_SAVE ? SAVE_TO : CHOSEN, MAIN, 0, 0, 0);
        }
        return 0;
    }
    }
    return DefWindowProcW(h, m, w, l);
}

// Keys held anywhere. 0: Ctrl and the Windows key, 1: the right Ctrl, 2: F8.
static LRESULT CALLBACK on_key(int code, WPARAM w, LPARAM l) {
    static int ctrl, win, held, used;
    KBDLLHOOKSTRUCT *k = (KBDLLHOOKSTRUCT *)l;
    if (code != HC_ACTION || (k->flags & LLKHF_INJECTED && k->dwExtraInfo == 0xB100D)) return CallNextHookEx(NULL, code, w, l);
    int down = w == WM_KEYDOWN || w == WM_SYSKEYDOWN;
    DWORD v = k->vkCode;
    if (v == VK_LCONTROL || v == VK_RCONTROL) ctrl = down;
    if (v == VK_LWIN || v == VK_RWIN) win = down;
    int ours = keys == 0 ? v == VK_LCONTROL || v == VK_RCONTROL || v == VK_LWIN || v == VK_RWIN : v == (keys == 1 ? VK_RCONTROL : VK_F8);
    int now = keys == 0 ? ctrl && win : ours ? down : held;
    if (now && !held) {
        held = 1;
        tell(HELD, 0, 0, 0, 0);
        used = keys == 0;
    } else if (!now && held) { held = 0; tell(LET_GO, 0, 0, 0, 0); }
    else if (held && down && !ours) tell(SPOILED, 0, 0, 0, 0); // a shortcut such as Ctrl+Win+arrow
    if (keys == 2 && ours) return 1;
    if (used && !down && (v == VK_LWIN || v == VK_RWIN)) {
        // Letting go of the Windows key opens the start menu, unless another key was pressed in between. So the
        // key goes up only after one that does nothing. In this order, however slow the computer is.
        used = 0;
        INPUT i[3] = {{.type = INPUT_KEYBOARD, .ki = {.wVk = 0xE8, .dwExtraInfo = 0xB100D}}, {.type = INPUT_KEYBOARD, .ki = {.wVk = 0xE8, .dwFlags = KEYEVENTF_KEYUP, .dwExtraInfo = 0xB100D}},
                      {.type = INPUT_KEYBOARD, .ki = {.wVk = (WORD)v, .dwFlags = KEYEVENTF_KEYUP | KEYEVENTF_EXTENDEDKEY, .dwExtraInfo = 0xB100D}}};
        SendInput(3, i, sizeof *i);
        return 1;
    }
    return CallNextHookEx(NULL, code, w, l);
}

void asr_keys(uint32_t choice) { keys = choice; }

static DWORD WINAPI windows_thread(void *ready) {
    HINSTANCE me = GetModuleHandleW(NULL);
    HICON icon = LoadImageW(me, MAKEINTRESOURCEW(1), IMAGE_ICON, 0, 0, LR_DEFAULTSIZE | LR_SHARED);
    WNDCLASSEXW c = {.cbSize = sizeof c, .lpfnWndProc = on_message, .hInstance = me, .hCursor = LoadCursorW(NULL, IDC_ARROW), .hIcon = icon, .lpszClassName = L"BloodASR"};
    RegisterClassExW(&c);
    taskbar_made = RegisterWindowMessageW(L"TaskbarCreated");
    POINT zero = {0, 0};
    MONITORINFO i = {.cbSize = sizeof i};
    GetMonitorInfoW(MonitorFromPoint(zero, MONITOR_DEFAULTTOPRIMARY), &i);
    float s = GetDpiForSystem() / 96.0f;
    int w = min((int)(980 * s), i.rcWork.right - i.rcWork.left), h = min((int)(660 * s), i.rcWork.bottom - i.rcWork.top);
    window[MAIN] = CreateWindowExW(0, c.lpszClassName, L"BloodASR", WS_OVERLAPPEDWINDOW, (i.rcWork.left + i.rcWork.right - w) / 2, (i.rcWork.top + i.rcWork.bottom - h) / 2, w, h, NULL, NULL, me, NULL);
    window[PILL] = CreateWindowExW(WS_EX_LAYERED | WS_EX_TOPMOST | WS_EX_TOOLWINDOW | WS_EX_NOACTIVATE, c.lpszClassName, L"BloodASR listens", WS_POPUP, 0, 0, PILL_W, PILL_H, NULL, NULL, me, NULL);
    MARGINS m = {0, 0, 0, 1}; // keeps the shadow of the system
    DwmExtendFrameIntoClientArea(window[MAIN], &m);
    SetWindowPos(window[MAIN], NULL, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_NOZORDER | SWP_FRAMECHANGED | SWP_NOACTIVATE);
    DragAcceptFiles(window[MAIN], TRUE);
    icon_by_clock(NIM_ADD);
    // Windows waits for this thread at every key that is pressed, in any program: it must never have to queue.
    SetThreadPriority(GetCurrentThread(), THREAD_PRIORITY_TIME_CRITICAL);
    HHOOK hook = SetWindowsHookExW(WH_KEYBOARD_LL, on_key, me, 0);
    SetEvent(ready);
    MSG g;
    while (GetMessageW(&g, NULL, 0, 0) > 0) { TranslateMessage(&g); DispatchMessageW(&g); }
    UnhookWindowsHookEx(hook);
    return 0;
}

uint32_t asr_build(void) { return BUILD; }

// Somebody opened this program while another one runs. Is that one older, it ends and this one takes its place.
// Returns 1 if this one may go on.
static int take_place(void) {
    HWND other = FindWindowW(L"BloodASR", L"BloodASR");
    if (!other) return 1;
    DWORD who = 0;
    DWORD_PTR build = 0;
    GetWindowThreadProcessId(other, &who);
    SendMessageTimeoutW(other, WHICH_BUILD, 0, 0, SMTO_ABORTIFHUNG, 1000, &build); // the first versions answer 0
    if (build >= BUILD) { AllowSetForegroundWindow(who); PostMessageW(other, SECOND_START, 0, 0); return 0; }
    HANDLE p = OpenProcess(SYNCHRONIZE | PROCESS_TERMINATE, FALSE, who);
    if (p) {
        // Texts are written in one go, so nothing is lost if an old one has to be stopped.
        PostMessageW(other, MAKE_ROOM, 0, 0);
        if (WaitForSingleObject(p, build ? 4000 : 0) != WAIT_OBJECT_0) TerminateProcess(p, 0);
        DWORD ended = WaitForSingleObject(p, 4000);
        CloseHandle(p);
        if (ended == WAIT_OBJECT_0) return 1;
    }
    MessageBoxW(NULL, L"An older BloodASR is running as administrator, so this one cannot replace it.\n\nQuit it with a right click on its icon near the clock, or restart the computer. Then open this one again.", L"BloodASR", MB_ICONINFORMATION);
    return 0;
}

// 1 if all is well, 0 if this program is to end at once.
int32_t asr_start(void) {
    CreateMutexW(NULL, FALSE, L"Local\\BloodASR");
    if (GetLastError() == ERROR_ALREADY_EXISTS && !take_place()) return 0;
    SetProcessDpiAwarenessContext(DPI_AWARENESS_CONTEXT_PER_MONITOR_AWARE_V2);
    // Hearing words takes all processors for a moment. The window must answer all the same.
    SetThreadPriority(GetCurrentThread(), THREAD_PRIORITY_HIGHEST);
    InitializeCriticalSection(&lock);
    news = CreateEventW(NULL, FALSE, FALSE, NULL);
    HANDLE ready = CreateEventW(NULL, TRUE, FALSE, NULL);
    CloseHandle(CreateThread(NULL, 0, windows_thread, ready, 0, NULL));
    WaitForSingleObject(ready, INFINITE);
    CloseHandle(ready);
    return window[MAIN] != NULL;
}

void asr_show(uint32_t w, uint32_t on) { PostMessageW(window[MAIN], DO_SHOW, w, on); }
void asr_quit(void) { SendMessageW(window[MAIN], DO_QUIT, 0, 0); }
void asr_ask_open(void) { PostMessageW(window[MAIN], DO_OPEN, 0, 0); }
void asr_ask_save(const uint8_t *name, size_t len) {
    save_name[MultiByteToWideChar(CP_UTF8, 0, (const char *)name, (int)min(len, 250), save_name, 255)] = 0;
    PostMessageW(window[MAIN], DO_SAVE, 0, 0);
}

// 0: make small, 1: fill the screen or go back, 2: hide.
void asr_command(uint32_t what) {
    HWND h = window[MAIN];
    if (what == 2) PostMessageW(h, WM_CLOSE, 0, 0);
    else ShowWindowAsync(h, what == 0 ? SW_MINIMIZE : IsZoomed(h) ? SW_RESTORE : SW_MAXIMIZE);
}
uint32_t asr_zoomed(void) { return IsZoomed(window[MAIN]) != 0; }

void asr_size(uint32_t w, int32_t *width, int32_t *height, float *scale) {
    RECT r;
    *scale = scale_of(window[w]);
    // The pill gets its size from the picture, so its size cannot be asked of the window.
    if (w == PILL) { *width = (int32_t)(PILL_W * *scale); *height = (int32_t)(PILL_H * *scale); return; }
    GetClientRect(window[w], &r);
    *width = r.right; *height = r.bottom;
}

void asr_present(uint32_t which, const uint32_t *pixels, size_t n, int32_t w, int32_t h) {
    if (w <= 0 || h <= 0 || (size_t)w * h > n) return;
    if (which == MAIN) {
        EnterCriticalSection(&lock);
        if (w * h != picture_w * picture_h) { free(picture); picture = malloc((size_t)w * h * 4); }
        picture_w = w; picture_h = h;
        if (picture) memcpy(picture, pixels, (size_t)w * h * 4); else picture_w = picture_h = 0;
        LeaveCriticalSection(&lock);
        InvalidateRect(window[MAIN], NULL, FALSE);
        return;
    }
    BITMAPINFO b = {.bmiHeader = {.biSize = sizeof(BITMAPINFOHEADER), .biWidth = w, .biHeight = -h, .biPlanes = 1, .biBitCount = 32}};
    void *bits;
    HDC dc = CreateCompatibleDC(NULL);
    HBITMAP map = CreateDIBSection(dc, &b, DIB_RGB_COLORS, &bits, NULL, 0);
    if (map) {
        memcpy(bits, pixels, (size_t)w * h * 4);
        HGDIOBJ old = SelectObject(dc, map);
        SIZE size = {w, h};
        POINT from = {0, 0};
        BLENDFUNCTION f = {AC_SRC_OVER, 0, 255, AC_SRC_ALPHA};
        UpdateLayeredWindow(window[PILL], NULL, NULL, &size, dc, &from, 0, &f, ULW_ALPHA);
        SelectObject(dc, old);
        DeleteObject(map);
    }
    DeleteDC(dc);
}

int32_t asr_path(uint8_t *out, size_t size) {
    EnterCriticalSection(&lock);
    int n = WideCharToMultiByte(CP_UTF8, 0, path, lstrlenW(path), (char *)out, (int)size, NULL, NULL);
    LeaveCriticalSection(&lock);
    return n;
}

int32_t asr_folder(uint8_t *out, size_t size) {
    wchar_t p[MAX_PATH];
    if (SHGetFolderPathW(NULL, CSIDL_LOCAL_APPDATA, NULL, 0, p)) return 0;
    return WideCharToMultiByte(CP_UTF8, 0, p, lstrlenW(p), (char *)out, (int)size, NULL, NULL);
}

static const wchar_t LOGIN[] = L"Software\\Microsoft\\Windows\\CurrentVersion\\Run";
// Opens a text in the program the person uses for that.
void asr_open_text(const uint8_t *path, size_t len) {
    wchar_t p[1100];
    int n = MultiByteToWideChar(CP_UTF8, 0, (const char *)path, (int)len, p, 1099);
    if (n <= 0) return;
    p[n] = 0;
    for (int i = 0; i < n; i++) if (p[i] == L'/') p[i] = L'\\';
    ShellExecuteW(NULL, L"open", p, NULL, NULL, SW_SHOWNORMAL);
}

void asr_at_login(uint32_t on) {
    HKEY k;
    if (RegOpenKeyExW(HKEY_CURRENT_USER, LOGIN, 0, KEY_SET_VALUE, &k)) return;
    if (on) {
        wchar_t me[1100] = L"\"";
        DWORD n = GetModuleFileNameW(NULL, me + 1, 1024);
        lstrcpyW(me + 1 + n, L"\" --quiet");
        RegSetValueExW(k, L"BloodASR", 0, REG_SZ, (BYTE *)me, (lstrlenW(me) + 1) * 2);
    } else RegDeleteValueW(k, L"BloodASR");
    RegCloseKey(k);
}
uint32_t asr_is_at_login(void) { return RegGetValueW(HKEY_CURRENT_USER, LOGIN, L"BloodASR", RRF_RT_REG_SZ, NULL, NULL, NULL) == 0; }

void asr_time(uint32_t *parts, size_t n) {
    SYSTEMTIME t;
    GetLocalTime(&t);
    uint32_t all[6] = {t.wYear, t.wMonth, t.wDay, t.wHour, t.wMinute, t.wSecond};
    for (size_t i = 0; i < n && i < 6; i++) parts[i] = all[i];
}

uint64_t asr_memory(void) {
    PROCESS_MEMORY_COUNTERS_EX m = {.cb = sizeof m};
    GetProcessMemoryInfo(GetCurrentProcess(), (PROCESS_MEMORY_COUNTERS *)&m, sizeof m);
    return m.PrivateUsage;
}

void asr_copy(const uint8_t *text, size_t len) {
    int n = MultiByteToWideChar(CP_UTF8, 0, (const char *)text, (int)len, NULL, 0);
    HGLOBAL g = GlobalAlloc(GMEM_MOVEABLE, (n + 1) * 2);
    if (!g) return;
    wchar_t *p = GlobalLock(g);
    MultiByteToWideChar(CP_UTF8, 0, (const char *)text, (int)len, p, n);
    p[n] = 0;
    GlobalUnlock(g);
    if (OpenClipboard(NULL)) { EmptyClipboard(); if (!SetClipboardData(CF_UNICODETEXT, g)) GlobalFree(g); CloseClipboard(); }
    else GlobalFree(g);
}

// Writes into the program in front, as if typed.
void asr_type(const uint8_t *text, size_t len) {
    static const int MODIFIERS[] = {VK_CONTROL, VK_LWIN, VK_RWIN, VK_MENU, VK_SHIFT};
    for (int wait = 0; wait < 100; wait++) {
        int down = 0;
        for (int i = 0; i < 5; i++) down |= GetAsyncKeyState(MODIFIERS[i]) < 0;
        if (!down) break;
        Sleep(20);
    }
    int n = MultiByteToWideChar(CP_UTF8, 0, (const char *)text, (int)len, NULL, 0);
    wchar_t *p = malloc((n + 1) * 2);
    if (!p) return;
    MultiByteToWideChar(CP_UTF8, 0, (const char *)text, (int)len, p, n);
    for (int at = 0; at < n;) {
        INPUT in[64];
        int k = 0;
        for (; k < 64 && at < n; at++) {
            in[k++] = (INPUT){.type = INPUT_KEYBOARD, .ki = {.wScan = p[at], .dwFlags = KEYEVENTF_UNICODE, .dwExtraInfo = 0xB100D}};
            in[k++] = (INPUT){.type = INPUT_KEYBOARD, .ki = {.wScan = p[at], .dwFlags = KEYEVENTF_UNICODE | KEYEVENTF_KEYUP, .dwExtraInfo = 0xB100D}};
        }
        SendInput(k, in, sizeof *in);
        if (at < n) Sleep(4);
    }
    free(p);
}
