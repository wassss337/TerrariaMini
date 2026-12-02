const { contextBridge, ipcRenderer } = require('electron');

// Electron оборачивает ошибки из main в
// "Error invoking remote method 'versions:install': Error: <текст>".
const RPC_PREFIX = /^Error invoking remote method '[^']*':\s*(?:Error:\s*)?/;

async function call(channel, ...args) {
  try {
    return await ipcRenderer.invoke(channel, ...args);
  } catch (e) {
    const msg = String((e && e.message) || e).replace(RPC_PREFIX, '') || 'Неизвестная ошибка';
    const err = new Error(msg);
    if (e && e.name) err.name = e.name;
    throw err;
  }
}

function on(channel, cb) {
  if (typeof cb !== 'function') return () => {};
  const handler = (_e, ...args) => cb(...args);
  ipcRenderer.on(channel, handler);
  return () => ipcRenderer.removeListener(channel, handler);
}

contextBridge.exposeInMainWorld('launcherAPI', {
  minimize: () => ipcRenderer.send('window:minimize'),
  close: () => ipcRenderer.send('window:close'),

  getInfo: () => call('launcher:info'),
  listBuilds: () => call('builds:list'),

  installVersion: (v) => call('versions:install', v),
  deleteVersion: (v) => call('versions:delete', v),

  createBuild: (name, version) => call('builds:create', name, version),
  deleteBuild: (name) => call('builds:delete', name),

  play: (target) => call('game:play', target),
  stopGame: () => call('game:stop'),

  openFolder: (channel, id) => call('open:folder', channel, id),

  listAssets: (kind, target) => call('assets:list', kind, target),
  installAssets: (kind, target) => call('assets:install', kind, target),
  deleteAsset: (kind, target, name) => call('assets:delete', kind, target, name),

  checkUpdate: () => call('update:check'),
  runUpdate: (info) => call('update:apply', info),

  onGameOutput: (cb) => on('game:output', cb),
  onGameProgress: (cb) => on('game:progress', cb),
  onGameStarted: (cb) => on('game:started', cb),
  onGameExit: (cb) => on('game:exit', cb),
  onUpdateProgress: (cb) => on('update:progress', cb),
});