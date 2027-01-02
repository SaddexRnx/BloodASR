// For the test on a Mac: a window with a text box, as any other program has. What is in it goes into a file.
import AppKit
let app = NSApplication.shared
app.setActivationPolicy(.regular)
let window = NSWindow(contentRect: NSRect(x: 80, y: 420, width: 620, height: 240), styleMask: [.titled], backing: .buffered, defer: false)
window.title = "Another program"
let scroll = NSTextView.scrollableTextView()
let text = scroll.documentView as! NSTextView
text.font = .systemFont(ofSize: 22)
window.contentView = scroll
window.makeKeyAndOrderFront(nil)
window.makeFirstResponder(text)
app.activate(ignoringOtherApps: true)
Timer.scheduledTimer(withTimeInterval: 0.2, repeats: true) { _ in try? text.string.write(toFile: CommandLine.arguments[1], atomically: true, encoding: .utf8) }
Timer.scheduledTimer(withTimeInterval: 40, repeats: false) { _ in exit(0) }
app.run()
