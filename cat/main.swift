// 노란 고양이 - 모든 디스플레이 위를 돌아다니는 고양이 (macOS)
import Cocoa
import ServiceManagement
import WebKit

// 앱이 활성화되지 않은 상태에서도 첫 클릭이 바로 고양이에게 전달되도록 한다.
final class PetView: WKWebView {
    override func acceptsFirstMouse(for event: NSEvent?) -> Bool { return true }
    // 웹 기본 메뉴(Reload 등)는 비워서 뜨지 않게 하고, 앱 메뉴를 대신 쓴다.
    override func willOpenMenu(_ menu: NSMenu, with event: NSEvent) { menu.removeAllItems() }
}

// 디스플레이 하나에 투명 창 하나. 0번이 움직임을 계산하고 나머지는 그 상태를 받아 그린다.
final class Stage {
    let panel: NSPanel
    let web: PetView
    var ready = false
    init(panel: NSPanel, web: PetView) {
        self.panel = panel
        self.web = web
    }
}

// 로그인 항목 등록 (macOS 13 이상). 시스템 설정 > 일반 > 로그인 항목에서도 끌 수 있다.
enum LoginItem {
    static var isOn: Bool {
        if #available(macOS 13.0, *) { return SMAppService.mainApp.status == .enabled }
        return false
    }
    static func set(_ on: Bool) -> String {
        guard #available(macOS 13.0, *) else { return "macOS 13 이상이 필요합니다" }
        let service = SMAppService.mainApp
        do {
            if on { try service.register() } else { try service.unregister() }
        } catch {
            return "실패: \(error.localizedDescription)"
        }
        switch service.status {
        case .enabled: return "켜짐"
        case .requiresApproval: return "시스템 설정 > 일반 > 로그인 항목에서 허용이 필요합니다"
        default: return "꺼짐"
        }
    }
}

final class AppDelegate: NSObject, NSApplicationDelegate, WKScriptMessageHandler, WKNavigationDelegate {
    var stages: [Stage] = []
    var item: NSStatusItem!
    var hideItem: NSMenuItem!
    var roamItem: NSMenuItem!
    var livelyItem: NSMenuItem!
    var loginItem: NSMenuItem!
    var boxes: [NSRect] = []
    var timer: Timer?
    var tick = 0
    var lastWindows = ""
    var hidden = false
    var size = 100

    // 전체 좌표계의 원점: 모든 디스플레이를 감싸는 사각형의 왼쪽 위
    var origin: NSPoint {
        let frames = NSScreen.screens.map { $0.frame }
        return NSPoint(x: frames.map { $0.minX }.min() ?? 0, y: frames.map { $0.maxY }.max() ?? 0)
    }

    func applicationDidFinishLaunching(_ note: Notification) {
        layout()
        buildMenu()
        // 고양이 위에 마우스가 있을 때만 클릭을 받고, 나머지는 뒤쪽 창으로 통과시킨다.
        let t = Timer(timeInterval: 0.08, target: self, selector: #selector(trackMouse), userInfo: nil, repeats: true)
        RunLoop.main.add(t, forMode: .common)
        timer = t
        NotificationCenter.default.addObserver(self, selector: #selector(layout),
            name: NSApplication.didChangeScreenParametersNotification, object: nil)
    }

    func makeStage() -> Stage {
        let config = WKWebViewConfiguration()
        config.userContentController.add(self, name: "corgi")
        let panel = NSPanel(contentRect: NSRect(x: 0, y: 0, width: 800, height: 600),
                            styleMask: [.borderless, .nonactivatingPanel],
                            backing: .buffered, defer: false)
        panel.isOpaque = false
        panel.backgroundColor = .clear
        panel.hasShadow = false
        panel.hidesOnDeactivate = false
        panel.isReleasedWhenClosed = false
        panel.level = .floating
        panel.ignoresMouseEvents = true
        panel.collectionBehavior = [.canJoinAllSpaces, .stationary, .fullScreenAuxiliary, .ignoresCycle]
        let web = PetView(frame: NSRect(x: 0, y: 0, width: 800, height: 600), configuration: config)
        web.autoresizingMask = [.width, .height]
        web.setValue(false, forKey: "drawsBackground")
        web.navigationDelegate = self
        panel.contentView = web
        return Stage(panel: panel, web: web)
    }

    // 디스플레이를 연결하거나 뺄 때도 다시 불린다.
    @objc func layout() {
        let screens = NSScreen.screens
        if screens.isEmpty { return }
        while stages.count > screens.count {
            let s = stages.removeLast()
            s.web.configuration.userContentController.removeAllScriptMessageHandlers()
            s.panel.close()
        }
        for (i, screen) in screens.enumerated() {
            let isNew = i >= stages.count
            if isNew { stages.append(makeStage()) }
            let stage = stages[i]
            stage.panel.setFrame(screen.visibleFrame, display: true)
            if isNew, let file = Bundle.main.url(forResource: "index", withExtension: "html"),
               let url = URL(string: file.absoluteString + "#app") {
                stage.web.loadFileURL(url, allowingReadAccessTo: file.deletingLastPathComponent())
            }
            if !hidden { stage.panel.orderFrontRegardless() }
        }
        lastWindows = ""
        setup()
    }

    func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
        for s in stages where s.web === webView { s.ready = true }
        setup()
    }

