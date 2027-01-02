// The window, the pill, the sign in the menu bar and the keys. A Mac wants all of these on its first thread,
// so the app itself runs on a second one. What happens is put in a queue for it.
#import <Cocoa/Cocoa.h>
#import <QuartzCore/QuartzCore.h>
#import <ApplicationServices/ApplicationServices.h>
#import <ServiceManagement/ServiceManagement.h>
#include <mach/mach.h>
#include <pthread.h>
#include <time.h>
#include "../windows/system.h"

#define QUEUE 512
#define PILL_W 560
#define PILL_H 104
#define BAR 46
#ifndef BUILD
#define BUILD 1
#endif

int blood_main(int, char **);

static pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
static pthread_cond_t news = PTHREAD_COND_INITIALIZER;
static Event queue[QUEUE];
static uint32_t first, count;
static NSString *path = @"";
static uint32_t keys;
static NSWindow *window[WINDOWS];
static NSStatusItem *sign;
// asked for by the app's own thread, so they are written down here
static volatile int32_t across[WINDOWS], tall[WINDOWS];
static volatile float scale[WINDOWS] = {1, 1};
static dispatch_semaphore_t ready;

static void tell(uint32_t kind, uint32_t w, int x, int y, uint32_t key) {
    pthread_mutex_lock(&lock);
    Event *last = count ? &queue[(first + count - 1) % QUEUE] : NULL;
    if (last && last->kind == kind && last->window == w && (kind == MOVED || kind == SIZED || kind == WOKEN)) *last = (Event){kind, w, x, y, key};
    else if (count < QUEUE) queue[(first + count++) % QUEUE] = (Event){kind, w, x, y, key};
    pthread_cond_signal(&news);
    pthread_mutex_unlock(&lock);
}

static void tell_path(uint32_t kind, NSString *p) {
    pthread_mutex_lock(&lock);
    path = p;
    pthread_mutex_unlock(&lock);
    tell(kind, MAIN, 0, 0, 0);
}

int32_t asr_next(Event *e, uint32_t wait_ms) {
    struct timespec t;
    clock_gettime(CLOCK_REALTIME, &t);
    t.tv_sec += wait_ms / 1000;
    t.tv_nsec += (long)(wait_ms % 1000) * 1000000;
    if (t.tv_nsec >= 1000000000) { t.tv_sec++; t.tv_nsec -= 1000000000; }
    pthread_mutex_lock(&lock);
    int late = 0;
    while (!count && !late) late = wait_ms == UINT32_MAX ? pthread_cond_wait(&news, &lock) : pthread_cond_timedwait(&news, &lock, &t);
    int some = count > 0;
    if (some) { *e = queue[first]; first = (first + 1) % QUEUE; count--; }
    pthread_mutex_unlock(&lock);
    return some;
}

void asr_wake(void) { tell(WOKEN, 0, 0, 0, 0); }

static void on_first(dispatch_block_t b) { dispatch_async(dispatch_get_main_queue(), b); }

// Shows the app's picture, and tells what the mouse and the keys do.
@interface Canvas : NSView <NSDraggingDestination>
@property uint32_t which;
@end

