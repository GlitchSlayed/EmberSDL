#import <Cocoa/Cocoa.h>

// The view is owned by the SDL-managed NSWindow. Never retain or transfer it.
void *ember_cocoa_content_view(void *native_window) {
    NSWindow *window = (__bridge NSWindow *)native_window;
    return (__bridge void *)[window contentView];
}
