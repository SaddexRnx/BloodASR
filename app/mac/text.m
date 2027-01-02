// Letters, drawn by the Mac itself into the app's own picture, in every script.
#import <Cocoa/Cocoa.h>
#import <CoreText/CoreText.h>
#include "../windows/system.h"

static CTFontRef typeface(float size, uint32_t bold) {
    static CTFontDescriptorRef file[2];
    static dispatch_once_t once;
    dispatch_once(&once, ^{
        NSArray *names = @[@"regular", @"bold"];
        for (int i = 0; i < 2; i++) {
            NSURL *u = [NSBundle.mainBundle URLForResource:names[i] withExtension:@"ttf"];
            NSArray *found = u ? CFBridgingRelease(CTFontManagerCreateFontDescriptorsFromURL((__bridge CFURLRef)u)) : nil;
            if (found.count) file[i] = (CTFontDescriptorRef)CFBridgingRetain(found[0]);
        }
    });
    if (file[bold]) return CTFontCreateWithFontDescriptor(file[bold], size, NULL);
    return (CTFontRef)CFBridgingRetain([NSFont systemFontOfSize:size weight:bold ? NSFontWeightSemibold : NSFontWeightRegular]);
}

static NSString *string_of(const uint8_t *text, size_t len) { return [[NSString alloc] initWithBytes:text length:len encoding:NSUTF8StringEncoding] ?: @""; }

static CGColorRef color_of(uint32_t c) CF_RETURNS_RETAINED { return CGColorCreateSRGB((c >> 16 & 255) / 255.0, (c >> 8 & 255) / 255.0, (c & 255) / 255.0, 1); }

static NSMutableAttributedString *dressed(NSString *s, float size, uint32_t bold, uint32_t rtl) {
    CTFontRef f = typeface(size, bold);
    CTWritingDirection d = rtl ? kCTWritingDirectionRightToLeft : kCTWritingDirectionLeftToRight;
    CTParagraphStyleSetting one = {kCTParagraphStyleSpecifierBaseWritingDirection, sizeof d, &d};
    CTParagraphStyleRef p = CTParagraphStyleCreate(&one, 1);
    NSMutableAttributedString *a = [[NSMutableAttributedString alloc] initWithString:s attributes:@{(id)kCTFontAttributeName: (__bridge id)f, (id)kCTParagraphStyleAttributeName: (__bridge id)p}];
    CFRelease(p);
    CFRelease(f);
    return a;
}

// The lines of a text that is not to be wider than `width`.
static NSArray *lines_of(NSAttributedString *a, float width) {
    NSMutableArray *out = [NSMutableArray new];
    CTTypesetterRef t = CTTypesetterCreateWithAttributedString((__bridge CFAttributedStringRef)a);
    for (CFIndex at = 0; at < (CFIndex)a.length;) {
        CFIndex n = CTTypesetterSuggestLineBreak(t, at, width);
        if (n <= 0) break;
        [out addObject:CFBridgingRelease(CTTypesetterCreateLine(t, CFRangeMake(at, n)))];
        at += n;
    }
    CFRelease(t);
    return out;
}

// Every line is as high as the next, whatever script it holds.
static float line_height(float size) { return roundf(size * 1.55f); }

static double seen_width(CTLineRef l) { return CTLineGetTypographicBounds(l, NULL, NULL, NULL) - CTLineGetTrailingWhitespaceWidth(l); }

int32_t asr_measure(const uint8_t *text, size_t len, float size, uint32_t bold, float width, uint32_t rtl, float *w, float *h) {
    @autoreleasepool {
        NSArray *all = lines_of(dressed(string_of(text, len), size, bold, rtl), width);
        *w = 0;
        for (id l in all) *w = fmaxf(*w, (float)CTLineGetTypographicBounds((__bridge CTLineRef)l, NULL, NULL, NULL));
        *h = MAX(all.count, 1) * line_height(size);
        return (int32_t)all.count;
    }
}