@implementation Canvas
- (BOOL)isFlipped { return YES; }
- (BOOL)acceptsFirstResponder { return YES; }
- (BOOL)acceptsFirstMouse:(NSEvent *)e { return YES; }
- (BOOL)mouseDownCanMoveWindow { return NO; }
- (BOOL)wantsUpdateLayer { return YES; }
- (void)updateLayer {}
- (void)measure {
    float s = self.window.backingScaleFactor ?: 1;
    scale[self.which] = s;
    across[self.which] = (int32_t)lround(self.bounds.size.width * s);
    tall[self.which] = (int32_t)lround(self.bounds.size.height * s);
    self.layer.contentsScale = s;
    tell(SIZED, self.which, across[self.which], tall[self.which], 0);
}
- (void)setFrameSize:(NSSize)n { [super setFrameSize:n]; [self measure]; }
- (void)viewDidChangeBackingProperties { [super viewDidChangeBackingProperties]; [self measure]; }
- (void)updateTrackingAreas {
    [super updateTrackingAreas];
    for (NSTrackingArea *a in self.trackingAreas) [self removeTrackingArea:a];
    [self addTrackingArea:[[NSTrackingArea alloc] initWithRect:self.bounds options:NSTrackingMouseMoved | NSTrackingMouseEnteredAndExited | NSTrackingActiveAlways owner:self userInfo:nil]];
}
- (void)mouse:(NSEvent *)e as:(uint32_t)kind {
    NSPoint p = [self convertPoint:e.locationInWindow fromView:nil];
    tell(kind, self.which, (int)(p.x * scale[self.which]), (int)(p.y * scale[self.which]), 0);
}
- (void)mouseMoved:(NSEvent *)e { [self mouse:e as:MOVED]; }
- (void)mouseDragged:(NSEvent *)e { [self mouse:e as:MOVED]; }
- (void)mouseExited:(NSEvent *)e { tell(LEFT, self.which, 0, 0, 0); }
- (void)mouseDown:(NSEvent *)e {
    // the empty part at the top moves the window
    if (self.which == MAIN && [self convertPoint:e.locationInWindow fromView:nil].y < BAR) {
        if (e.clickCount == 2) [self.window zoom:nil]; else [self.window performWindowDragWithEvent:e];
        return;
    }
    [self mouse:e as:PRESSED];
}
- (void)mouseUp:(NSEvent *)e { [self mouse:e as:RELEASED]; }
- (void)scrollWheel:(NSEvent *)e { tell(WHEEL, self.which, 0, (int)(e.scrollingDeltaY * (e.hasPreciseScrollingDeltas ? 1.7 : 40)), 0); }
- (void)keyDown:(NSEvent *)e {
    // the app knows two keys, by the numbers they have in Windows
    if (e.keyCode == 53) tell(KEY, self.which, 0, 0, 0x1b);
    else [super keyDown:e];
}
- (void)copy:(id)sender { tell(KEY, self.which, 1, 0, 0x43); }
- (NSDragOperation)draggingEntered:(id<NSDraggingInfo>)i { return NSDragOperationCopy; }
- (BOOL)performDragOperation:(id<NSDraggingInfo>)i {
    NSURL *u = [NSURL URLFromPasteboard:i.draggingPasteboard];
    if (!u.isFileURL) return NO;
    tell_path(DROPPED, u.path);
    return YES;
}
@end

static void ask_to_type(BOOL aloud) { AXIsProcessTrustedWithOptions((__bridge CFDictionaryRef)@{(__bridge id)kAXTrustedCheckOptionPrompt: @(aloud)}); }

// Keys held anywhere. 0: Control and Option, 1: the right Command, 2: F8.
static void on_key(NSEvent *e) {
    static int held;
    NSEventModifierFlags f = e.modifierFlags & NSEventModifierFlagDeviceIndependentFlagsMask & ~NSEventModifierFlagCapsLock & ~NSEventModifierFlagFunction & ~NSEventModifierFlagNumericPad;
    int now = held;
    if (e.type == NSEventTypeFlagsChanged) {
        if (keys == 0) now = f == (NSEventModifierFlagControl | NSEventModifierFlagOption);
        if (keys == 1) now = (e.modifierFlags & NX_DEVICERCMDKEYMASK) && f == NSEventModifierFlagCommand;
    } else if (keys == 2 && e.keyCode == 100) now = e.type == NSEventTypeKeyDown;
    if (now && !held) { held = 1; tell(HELD, 0, 0, 0, 0); }
    else if (!now && held) { held = 0; tell(LET_GO, 0, 0, 0, 0); }
    else if (held && e.type == NSEventTypeKeyDown && !(keys == 2 && e.keyCode == 100)) tell(SPOILED, 0, 0, 0, 0); // another shortcut
}

// The Mac shows the keys of other programs only to those the person allows it, so this waits for the yes.
static void watch_keys(void) {
    if (!AXIsProcessTrusted()) { dispatch_after(dispatch_time(DISPATCH_TIME_NOW, 2 * NSEC_PER_SEC), dispatch_get_main_queue(), ^{ watch_keys(); }); return; }
    [NSEvent addGlobalMonitorForEventsMatchingMask:NSEventMaskFlagsChanged | NSEventMaskKeyDown | NSEventMaskKeyUp handler:^(NSEvent *e) { on_key(e); }];
}

@interface Boss : NSObject <NSApplicationDelegate, NSWindowDelegate>
@end

