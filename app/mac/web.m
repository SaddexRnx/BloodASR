// Fetches a language, the only time the app uses the internet.
#import <Foundation/Foundation.h>
#include "../windows/system.h"

@interface Get : NSObject <NSURLSessionDataDelegate>
@property NSURLSession *session;
@property NSURLSessionDataTask *task;
@property NSMutableData *here;
@property NSCondition *news;
@property int64_t size;
@property BOOL over, failed;
@end

@implementation Get
- (void)URLSession:(NSURLSession *)s dataTask:(NSURLSessionDataTask *)t didReceiveResponse:(NSURLResponse *)r completionHandler:(void (^)(NSURLSessionResponseDisposition))go {
    NSInteger status = ((NSHTTPURLResponse *)r).statusCode;
    [self.news lock];
    self.size = status == 200 || status == 206 ? r.expectedContentLength : -1;
    self.failed = self.size < 0;
    [self.news signal];
    [self.news unlock];
    go(self.failed ? NSURLSessionResponseCancel : NSURLSessionResponseAllow);
}
- (void)URLSession:(NSURLSession *)s dataTask:(NSURLSessionDataTask *)t didReceiveData:(NSData *)d {
    [self.news lock];
    [self.here appendData:d];
    // what comes faster than it is read has to wait
    if (self.here.length > 4 << 20) [t suspend];
    [self.news signal];
    [self.news unlock];
}
- (void)URLSession:(NSURLSession *)s task:(NSURLSessionTask *)t didCompleteWithError:(NSError *)e {
    [self.news lock];
    self.over = YES;
    if (e) self.failed = YES;
    [self.news signal];
    [self.news unlock];
}
@end

// Only https. `size` becomes the number of bytes that will come. 0 if it fails.
uint64_t asr_get_open(const uint8_t *url, size_t len, const uint8_t *range, size_t range_len, uint64_t *size) {
    @autoreleasepool {
        NSURL *u = [NSURL URLWithString:[[NSString alloc] initWithBytes:url length:len encoding:NSUTF8StringEncoding] ?: @""];
        if (![u.scheme isEqual:@"https"]) return 0;
        NSMutableURLRequest *r = [NSMutableURLRequest requestWithURL:u cachePolicy:NSURLRequestReloadIgnoringLocalCacheData timeoutInterval:30];
        // the bytes as they are: their number has to be known
        [r setValue:@"identity" forHTTPHeaderField:@"Accept-Encoding"];
        if (range_len) [r setValue:[@"bytes=" stringByAppendingString:[[NSString alloc] initWithBytes:range length:range_len encoding:NSUTF8StringEncoding]] forHTTPHeaderField:@"Range"];
        Get *g = [Get new];
        g.news = [NSCondition new];
        g.here = [NSMutableData new];
        g.size = -2;
        g.session = [NSURLSession sessionWithConfiguration:NSURLSessionConfiguration.ephemeralSessionConfiguration delegate:g delegateQueue:nil];
        g.task = [g.session dataTaskWithRequest:r];
        [g.task resume];
        [g.news lock];
        while (g.size == -2 && !g.over) [g.news wait];
        BOOL good = g.size >= 0 && !g.failed;
        [g.news unlock];
        if (!good) { [g.session invalidateAndCancel]; return 0; }
        *size = (uint64_t)g.size;
        return (uint64_t)CFBridgingRetain(g);
    }
}

// 0 at the end, -1 if the connection broke.
int32_t asr_get_read(uint64_t get, uint8_t *out, size_t size) {
    @autoreleasepool {
        Get *g = (__bridge Get *)(void *)get;
        [g.news lock];
        while (!g.here.length && !g.over) [g.news wait];
        size_t n = MIN(size, g.here.length);
        if (n) {
            [g.here getBytes:out length:n];
            [g.here replaceBytesInRange:NSMakeRange(0, n) withBytes:NULL length:0];
            if (g.here.length < 1 << 20 && g.task.state == NSURLSessionTaskStateSuspended) [g.task resume];
        }
        int32_t r = n ? (int32_t)n : g.failed ? -1 : 0;
        [g.news unlock];
        return r;
    }
}

void asr_get_close(uint64_t get) {
    Get *g = CFBridgingRelease((void *)get);
    [g.session invalidateAndCancel];
}