// Which letter of the text (a byte of it) lies at x, y. -1 if there is none.
int32_t asr_letter_at(const uint8_t *text, size_t len, float size, uint32_t bold, float width, uint32_t rtl, float x, float y) {
    @autoreleasepool {
        NSString *s = string_of(text, len);
        NSArray *all = lines_of(dressed(s, size, bold, rtl), width);
        int row = (int)floorf(y / line_height(size));
        if (row < 0 || row >= (int)all.count) return -1;
        CTLineRef l = (__bridge CTLineRef)all[row];
        double wide = seen_width(l), from = rtl ? width - wide : 0;
        if (x < from || x > from + wide) return -1;
        CFRange r = CTLineGetStringRange(l);
        for (CFIndex i = r.location; i < r.location + r.length; i++) {
            CGFloat a = CTLineGetOffsetForStringIndex(l, i, NULL), b = CTLineGetOffsetForStringIndex(l, i + 1, NULL);
            if (x - from >= fmin(a, b) && x - from < fmax(a, b)) {
                NSRange whole = [s rangeOfComposedCharacterSequenceAtIndex:i];
                return (int32_t)[[s substringToIndex:whole.location] lengthOfBytesUsingEncoding:NSUTF8StringEncoding];
            }
        }
        return -1;
    }
}

// look: 1 right to left, 2 centred, 4 one line that ends in "…". Letters from `soft_from` to `soft_to` get the colour `soft`.
void asr_text(uint32_t *pixels, size_t count, int32_t w, int32_t h, const uint8_t *text, size_t len, float size, uint32_t bold,
              float x, float y, float width, uint32_t look, uint32_t color, uint32_t soft, uint32_t soft_from, uint32_t soft_to, int32_t top, int32_t bottom) {
    if (w <= 0 || h <= 0 || (size_t)w * h > count) return;
    top = MAX(top, 0);
    bottom = MIN(bottom, h);
    if (bottom <= top) return;
    @autoreleasepool {
        NSString *s = string_of(text, len);
        NSMutableAttributedString *a = dressed(s, size, bold, look & 1);
        CGColorRef c = color_of(color), other = color_of(soft);
        [a addAttribute:(id)kCTForegroundColorAttributeName value:(__bridge id)c range:NSMakeRange(0, a.length)];
        if (soft_from < len) {
            NSUInteger from = string_of(text, soft_from).length, to = soft_to < len ? string_of(text, soft_to).length : a.length;
            if (from < to && to <= a.length) [a addAttribute:(id)kCTForegroundColorAttributeName value:(__bridge id)other range:NSMakeRange(from, to - from)];
        }
        NSArray *all;
        if (look & 4) {
            CTLineRef l = CTLineCreateWithAttributedString((__bridge CFAttributedStringRef)a);
            NSMutableAttributedString *d = dressed(@"…", size, bold, look & 1);
            [d addAttribute:(id)kCTForegroundColorAttributeName value:(__bridge id)c range:NSMakeRange(0, 1)];
            CTLineRef dots = CTLineCreateWithAttributedString((__bridge CFAttributedStringRef)d);
            CTLineRef cut = CTLineCreateTruncatedLine(l, width, kCTLineTruncationEnd, dots);
            CFRelease(dots);
            CFRelease(l);
            all = cut ? @[CFBridgingRelease(cut)] : @[];
        } else all = lines_of(a, width);
        CGColorSpaceRef space = CGColorSpaceCreateWithName(kCGColorSpaceSRGB);
        CGContextRef g = CGBitmapContextCreate(pixels, w, h, 8, (size_t)w * 4, space, (CGBitmapInfo)kCGImageAlphaPremultipliedFirst | kCGBitmapByteOrder32Little);
        CGColorSpaceRelease(space);
        if (g) {
            // the Mac counts from the bottom of the picture
            CGContextClipToRect(g, CGRectMake(0, h - bottom, w, bottom - top));
            CGContextSetShouldSmoothFonts(g, false);
            float line = y + roundf(size * 1.14f);
            for (id o in all) {
                CTLineRef l = (__bridge CTLineRef)o;
                double free_ = width - seen_width(l);
                CGContextSetTextPosition(g, x + (look & 2 ? free_ / 2 : look & 1 ? free_ : 0), h - line);
                if (line > top - size && line < bottom + 2 * size) CTLineDraw(l, g);
                line += line_height(size);
            }
            CGContextRelease(g);
        }
        CGColorRelease(c);
        CGColorRelease(other);
    }
}