@implementation Boss
- (void)open:(id)s { tell(TRAY, 0, 0, 0, 1); }
- (void)speak:(id)s { tell(TRAY, 0, 0, 0, 2); }
- (void)leave:(id)s { tell(TRAY, 0, 0, 0, 3); }
- (BOOL)windowShouldClose:(NSWindow *)w {
    [w orderOut:nil];
    [NSApp setActivationPolicy:NSApplicationActivationPolicyAccessory];
    tell(CLOSED, MAIN, 0, 0, 0);
    return NO;
}
- (BOOL)applicationShouldHandleReopen:(NSApplication *)a hasVisibleWindows:(BOOL)v { [self open:nil]; return NO; }
- (void)application:(NSApplication *)a openURLs:(NSArray<NSURL *> *)all { if (all.firstObject.isFileURL) { [self open:nil]; tell_path(DROPPED, all.firstObject.path); } }
- (NSApplicationTerminateReply)applicationShouldTerminate:(NSApplication *)a { tell(TRAY, 0, 0, 0, 3); return NSTerminateCancel; }
- (void)applicationDidFinishLaunching:(NSNotification *)n {
    for (uint32_t i = 0; i < WINDOWS; i++) {
        Canvas *p = [Canvas new];
        p.which = i;
        p.wantsLayer = YES;
        p.layerContentsRedrawPolicy = NSViewLayerContentsRedrawNever;
        if (i == MAIN) {
            window[i] = [[NSWindow alloc] initWithContentRect:NSMakeRect(0, 0, 980, 660) styleMask:NSWindowStyleMaskTitled | NSWindowStyleMaskClosable | NSWindowStyleMaskMiniaturizable | NSWindowStyleMaskResizable | NSWindowStyleMaskFullSizeContentView backing:NSBackingStoreBuffered defer:YES];
            window[i].titlebarAppearsTransparent = YES;
            window[i].titleVisibility = NSWindowTitleHidden;
            window[i].title = @"BloodASR";
            window[i].contentMinSize = NSMakeSize(720, 500);
            window[i].backgroundColor = NSColor.whiteColor;
            window[i].appearance = [NSAppearance appearanceNamed:NSAppearanceNameAqua];
            window[i].delegate = self;
            p.layer.contentsGravity = kCAGravityTopLeft;
            [p registerForDraggedTypes:@[NSPasteboardTypeFileURL]];
        } else {
            NSPanel *q = [[NSPanel alloc] initWithContentRect:NSMakeRect(0, 0, PILL_W, PILL_H) styleMask:NSWindowStyleMaskBorderless | NSWindowStyleMaskNonactivatingPanel backing:NSBackingStoreBuffered defer:YES];
            q.opaque = NO;
            q.backgroundColor = NSColor.clearColor;
            q.hasShadow = NO;
            q.level = NSStatusWindowLevel;
            q.hidesOnDeactivate = NO;
            q.collectionBehavior = NSWindowCollectionBehaviorCanJoinAllSpaces | NSWindowCollectionBehaviorFullScreenAuxiliary;
            window[i] = q;
        }
        window[i].releasedWhenClosed = NO;
        window[i].contentView = p;
        [p measure];
    }
    [window[MAIN] center];
    [window[MAIN] makeFirstResponder:window[MAIN].contentView];
    NSMenu *bar = [NSMenu new], *app = [NSMenu new], *edit = [[NSMenu alloc] initWithTitle:@"Edit"];
    [app addItemWithTitle:@"Quit BloodASR" action:@selector(terminate:) keyEquivalent:@"q"];
    [edit addItemWithTitle:@"Copy" action:@selector(copy:) keyEquivalent:@"c"];
    [bar addItem:[NSMenuItem new]];
    [bar addItem:[NSMenuItem new]];
    bar.itemArray[0].submenu = app;
    bar.itemArray[1].submenu = edit;
    NSApp.mainMenu = bar;
    sign = [NSStatusBar.systemStatusBar statusItemWithLength:NSSquareStatusItemLength];
    sign.button.image = [NSImage imageWithSystemSymbolName:@"waveform" accessibilityDescription:@"BloodASR"];
    NSMenu *m = [NSMenu new];
    [m addItemWithTitle:@"Open BloodASR" action:@selector(open:) keyEquivalent:@""].target = self;
    [m addItemWithTitle:@"Speak" action:@selector(speak:) keyEquivalent:@""].target = self;
    [m addItem:NSMenuItem.separatorItem];
    [m addItemWithTitle:@"Quit" action:@selector(leave:) keyEquivalent:@""].target = self;
    sign.menu = m;
    [NSEvent addLocalMonitorForEventsMatchingMask:NSEventMaskFlagsChanged | NSEventMaskKeyDown | NSEventMaskKeyUp handler:^NSEvent *(NSEvent *e) { on_key(e); return e; }];
    watch_keys();
    dispatch_semaphore_signal(ready);
}
@end

