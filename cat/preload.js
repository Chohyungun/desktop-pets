// 페이지는 맥 앱과 같은 방식(window.webkit)으로 메시지를 보낸다
const { contextBridge, ipcRenderer } = require('electron');
contextBridge.exposeInMainWorld('webkit', { messageHandlers: { corgi: { postMessage: m => ipcRenderer.send('corgi', m) } } });
