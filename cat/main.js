// 노란 고양이 - 모든 모니터 위를 돌아다니는 고양이 (Windows)
const { app, BrowserWindow, Tray, Menu, ipcMain, screen, nativeImage } = require('electron');
const path = require('path');

const WIN = process.platform === 'win32';
let stages = [], boxes = [], tray = null, tick = 0, lastWindows = '', hidden = false, dragging = false;
const opt = { size: 1, roam: true, lively: false };

/* ---------- Win32: 다른 창의 위치만 읽는다 (제목과 내용은 읽지 않음) ---------- */
let api = null;
if (WIN) {
  try {
    const koffi = require('koffi');
    const u = koffi.load('user32.dll'), dwm = koffi.load('dwmapi.dll');
    koffi.struct('RECT', { left: 'int32', top: 'int32', right: 'int32', bottom: 'int32' });
    api = {
      top: u.func('__stdcall', 'GetTopWindow', 'intptr', ['intptr']),
      next: u.func('__stdcall', 'GetWindow', 'intptr', ['intptr', 'uint32']),
      visible: u.func('__stdcall', 'IsWindowVisible', 'int32', ['intptr']),
      iconic: u.func('__stdcall', 'IsIconic', 'int32', ['intptr']),
      style: u.func('__stdcall', 'GetWindowLongW', 'int32', ['intptr', 'int32']),
      pid: u.func('uint32 __stdcall GetWindowThreadProcessId(intptr hwnd, _Out_ uint32 *pid)'),
      attrInt: dwm.func('int32 __stdcall DwmGetWindowAttribute(intptr hwnd, uint32 attr, _Out_ int32 *value, uint32 size)'),
      attrRect: dwm.func('int32 __stdcall DwmGetWindowAttribute(intptr hwnd, uint32 attr, _Out_ RECT *value, uint32 size)'),
    };
  } catch (e) { api = null; } // 실패해도 고양이는 화면 아래쪽에서 그대로 다닌다
}

const displays = () => {
  const p = screen.getPrimaryDisplay().id;
  return screen.getAllDisplays().sort((a, b) => (b.id === p) - (a.id === p));
};
const origin = () => {
  const b = screen.getAllDisplays().map(d => d.bounds);
  return { x: Math.min(...b.map(r => r.x)), y: Math.min(...b.map(r => r.y)) };
};

function makeStage(area) {
  const win = new BrowserWindow({
    ...area, show: false, frame: false, transparent: true, backgroundColor: '#00000000', hasShadow: false,
    resizable: false, movable: false, minimizable: false, maximizable: false, fullscreenable: false,
    skipTaskbar: true, focusable: false, alwaysOnTop: true,
    webPreferences: { preload: path.join(__dirname, 'preload.js'), backgroundThrottling: false },
  });
  win.setIgnoreMouseEvents(true);
  win.setAlwaysOnTop(true, 'floating');
  const s = { win, ready: false, through: true };
  win.webContents.setWindowOpenHandler(() => ({ action: 'deny' }));
  win.webContents.on('will-navigate', e => e.preventDefault());
  win.webContents.on('did-finish-load', () => { s.ready = true; setup(); });
  win.loadFile(path.join(__dirname, 'index.html'), { hash: 'app' });
  return s;
}

function layout() {
  const list = displays();
  while (stages.length > list.length) stages.pop().win.destroy();
  list.forEach((d, i) => {
    if (!stages[i]) stages.push(makeStage(d.workArea));
    const w = stages[i].win;
    // 배율이 다른 모니터로 옮길 때 크기가 어긋나는 일이 있어 두 번 맞춘다
    w.setBounds(d.workArea); w.setBounds(d.workArea);
    if (!hidden) w.showInactive();
  });
  lastWindows = '';
  setup();
}

const run = (s, code) => { if (s && s.ready && !s.win.isDestroyed()) s.win.webContents.executeJavaScript(code + ';0').catch(() => {}); };
const js = code => run(stages[0], code);

function setup() {
  const o = origin(), list = displays().map(d => ({ x: d.workArea.x - o.x, y: d.workArea.y - o.y, w: d.workArea.width, h: d.workArea.height }));
  stages.forEach((s, i) => run(s, `corgi.setup(${i},${JSON.stringify(list)})`));
  js(`corgi.size(${opt.size});corgi.roam(${opt.roam});corgi.lively(${opt.lively})`);
}

function windows() {
  if (!api) return;
  const o = origin(), rows = [], pid = [0], v = [0];
  let h = api.top(0);
  for (let n = 0; h && n < 2000; n++, h = api.next(h, 2)) {
    if (!api.visible(h) || api.iconic(h)) continue;
    if (api.style(h, -20) & (0x80 | 0x20 | 0x08000000)) continue; // 도구 창, 클릭 통과 창 제외
    api.pid(h, pid); if (pid[0] === process.pid) continue;
    v[0] = 0; api.attrInt(h, 14, v, 4); if (v[0]) continue; // 다른 가상 데스크톱 등 숨은 창
    const r = {}; if (api.attrRect(h, 9, r, 16) !== 0) continue;
    if (r.right - r.left < 60 || r.bottom - r.top < 30) continue;
    const d = screen.screenToDipRect(null, { x: r.left, y: r.top, width: r.right - r.left, height: r.bottom - r.top });
    rows.push([Number(h), Math.round(d.x - o.x), Math.round(d.y - o.y), Math.round(d.width), Math.round(d.height)]);
  }
  const text = JSON.stringify(rows);
  if (text !== lastWindows || tick % 60 === 0) { lastWindows = text; js(`corgi.wins(${text})`); }
}