static int arg_count;
static char **args;
static void *app_thread(void *unused) {
    int r = blood_main(arg_count, args);
    exit(r);
}

int main(int n, char **v) {
    @autoreleasepool {
        arg_count = n;
        args = v;
        ready = dispatch_semaphore_create(0);
        [NSApplication sharedApplication];
        [NSApp setActivationPolicy:NSApplicationActivationPolicyAccessory];
        Boss *b = [Boss new];
        NSApp.delegate = b;
        pthread_t t;
        pthread_attr_t a;
        pthread_attr_init(&a);
        pthread_attr_setstacksize(&a, 8 << 20);
        pthread_attr_set_qos_class_np(&a, QOS_CLASS_USER_INITIATED, 0);
        if (pthread_create(&t, &a, app_thread, NULL)) return 1;
        [NSApp run];
    }
    return 0;
}

int32_t asr_start(void) { dispatch_semaphore_wait(ready, DISPATCH_TIME_FOREVER); return 1; }
uint32_t asr_build(void) { return BUILD; }
void asr_quit(void) { dispatch_sync(dispatch_get_main_queue(), ^{ [window[MAIN] orderOut:nil]; [window[PILL] orderOut:nil]; [NSStatusBar.systemStatusBar removeStatusItem:sign]; }); }

void asr_show(uint32_t w, uint32_t on) {
    on_first(^{
        if (w == PILL) {
            if (on) {
                NSRect r = (NSScreen.mainScreen ?: NSScreen.screens.firstObject).visibleFrame;
                [window[PILL] setFrameOrigin:NSMakePoint(NSMidX(r) - PILL_W / 2, NSMinY(r) + 12)];
                [window[PILL] orderFrontRegardless];
            } else [window[PILL] orderOut:nil];
        } else if (on) {
            [NSApp setActivationPolicy:NSApplicationActivationPolicyRegular];
            [window[MAIN] deminiaturize:nil];
            [window[MAIN] makeKeyAndOrderFront:nil];
            [NSApp activateIgnoringOtherApps:YES];
            static dispatch_once_t once;
            dispatch_once(&once, ^{ if (!getenv("BLOODASR_FOLDER")) ask_to_type(YES); });
        } else [window[MAIN] orderOut:nil];
        tell(SHOWN, w, (int)on, 0, 0);
    });
}

void asr_command(uint32_t what) {
    on_first(^{ if (what == 0) [window[MAIN] miniaturize:nil]; else if (what == 1) [window[MAIN] zoom:nil]; else [window[MAIN] performClose:nil]; });
}
uint32_t asr_zoomed(void) { return 0; }

void asr_size(uint32_t w, int32_t *width, int32_t *height, float *s) { *width = across[w]; *height = tall[w]; *s = scale[w]; }

void asr_present(uint32_t w, const uint32_t *pixels, size_t n, int32_t width, int32_t height) {
    if (width <= 0 || height <= 0 || (size_t)width * height > n) return;
    @autoreleasepool {
        CFDataRef d = CFDataCreate(NULL, (const UInt8 *)pixels, (CFIndex)width * height * 4);
        CGDataProviderRef p = CGDataProviderCreateWithCFData(d);
        CGColorSpaceRef c = CGColorSpaceCreateWithName(kCGColorSpaceSRGB);
        CGBitmapInfo how = kCGBitmapByteOrder32Little | (CGBitmapInfo)(w == PILL ? kCGImageAlphaPremultipliedFirst : kCGImageAlphaNoneSkipFirst);
        id image = CFBridgingRelease(CGImageCreate(width, height, 8, 32, (size_t)width * 4, c, how, p, NULL, false, kCGRenderingIntentDefault));
        CGColorSpaceRelease(c);
        CGDataProviderRelease(p);
        CFRelease(d);
        on_first(^{
            [CATransaction begin];
            CATransaction.disableActions = YES;
            window[w].contentView.layer.contents = image;
            [CATransaction commit];
        });
    }
}

void asr_ask_open(void) {
    on_first(^{
        NSOpenPanel *p = [NSOpenPanel openPanel];
        [p beginSheetModalForWindow:window[MAIN] completionHandler:^(NSModalResponse r) { if (r == NSModalResponseOK && p.URL) tell_path(CHOSEN, p.URL.path); }];
    });
}

