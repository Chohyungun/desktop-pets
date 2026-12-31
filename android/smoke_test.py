"""에뮬레이터에 앱을 깔고 기본 동작을 확인한다. 사용법: python3 smoke_test.py 기본판.apk 결과폴더 버튼판.apk"""
import os
import re
import subprocess
import sys
import time

APK, OUT, BUTTONS = sys.argv[1:4]
APP = "io.github.chohyungun.desktoppets"
os.makedirs(OUT, exist_ok=True)


def adb(*args):
    return subprocess.run(["adb", *args], capture_output=True, text=True, timeout=120).stdout


def sh(cmd):
    return adb("shell", cmd)


def shot(name):
    with open(f"{OUT}/{name}.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60).stdout)


def windows():
    """떠 있는 동물 창의 이름과 위치"""
    found = {}
    for block in re.split(r"\n  Window #", sh("dumpsys window windows")):
        name = re.search(r"(pet-\w+)\}", block.split("\n", 1)[0])
        frame = re.search(r"\bframe=\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", block) or re.search(r"mFrame=\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", block)
        if name and frame:
            shown = "isVisible=true" in block or "mHasSurface=true" in block
            found[name[1]] = (*map(int, frame.groups()), shown)
    return found


def track(action, count):
    """기기 안에서 action을 실행하며 창 아래쪽 끝의 위치를 촘촘히 읽는다"""
    out = sh(f"{action}; for i in $(seq {count}); do dumpsys window windows | grep -E '^  Window #|rame='; done; wait")
    path, name = {}, None
    for line in out.splitlines():
        if line.startswith("  Window #"):
            m = re.search(r"(pet-\w+)\}", line)
            name = m and m[1]
        elif name:
            m = re.search(r"(?:\bframe|mFrame)=\[-?\d+,-?\d+\]\[-?\d+,(-?\d+)\]", line)
            if m:
                path.setdefault(name, []).append(int(m[1]))
                name = None
    return path


def find(text, tries=5):
    """화면에서 글자를 찾아 가운데 좌표를 돌려준다"""
    for _ in range(tries):
        sh("uiautomator dump /sdcard/ui.xml")
        m = re.search(rf'text="{text}"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', sh("cat /sdcard/ui.xml"))
        if m:
            a, b, c, d = map(int, m.groups())
            return (a + c) // 2, (b + d) // 2
        time.sleep(1)
    return None


def tap(text):
    at = find(text)
    check(f"'{text}' 찾기", at is not None)
    if at:
        sh(f"input tap {at[0]} {at[1]}")


failed = []


def check(name, ok, detail=""):
    print("통과" if ok else "실패", name, detail, flush=True)
    if not ok:
        failed.append(name)


def body(w):
    return (w[0] + w[2]) // 2, w[3] - (w[3] - w[1]) // 4


def calm(name):
    """헤엄을 마치고 바닥에 멈춰 서서 다른 동물과 겹치지 않을 때까지 기다린다"""
    end = time.time() + 150
    while time.time() < end:
        a = windows().get(name)
        time.sleep(0.4)
        now = windows()
        alone = all(n == name or v[2] < a[0] or v[0] > a[2] for n, v in now.items() if n.startswith("pet-") and a)
        if a and alone and a == now.get(name) and a[3] > height * 0.85:
            return a
    return windows()[name]


width, height = map(int, re.search(r"(\d+)x(\d+)", sh("wm size")).groups())
dp = int(re.search(r"(\d+)", sh("wm density"))[1]) / 160
api = int(sh("getprop ro.build.version.sdk"))
print("API", api, width, height, "dp", dp, re.search(r"Current WebView.*", sh("dumpsys webviewupdate")))

# 막 켜진 에뮬레이터는 느려서 응답 없음 창이 뜨곤 한다
sh("settings put global hide_error_dialogs 1")
time.sleep(20)
adb("logcat", "-c")
print(adb("install", "-r", APK))
sh(f"am start -W -n {APP}/.MainActivity")
time.sleep(4)
shot("1-permission")
sh(f"appops set {APP} SYSTEM_ALERT_WINDOW allow")
if api >= 33:
    sh(f"pm grant {APP} android.permission.POST_NOTIFICATIONS")
sh(f"am force-stop {APP}")
sh(f"am start -W -n {APP}/.MainActivity")
time.sleep(3)
for name in ("까만 코기", "노란 고양이"):
    tap(name)
if not find("불러내기", 1):
    sh(f"input swipe {width // 2} {height * 3 // 4} {width // 2} {height // 4} 300")
    time.sleep(1)
shot("2-settings")
tap("불러내기")
time.sleep(12)
w = windows()
check("세 마리 표시", {"pet-corgi", "pet-black", "pet-cat"} <= set(w), str(w))
shot("3-app")

sh("input keyevent HOME")
time.sleep(3)
shot("4-home")
seen = {n: set() for n in w}
# 셋 다 쉬고 있을 때도 있어서 움직일 때까지 기다린다
for _ in range(120):
    for n, v in windows().items():
        seen.setdefault(n, set()).add(v[:2])
    if any(len(v) > 3 for v in seen.values()):
        break
    time.sleep(0.5)
check("움직임", any(len(v) > 3 for v in seen.values()), str({k: len(v) for k, v in seen.items()}))
check("화면 안에 있음", all(-60 * dp < v[0] and v[2] < width + 60 * dp and v[3] <= height for v in windows().values()), str(windows()))

# 동물이 없는 곳은 뒤에 있는 앱이 눌려야 한다
sh("am start -W -a android.settings.SETTINGS")
time.sleep(3)
before = re.search(r"m?ResumedActivity.*", sh("dumpsys activity activities"))[0]
sh(f"input tap {width // 2} {height // 2}")
time.sleep(3)
after = re.search(r"m?ResumedActivity.*", sh("dumpsys activity activities"))[0]
check("뒤쪽 앱 터치", before != after, after)
shot("5-settings-app")
sh("input keyevent HOME")
time.sleep(2)

x, y = body(calm("pet-corgi"))
sh(f"input tap {x} {y}")
time.sleep(0.5)
shot("6-pat")

x, y = body(calm("pet-cat"))
path = track(f"input swipe {x} {y} {width // 2} {height // 3} 5000 & true", 60).get("pet-cat", [])
check("끌어서 옮기기", path and min(path) < height * 0.6, f"{min(path, default=None)} ({len(path)}번 읽음)")
x, y = body(calm("pet-cat"))
sh(f"input swipe {x} {y} {width // 2} {height // 3} 3000 & sleep 2; screencap -p /sdcard/drag.png; wait")
adb("pull", "/sdcard/drag.png", f"{OUT}/7-drag.png")
time.sleep(2)
now = calm("pet-cat")
check("놓으면 헤엄치다 내려앉기", now[3] > height * 0.85, str(now))

for pet, name in (("pet-cat", "8-menu-cat"), ("pet-corgi", "9-menu-corgi")):
    x, y = body(calm(pet))
    sh(f"input swipe {x} {y} {x} {y} 900")
    time.sleep(1.2)
    m = windows().get("pet-menu")
    check(f"{pet} 메뉴", bool(m), str(m))
    shot(name)
    if not m:
        continue
    if pet == "pet-cat":
        sh(f"input tap {width // 2} {height // 3}")
        time.sleep(1)
        check("바깥을 누르면 메뉴 닫힘", "pet-menu" not in windows())
    else:
        rows = round((m[3] - m[1] - 12 * dp) / (44 * dp))
        big = windows()["pet-corgi"]
        sh(f"input tap {m[0] + (m[2] - m[0]) * 3 // 4} {int(m[1] + (6 + 44 * (rows - 3.5)) * dp)}")
        time.sleep(1.5)
        now = windows()["pet-corgi"]
        check("크게", now[2] - now[0] > big[2] - big[0], f"{big} {now}")
        sh(f"input tap {(m[0] + m[2]) // 2} {int(m[1] + 28 * dp)}")
        time.sleep(1.2)
        shot("10-ball")

x, y = body(calm("pet-black"))
sh(f"input swipe {x} {y} {x} {y} 900")
time.sleep(1.2)
m = windows().get("pet-menu")
count = len([n for n in windows() if n != "pet-menu"])
if m:
    # 겹쳐 있으면 위에 있는 동물의 메뉴가 열린다. 고양이 메뉴는 두 줄이 더 길다.
    rows = round((m[3] - m[1] - 12 * dp) / (44 * dp))
    sh(f"input tap {(m[0] + m[2]) // 2} {int(m[1] + (6 + 44 * (rows - 2.5)) * dp)}")
    time.sleep(1.5)
check("들여보내기", "pet-menu" not in windows() and len(windows()) == count - 1, str(windows()))

sh("settings put system accelerometer_rotation 0")
sh(f"am start -W -n {APP}/.MainActivity")
path = track("settings put system user_rotation 1", 60)
# 세로 화면일 때 읽은 위치는 뺀다
path = {n: [y for y in v if y <= width] for n, v in path.items()}
check("화면을 돌리면 떨어짐", path and all(v and min(v) < width * 0.75 for v in path.values()),
      str({n: v[:1] + [min(v, default=None)] + v[-1:] + [f"{len(v)}번 읽음"] for n, v in path.items()}))
time.sleep(5)
shot("11-landscape")
w = windows()
check("바닥에 내려앉기", all(v[3] > width * 0.9 for v in w.values()), str(w))
check("가로 화면", all(v[3] <= width and v[2] <= height + 60 * dp for v in w.values()), str(w))
sh("settings put system user_rotation 0")
time.sleep(4)
check("세로로 돌아옴", all(v[3] > height * 0.6 and v[2] < width + 60 * dp for v in windows().values()), str(windows()))
sh("input keyevent HOME")

print("화면 켬:", sh("top -b -n 2 -d 5 | grep '[d]esktoppets' | tail -1"))
pid = sh(f"pidof {APP}").strip()
print(sh(f"top -H -b -n 2 -d 5 -p {pid} -o %CPU,CMD | tail -n 14"))
print(sh(f"dumpsys gfxinfo {APP} | grep -E 'Total frames|Pipeline'"))
sh("input keyevent SLEEP")
time.sleep(4)
print("화면 끔:", sh("top -b -n 2 -d 5 | grep '[d]esktoppets' | tail -1"))
sh("input keyevent WAKEUP")
sh("wm dismiss-keyguard")
time.sleep(4)
shot("12-wake")
check("화면을 켜면 다시 나옴", "pet-corgi" in windows())
print(sh(f"dumpsys meminfo {APP} | grep -E 'TOTAL PSS|TOTAL:'"))

sh("cmd statusbar expand-notifications")
time.sleep(2)
shot("13-notification")
at = find("숨기기", 2)
if not at and (title := find("동물이 화면 위에 나와 있어요", 2)):
    sh(f"input swipe {title[0]} {title[1]} {title[0]} {title[1] + 500} 400")
    time.sleep(1)
    at = find("숨기기", 3)
check("알림의 숨기기", at is not None)
if at:
    sh(f"input tap {at[0]} {at[1]}")
    time.sleep(2)
    shot("14-hidden")
    check("끄기 버튼", find("끄기", 3) is not None)
    tap("끄기")
    time.sleep(2)
    check("끄면 모두 사라짐", not windows(), str(windows()))

sh("cmd statusbar collapse")
moved = set()
for i in range(8):
    sh(f"am force-stop {APP}")
    sh(f"am start -W -n {APP}/.MainActivity")
    time.sleep(1)
    at = find("불러내기") or (0, 0)
    sh(f"input tap {at[0]} {at[1]}")
    time.sleep(6)
    shot(f"15-restart-{i + 1}")
    a = windows()
    for _ in range(6):
        time.sleep(1)
        b = windows()
        for n in b:
            if a.get(n, b[n])[:2] != b[n][:2]:
                moved.add((i, n))
    check(f"다시 켜기 {i + 1}", len(b) == 2 and all(v[1] > 0 for v in b.values()), str(b))


def swim(name):
    """메뉴에서 헤엄치기를 누른다"""
    for _ in range(3):
        x, y = body(calm(name))
        sh(f"input swipe {x} {y} {x} {y} 900")
        time.sleep(1.5)
        m = windows().get("pet-menu")
        if m:
            rows = round((m[3] - m[1] - 12 * dp) / (44 * dp))
            sh(f"input tap {(m[0] + m[2]) // 2} {int(m[1] + (6 + 44 * (rows - 5.5)) * dp)}")
            time.sleep(1.5)
            return True
    return False


def passing(name):
    """창이 터치를 통과시키는지"""
    for block in re.split(r"\n  Window #", sh("dumpsys window windows")):
        if name + "}" in block.split("\n", 1)[0]:
            return "NOT_TOUCHABLE" in block
    return False


def drawer():
    """앱 서랍이 열려 있는지"""
    for _ in range(3):
        sh("rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml")
        ui = sh("cat /sdcard/ui.xml")
        if "<node" in ui:
            return "apps_list_view" in ui
    return False


sh(f"am start -W -n {APP}/.MainActivity")
time.sleep(1)
tap("노란 고양이")
# 설정 화면은 다른 앱의 창을 가리므로 홈 화면에서 본다. 동물 위에서 쓸어 올려도 앱 서랍이 열려야 한다
sh("input keyevent HOME")
time.sleep(2)
check("앱 서랍이 닫혀 있음", not drawer())
check("헤엄 메뉴", swim("pet-corgi"))
high, through, opened = height, 0, False
for i in range(150):
    v = windows()["pet-corgi"]
    high = min(high, v[3])
    if height * 0.3 < v[3] < height * 0.75 and passing("pet-corgi"):
        if not through:
            shot("16-swim")
            v = windows()["pet-corgi"]
        through += 1
        x, y = (v[0] + v[2]) // 2, (v[1] + v[3]) // 2
        sh(f"input swipe {x} {y} {x} {max(20, y - height // 3)} 250")
        time.sleep(1.5)
        opened = drawer()
        if opened or through == 4:
            break
check("헤엄쳐 올라감", high < height * 0.75, str(high))
check("헤엄치는 동안 터치 통과", opened, f"{through}번 시도")
shot("16-swim-drawer")
sh("input keyevent HOME")
for i in range(140):
    if windows()["pet-corgi"][3] > height * 0.85 and not passing("pet-corgi"):
        break
    time.sleep(1)
check("헤엄을 마치고 바닥으로", windows()["pet-corgi"][3] > height * 0.85, str(windows()["pet-corgi"]))

# 버튼판. 화면 읽기 도구를 쓰는 동안에는 접근성 서비스가 끊겨서 버튼 자리를 먼저 읽어 둔다
print(adb("install", "-r", BUTTONS))
sh("input keyevent HOME")
time.sleep(2)
sh("uiautomator dump /sdcard/ui.xml")
icons = [tuple(map(int, b)) for b in re.findall(r'<node[^>]*clickable="true"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', sh("cat /sdcard/ui.xml"))]
print("버튼", icons)
sh(f"settings put secure enabled_accessibility_services {APP}/{APP}.SpotService")
sh("settings put secure accessibility_enabled 1")
sh(f"am start -W -n {APP}/.MainActivity")
time.sleep(2)
shot("17-buttons-settings")
at = find("불러내기") or (0, 0)
sh(f"input tap {at[0]} {at[1]}")
time.sleep(6)
sh("input keyevent HOME")
time.sleep(2)
print(sh("dumpsys accessibility | grep -E 'Bound services|Enabled services|A11yWindow|AccessibilityWindowInfo' | cut -c1-260"))
sat = None
start = time.time()
while not sat and time.time() - start < 420:
    if windows()["pet-corgi"][3] > height * 0.85:
        swim("pet-corgi")
    a = windows().get("pet-corgi")
    time.sleep(2.5)
    b = windows().get("pet-corgi")
    if a and a == b and a[3] < height * 0.88:
        sat = a
check("버튼 위에 앉기", sat is not None, str(sat))
if sat:
    shot("18-perch")
    feet, mid = sat[3] - 5 * dp, (sat[0] + sat[2]) / 2
    off = min((abs(feet - i[1]) + abs(mid - (i[0] + i[2]) / 2) for i in icons), default=None)
    check("버튼 위쪽에 맞춰 앉음", off is not None and off < 6 * dp, f"{feet} {mid} 차이 {off}")

print("헤엄 CPU:", sh("top -b -n 2 -d 5 | grep '[d]esktoppets' | tail -1"))
log = adb("logcat", "-d", "-v", "brief")
bad = [l for l in log.splitlines() if "FATAL EXCEPTION" in l or f"ANR in {APP}" in l or ("chromium" in l and "Uncaught" in l)]
check("오류 없음", not bad, "\n".join(bad))
with open(f"{OUT}/log.txt", "w") as f:
    f.write("\n".join(l for l in log.splitlines() if "AndroidRuntime" in l or "chromium" in l or "desktoppets" in l))
sys.exit(1 if failed else 0)