function loop() {
  if (hidden) return;
  // 고양이 위에 마우스가 있을 때만 클릭을 받고, 나머지는 뒤쪽 창으로 통과시킨다
  if (!dragging) { // 끄는 동안에는 바꾸지 않아 드래그가 끊기지 않는다
    const m = screen.getCursorScreenPoint(), o = origin(), x = m.x - o.x, y = m.y - o.y;
    const over = boxes.some(b => x >= b[0] && x <= b[0] + b[2] && y >= b[1] && y <= b[1] + b[3]);
    for (const s of stages) {
      const b = s.win.getBounds(), through = !(over && m.x >= b.x && m.x < b.x + b.width && m.y >= b.y && m.y < b.y + b.height);
      if (through !== s.through) { s.through = through; s.win.setIgnoreMouseEvents(through); }
    }
  }
  if (++tick % 4 === 0) { try { windows(); } catch (e) { api = null; js('corgi.wins([])'); } }
}

const num = Number.isFinite;
ipcMain.on('corgi', (e, m) => {
  const i = stages.findIndex(s => s.win.webContents === e.sender);
  if (i < 0 || !m || typeof m !== 'object') return;
  if (i === 0 && Array.isArray(m.boxes)) boxes = m.boxes.filter(b => Array.isArray(b) && b.length === 4 && b.every(num));
  if (i === 0 && typeof m.state === 'string' && !hidden) stages.slice(1).forEach(s => run(s, `corgi.state(${m.state})`));
  if (typeof m.drag === 'boolean') dragging = m.drag;
  if (m.menu === true) setImmediate(() => popMenu(stages[i]));
  if (Array.isArray(m.ptr) && ['down', 'move', 'up', 'cancel', 'menu'].includes(m.ptr[0]) && num(m.ptr[1]) && num(m.ptr[2]))
    js(`corgi.ptr('${m.ptr[0]}',${m.ptr[1]},${m.ptr[2]})`);
});

function toggle() { hidden = !hidden; stages.forEach(s => hidden ? s.win.hide() : s.win.showInactive()); menu(); }
function reload() { boxes = []; lastWindows = ''; dragging = false; stages.forEach(s => { s.ready = false; s.win.webContents.reload(); }); }
// 동물 위에서 우클릭했을 때 뜨는 메뉴
function popMenu(s) {
  if (!s || s.win.isDestroyed()) return;
  Menu.buildFromTemplate([
    { label: '이 고양이 내보내기', click: () => js('corgi.remove()') },
    { label: '한 마리 더', click: () => js('corgi.add()') },
    { label: '낮잠 / 깨우기', click: () => js('corgi.nap()') },
    { type: 'separator' },
    { label: '새로고침', click: reload },
    { label: '잠깐 숨기기', click: toggle },
    { label: '종료', click: () => app.quit() },
  ]).popup({ window: s.win });
}

function menu() {
  const size = (label, v) => ({ label, type: 'radio', checked: opt.size === v, click: () => { opt.size = v; js(`corgi.size(${v})`); } });
  tray.setContextMenu(Menu.buildFromTemplate([
    { label: '그르릉', click: () => js('corgi.purr()') },
    { label: '스크래칭 하기', click: () => js('corgi.shake()') },
    { label: '기지개 켜기', click: () => js('corgi.yawn()') },
    { label: '털실 던지기', click: () => js('corgi.ball()') },
    { label: '낮잠 / 깨우기', click: () => js('corgi.nap()') },
    { type: 'separator' },
    { label: '한 마리 더', click: () => js('corgi.add()') },
    { label: '한 마리만 남기기', click: () => js('corgi.one()') },
    { type: 'separator' },
    size('작게', 0.7), size('보통', 1), size('크게', 1.4),
    { type: 'separator' },
    { label: '창 위·다른 화면으로 다니기', type: 'checkbox', checked: opt.roam, click: i => { opt.roam = i.checked; js(`corgi.roam(${opt.roam})`); } },
    { label: '신나게 뛰어다니기', type: 'checkbox', checked: opt.lively, click: i => { opt.lively = i.checked; js(`corgi.lively(${opt.lively})`); } },
    { label: hidden ? '다시 부르기' : '잠깐 숨기기', click: toggle },
    { label: '새로고침', click: reload },
    { label: '종료', click: () => app.quit() },
  ]));
}

if (!app.requestSingleInstanceLock()) app.quit();
else {
  app.setAppUserModelId('local.yellowcat.walk');
  app.on('window-all-closed', () => {});
  app.whenReady().then(() => {
    layout();
    tray = new Tray(nativeImage.createFromPath(path.join(__dirname, 'tray.png')));
    tray.setToolTip('노란 고양이');
    tray.on('click', () => tray.popUpContextMenu());
    menu();
    setInterval(loop, 60);
    let t; const again = () => { clearTimeout(t); t = setTimeout(layout, 400); };
    for (const ev of ['display-added', 'display-removed', 'display-metrics-changed']) screen.on(ev, again);
  });
}