    func setup() {
        let o = origin
        let list = stages.map { s -> String in
            let f = s.panel.frame
            return "{x:\(Int(f.minX - o.x)),y:\(Int(o.y - f.maxY)),w:\(Int(f.width)),h:\(Int(f.height))}"
        }.joined(separator: ",")
        for (i, s) in stages.enumerated() where s.ready {
            run(s, "corgi.setup(\(i),[\(list)])")
        }
        // 새로고침 뒤에도 고른 설정은 그대로 둔다
        if roamItem != nil {
            js("corgi.size(\(Double(size) / 100));corgi.roam(\(roamItem.state == .on));corgi.lively(\(livelyItem.state == .on))")
        }
    }

    @objc func trackMouse() {
        let m = NSEvent.mouseLocation
        let o = origin
        let p = NSPoint(x: m.x - o.x, y: o.y - m.y)
        // 버튼을 누르고 있는 동안에는 바꾸지 않아 드래그가 끊기지 않는다.
        if NSEvent.pressedMouseButtons == 0 {
            let over = boxes.contains { $0.contains(p) }
            for s in stages { s.panel.ignoresMouseEvents = !(over && s.panel.frame.contains(m)) }
        }
        tick += 1
        if tick % 3 == 0 && !hidden { sendWindows() }
    }

    // 열려 있는 창의 위치와 크기만 읽어(제목·내용은 읽지 않음) 고양이의 발판으로 넘긴다.
    func sendWindows() {
        guard let list = CGWindowListCopyWindowInfo([.optionOnScreenOnly, .excludeDesktopElements],
                                                    kCGNullWindowID) as? [[String: Any]],
              let primary = NSScreen.screens.first else { return }
        let o = origin
        let dy = Double(o.y - primary.frame.maxY)
        let me = Int(ProcessInfo.processInfo.processIdentifier)
        var rows: [String] = []
        for w in list {
            guard let layer = w[kCGWindowLayer as String] as? NSNumber, layer.intValue == 0,
                  let pid = w[kCGWindowOwnerPID as String] as? NSNumber, pid.intValue != me,
                  let num = w[kCGWindowNumber as String] as? NSNumber,
                  let b = w[kCGWindowBounds as String] as? [String: NSNumber],
                  let x = b["X"], let y = b["Y"], let bw = b["Width"], let bh = b["Height"] else { continue }
            if let a = w[kCGWindowAlpha as String] as? NSNumber, a.doubleValue < 0.1 { continue }
            let px = Int(x.doubleValue - Double(o.x))
            let py = Int(y.doubleValue + dy)
            rows.append("[\(num.intValue),\(px),\(py),\(bw.intValue),\(bh.intValue)]")
        }
        let text = "[" + rows.joined(separator: ",") + "]"
        if text != lastWindows || tick % 60 == 0 {
            lastWindows = text
            js("corgi.wins(\(text))")
        }
    }

    func userContentController(_ c: WKUserContentController, didReceive message: WKScriptMessage) {
        guard let body = message.body as? [String: Any] else { return }
        if let rows = body["boxes"] as? [[NSNumber]] {
            boxes = rows.filter { $0.count == 4 }.map {
                NSRect(x: $0[0].doubleValue, y: $0[1].doubleValue,
                       width: $0[2].doubleValue, height: $0[3].doubleValue)
            }
        }
        if let state = body["state"] as? String, !hidden {
            for s in stages.dropFirst() where s.ready { run(s, "corgi.state(\(state))") }
        }
        if body["menu"] as? Bool == true {
            DispatchQueue.main.async { self.popMenu() }
        }
        if let p = body["ptr"] as? [Any], p.count == 3,
           let kind = p[0] as? String, ["down", "move", "up", "cancel", "menu"].contains(kind),
           let x = p[1] as? NSNumber, let y = p[2] as? NSNumber {
            js("corgi.ptr('\(kind)',\(x.doubleValue),\(y.doubleValue))")
        }
    }

