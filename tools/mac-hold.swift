// For the test on a Mac: holds Control and Option for some seconds, as a person would.
import CoreGraphics
import Foundation
let seconds = Double(CommandLine.arguments[1])!
func key(_ code: CGKeyCode, _ down: Bool, _ flags: CGEventFlags) {
    let e = CGEvent(keyboardEventSource: CGEventSource(stateID: .hidSystemState), virtualKey: code, keyDown: down)!
    e.type = .flagsChanged
    e.flags = flags
    e.post(tap: .cghidEventTap)
    usleep(30000)
}
key(59, true, .maskControl)
key(58, true, [.maskControl, .maskAlternate])
Thread.sleep(forTimeInterval: seconds)
key(58, false, .maskControl)
key(59, false, [])