void asr_ask_save(const uint8_t *name, size_t len) {
    NSString *s = [[NSString alloc] initWithBytes:name length:len encoding:NSUTF8StringEncoding];
    on_first(^{
        NSSavePanel *p = [NSSavePanel savePanel];
        p.nameFieldStringValue = s ?: @"Subtitles.srt";
        [p beginSheetModalForWindow:window[MAIN] completionHandler:^(NSModalResponse r) { if (r == NSModalResponseOK && p.URL) tell_path(SAVE_TO, p.URL.path); }];
    });
}

static int32_t put(NSString *s, uint8_t *out, size_t size) {
    NSData *d = [s dataUsingEncoding:NSUTF8StringEncoding];
    if (d.length > size) return 0;
    [d getBytes:out length:d.length];
    return (int32_t)d.length;
}

int32_t asr_path(uint8_t *out, size_t size) {
    pthread_mutex_lock(&lock);
    NSString *p = path;
    pthread_mutex_unlock(&lock);
    return put(p, out, size);
}

int32_t asr_folder(uint8_t *out, size_t size) { return put(NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, YES).firstObject, out, size); }

// Opens a text in the program the person uses for that.
void asr_open_text(const uint8_t *path, size_t len) {
    @autoreleasepool {
        NSString *s = [[NSString alloc] initWithBytes:path length:len encoding:NSUTF8StringEncoding];
        if (s) on_first(^{ [NSWorkspace.sharedWorkspace openURL:[NSURL fileURLWithPath:s]]; });
    }
}

void asr_at_login(uint32_t on) { if (on) [SMAppService.mainAppService registerAndReturnError:nil]; else [SMAppService.mainAppService unregisterAndReturnError:nil]; }
uint32_t asr_is_at_login(void) { return SMAppService.mainAppService.status == SMAppServiceStatusEnabled; }

void asr_time(uint32_t *parts, size_t n) {
    time_t now = time(NULL);
    struct tm t;
    localtime_r(&now, &t);
    uint32_t all[6] = {t.tm_year + 1900, t.tm_mon + 1, t.tm_mday, t.tm_hour, t.tm_min, t.tm_sec};
    for (size_t i = 0; i < n && i < 6; i++) parts[i] = all[i];
}

// What the Activity Monitor shows as "Memory".
uint64_t asr_memory(void) {
    task_vm_info_data_t i;
    mach_msg_type_number_t n = TASK_VM_INFO_COUNT;
    return task_info(mach_task_self(), TASK_VM_INFO, (task_info_t)&i, &n) ? 0 : i.phys_footprint;
}

void asr_keys(uint32_t choice) { keys = choice; }

void asr_copy(const uint8_t *text, size_t len) {
    @autoreleasepool {
        NSString *s = [[NSString alloc] initWithBytes:text length:len encoding:NSUTF8StringEncoding];
        if (!s) return;
        [NSPasteboard.generalPasteboard clearContents];
        [NSPasteboard.generalPasteboard setString:s forType:NSPasteboardTypeString];
    }
}

// Writes into the program in front, as if typed. If the Mac does not allow it yet, the text can be pasted.
void asr_type(const uint8_t *text, size_t len) {
    @autoreleasepool {
        if (!AXIsProcessTrusted()) { asr_copy(text, len); on_first(^{ ask_to_type(YES); }); return; }
        const CGEventFlags any = kCGEventFlagMaskControl | kCGEventFlagMaskAlternate | kCGEventFlagMaskCommand | kCGEventFlagMaskShift;
        for (int wait = 0; wait < 100 && CGEventSourceFlagsState(kCGEventSourceStateHIDSystemState) & any; wait++) usleep(20000);
        NSString *s = [[NSString alloc] initWithBytes:text length:len encoding:NSUTF8StringEncoding];
        for (NSUInteger at = 0; at < s.length;) {
            // 20 letters at a time is what programs take; none is cut in two
            NSRange r = [s rangeOfComposedCharacterSequencesForRange:NSMakeRange(at, MIN(16, s.length - at))];
            unichar b[64];
            r.length = MIN(r.length, 64);
            [s getCharacters:b range:r];
            for (int down = 1; down >= 0; down--) {
                CGEventRef e = CGEventCreateKeyboardEvent(NULL, 0, down);
                CGEventSetFlags(e, 0);
                CGEventKeyboardSetUnicodeString(e, r.length, b);
                CGEventPost(kCGHIDEventTap, e);
                CFRelease(e);
            }
            at = r.location + r.length;
            usleep(4000);
        }
    }
}