    // 동물 위에서 우클릭(control+클릭)했을 때 뜨는 메뉴
    func popMenu() {
        let menu = NSMenu()
        func add(_ title: String, _ action: Selector) {
            let i = NSMenuItem(title: title, action: action, keyEquivalent: "")
            i.target = self
            menu.addItem(i)
        }
        add("이 고양이 내보내기", #selector(removeOne))
        add("한 마리 더", #selector(more))
        add("낮잠 / 깨우기", #selector(nap))
        menu.addItem(NSMenuItem.separator())
        add("새로고침", #selector(reload))
        add("잠깐 숨기기", #selector(toggle))
        add("종료", #selector(quit))
        menu.popUp(positioning: nil, at: NSEvent.mouseLocation, in: nil)
    }

    func buildMenu() {
        item = NSStatusBar.system.statusItem(withLength: NSStatusItem.variableLength)
        item.button?.title = "🐱"
        let menu = NSMenu()
        func add(_ title: String, _ action: Selector, _ key: String = "") -> NSMenuItem {
            let i = NSMenuItem(title: title, action: action, keyEquivalent: key)
            i.target = self
            menu.addItem(i)
            return i
        }
        _ = add("그르릉", #selector(purr))
        _ = add("스크래칭 하기", #selector(shake))
        _ = add("기지개 켜기", #selector(yawn))
        _ = add("털실 던지기", #selector(ball))
        _ = add("낮잠 / 깨우기", #selector(nap))
        menu.addItem(NSMenuItem.separator())
        _ = add("한 마리 더", #selector(more))
        _ = add("한 마리만 남기기", #selector(one))
        menu.addItem(NSMenuItem.separator())
        for (title, tag) in [("작게", 70), ("보통", 100), ("크게", 140)] {
            add(title, #selector(resize(_:))).tag = tag
        }
        menu.addItem(NSMenuItem.separator())
        roamItem = add("창 위·다른 화면으로 다니기", #selector(roam))
        roamItem.state = .on
        livelyItem = add("신나게 뛰어다니기", #selector(lively))
        loginItem = add("맥 켤 때 자동 실행", #selector(login))
        loginItem.state = LoginItem.isOn ? .on : .off
        hideItem = add("잠깐 숨기기", #selector(toggle))
        _ = add("새로고침", #selector(reload))
        _ = add("종료", #selector(quit), "q")
        item.menu = menu
    }

    func run(_ s: Stage, _ code: String) { s.web.evaluateJavaScript(code + ";0", completionHandler: nil) }
    func js(_ code: String) {
        if let s = stages.first, s.ready { run(s, code) }
    }
    @objc func shake() { js("corgi.shake()") }
    @objc func ball() { js("corgi.ball()") }
    @objc func more() { js("corgi.add()") }
    @objc func purr() { js("corgi.purr()") }
    @objc func yawn() { js("corgi.yawn()") }
    @objc func one() { js("corgi.one()") }
    @objc func nap() { js("corgi.nap()") }
    @objc func resize(_ sender: NSMenuItem) {
        size = sender.tag
        js("corgi.size(\(Double(size) / 100))")
    }
    @objc func removeOne() { js("corgi.remove()") }
    @objc func reload() {
        boxes = []
        lastWindows = ""
        for s in stages {
            s.ready = false
            s.web.reload()
        }
    }
    @objc func roam() {
        let on = roamItem.state != .on
        roamItem.state = on ? .on : .off
        js("corgi.roam(\(on))")
    }
    @objc func lively() {
        let on = livelyItem.state != .on
        livelyItem.state = on ? .on : .off
        js("corgi.lively(\(on))")
    }
    @objc func login() {
        _ = LoginItem.set(!LoginItem.isOn)
        loginItem.state = LoginItem.isOn ? .on : .off
    }
    @objc func toggle() {
        hidden.toggle()
        for s in stages {
            if hidden { s.panel.orderOut(nil) } else { s.panel.orderFrontRegardless() }
        }
        hideItem.title = hidden ? "다시 부르기" : "잠깐 숨기기"
    }
    @objc func quit() { NSApp.terminate(nil) }
}

// 설치 스크립트에서 자동 실행만 켜고 끝낼 때 쓴다.
if CommandLine.arguments.contains("--login-on") {
    print("맥 켤 때 자동 실행: " + LoginItem.set(true))
    exit(0)
}

let app = NSApplication.shared
let delegate = AppDelegate()
app.delegate = delegate
app.setActivationPolicy(.accessory)
app.run()
