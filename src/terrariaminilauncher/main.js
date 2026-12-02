const { app, BrowserWindow, ipcMain, dialog, shell } = require('electron');
const path = require('path');
const fs = require('fs');
const fsp = fs.promises;
const { spawn } = require('child_process');
const AdmZip = require('adm-zip');
const { downloadFile, fetchJson, compareVersions } = require('./net');
const { runUpdate } = require('./update');

const CONFIG_URL =
  'https://raw.githubusercontent.com/wassss337/wassss337.github.io/main/launcher.json';
const GAME_EXE = 'terrariamini.exe';

// ---------- Пути ----------
const APP_ROOT    = path.join(app.getPath('appData'), 'terrariamini-launcher');
const DATA_DIR    = path.join(APP_ROOT, 'data');
const VERSIONS    = path.join(DATA_DIR, 'versions');
const BUILDS      = path.join(DATA_DIR, 'builds');
const BUILDS_JSON = path.join(DATA_DIR, 'build.json');

// ---------- Single instance ----------
if (!app.requestSingleInstanceLock()) {
  app.quit();
  return;
}
app.setAppUserModelId('com.terrariamini.launcher');

// ---------- Утилиты ----------
function ensureDirs() {
  for (const d of [APP_ROOT, DATA_DIR, VERSIONS, BUILDS]) {
    fs.mkdirSync(d, { recursive: true });
  }
}

/** Запрещаем .., слэши и запрещённые Windows-символы в именах папок */
function assertSafeName(name, what = 'имя') {
  if (typeof name !== 'string' || !name.trim()) throw new Error('Пустое ' + what);
  if (name === '.' || name === '..') throw new Error('Недопустимое ' + what);
  if (/[\\/:*?"<>|\x00-\x1f]/.test(name)) throw new Error('Недопустимые символы в ' + what);
  if (/[. ]$/.test(name)) throw new Error(what + ' не может заканчиваться точкой или пробелом');
  return name;
}

/** Безопасное склеивание пути внутри root */
function joinInside(root, ...parts) {
  const base = path.resolve(root);
  const full = path.resolve(base, ...parts);
  const rel = path.relative(base, full);
  if (!rel || rel.startsWith('..') || path.isAbsolute(rel)) {
    throw new Error('Некорректный путь');
  }
  return full;
}

function send(channel, data) {
  if (win && !win.isDestroyed()) win.webContents.send(channel, data);
}

// ---------- Конфиг (кеш сети, не состояния) ----------
const CONFIG_TTL = 60_000;
let cfgCache = null;
let cfgAt = 0;

async function getConfig(force = false) {
  if (!force && cfgCache && Date.now() - cfgAt < CONFIG_TTL) return cfgCache;
  cfgCache = await fetchJson(CONFIG_URL);
  cfgAt = Date.now();
  return cfgCache;
}

// ---------- Сборки ----------
async function readBuilds() {
  try {
    const raw = await fsp.readFile(BUILDS_JSON, 'utf8');
    const data = JSON.parse(raw);
    if (!Array.isArray(data)) return [];
    return data.filter(
      (b) => b && typeof b.name === 'string' && typeof b.version === 'string'
    );
  } catch {
    return [];
  }
}

async function writeBuilds(builds) {
  ensureDirs();
  const tmp = BUILDS_JSON + '.tmp';
  await fsp.writeFile(tmp, JSON.stringify(builds, null, 2), 'utf8');
  await fsp.rename(tmp, BUILDS_JSON); // атомарная замена
}

// ---------- Окно ----------
let win = null;
let gameProc = null;

function createWindow() {
  win = new BrowserWindow({
    width: 1000,
    height: 700,
    minWidth: 820,
    minHeight: 560,
    title: 'TerrariaMini Launcher',
    backgroundColor: '#151527',
    frame: false,
    show: false,
    autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: false,
      spellcheck: false,
    },
  });

  win.setMenuBarVisibility(false);
  win.removeMenu();
  win.loadFile(path.join(__dirname, 'index.html'));
  win.once('ready-to-show', () => win.show());

  win.webContents.on('did-fail-load', (_e, code, desc, url) =>
    console.error('[load] fail', code, desc, url));
  win.webContents.on('preload-error', (_e, p, err) =>
    console.error('[preload]', p, err));
  win.webContents.on('console-message', (...args) => {
    const ev = args[0];
    const msg = ev && typeof ev === 'object' && 'message' in ev ? ev.message : args[2];
    console.log('[renderer]', msg);
  });

  win.on('closed', () => { win = null; });
}

app.whenReady().then(() => {
  ensureDirs();
  cleanupTempDirs();
  createWindow();
});

app.on('second-instance', () => {
  if (!win) return;
  if (win.isMinimized()) win.restore();
  win.show();
  win.focus();
});

// Аккуратно гасим игру при выходе
let quitting = false;
app.on('before-quit', (e) => {
  if (gameProc && !quitting) {
    quitting = true;
    e.preventDefault();
    const pid = gameProc.pid;
    gameProc = null;
    killTree(pid).finally(() => app.quit());
  }
});

app.on('window-all-closed', () => app.quit());

async function cleanupTempDirs() {
  try {
    const entries = await fsp.readdir(VERSIONS, { withFileTypes: true });
    for (const e of entries) {
      if (e.isDirectory() && e.name.startsWith('.tmp-')) {
        await fsp.rm(path.join(VERSIONS, e.name), { recursive: true, force: true });
      }
    }
  } catch { /* ignore */ }
}

// ---------- Окно (IPC) ----------
ipcMain.on('window:minimize', () => win && win.minimize());
ipcMain.on('window:close', () => win && win.close());

// ---------- Информация ----------
async function listInstalled() {
  try {
    const entries = await fsp.readdir(VERSIONS, { withFileTypes: true });
    return entries
      .filter((e) => e.isDirectory() && !e.name.startsWith('.'))
      .map((e) => e.name);
  } catch {
    return [];
  }
}

ipcMain.handle('launcher:info', async () => {
  const base = {
    version: app.getVersion(),
    installed: await listInstalled(),
    gameRunning: !!gameProc, // всегда актуально
    appRoot: APP_ROOT,
  };
  try {
    const cfg = await getConfig();
    const available = Object.keys(cfg.versions || {}).sort(compareVersions).reverse();
    return { ...base, available, latest: available[0] || '', error: null };
  } catch (e) {
    return {
      ...base,
      available: [],
      latest: '',
      error: 'Не удалось загрузить список версий: ' + (e.message || e),
    };
  }
});

// ---------- Версии ----------
ipcMain.handle('versions:install', async (_e, version) => {
  assertSafeName(version, 'версия');
  ensureDirs();

  const cfg = await getConfig();
  const entry = (cfg.versions || {})[version];
  if (!entry || !entry.url) throw new Error('В launcher.json нет версии ' + version);

  const dest = path.join(VERSIONS, version);
  if (fs.existsSync(dest)) throw new Error('Версия уже установлена');

  const stamp  = Date.now();
  const tmpZip = path.join(app.getPath('temp'), `tm-
v
e
r
s
i
o
n
−
version−{stamp}.zip`);
  const tmpDir = path.join(VERSIONS, '.tmp-' + version);

  try {
    await downloadFile(entry.url, tmpZip, (p) => send('game:progress', Math.round(p * 100)));
    send('game:progress', 100);

    await fsp.rm(tmpDir, { recursive: true, force: true });
    await fsp.mkdir(tmpDir, { recursive: true });
    new AdmZip(tmpZip).extractAllTo(tmpDir, true);

    if (!findExe(tmpDir)) {
      throw new Error('В архиве не найден ' + GAME_EXE);
    }
    await fsp.rename(tmpDir, dest); // атомарно в пределах диска
  } catch (e) {
    await fsp.rm(tmpDir, { recursive: true, force: true }).catch(() => {});
    throw new Error('Установка версии ' + version + ' не удалась: ' + (e.message || e));
  } finally {
    await fsp.rm(tmpZip, { force: true }).catch(() => {});
  }

  return true;
});

ipcMain.handle('versions:delete', async (_e, version) => {
  assertSafeName(version, 'версия');
  if (gameProc) return { ok: false, error: 'Сначала закрой игру' };

  const dir = path.join(VERSIONS, version);
  if (!fs.existsSync(dir)) throw new Error('Версия не установлена');

  // Сначала проверяем, потом удаляем
  const used = (await readBuilds())
    .filter((b) => b.version === version)
    .map((b) => b.name);
  if (used.length) {
    return {
      ok: false,
      error: `Версия используется сборками: ${used.join(', ')}. Удали их сначала.`,
    };
  }

  await fsp.rm(dir, { recursive: true, force: true });
  return { ok: true, warning: null };
});

// ---------- Сборки ----------
ipcMain.handle('builds:list', async () => readBuilds());

ipcMain.handle('builds:create', async (_e, name, version) => {
  assertSafeName(name, 'имя сборки');
  assertSafeName(version, 'версия');
  if (gameProc) throw new Error('Сначала закрой игру');
  ensureDirs();

  const src = path.join(VERSIONS, version);
  if (!fs.existsSync(src)) throw new Error('Версия ' + version + ' не установлена');

  const dest = path.join(BUILDS, name);
  if (fs.existsSync(dest)) throw new Error('Сборка уже существует');

  await fsp.cp(src, dest, { recursive: true, force: true });
  // папки модов/скинов — рядом с .exe, там их ищет игра
  const base = exeDir(dest) || dest;
  await fsp.mkdir(path.join(base, 'mods'), { recursive: true });
  await fsp.mkdir(path.join(base, 'skin'), { recursive: true });

  const builds = await readBuilds();
  builds.push({ name, version });
  await writeBuilds(builds);
  return true;
});

ipcMain.handle('builds:delete', async (_e, name) => {
  assertSafeName(name, 'имя сборки');
  if (gameProc) throw new Error('Сначала закрой игру');

  const dir = path.join(BUILDS, name);
  if (!fs.existsSync(dir)) throw new Error('Сборка не найдена');

  await fsp.rm(dir, { recursive: true, force: true });
  await writeBuilds((await readBuilds()).filter((b) => b.name !== name));
  return true;
});

// ---------- Папки ----------
ipcMain.handle('open:folder', async (_e, channel, id) => {
  let dir;
  if (channel === 'versions:open')      dir = joinInside(VERSIONS, id);
  else if (channel === 'builds:open')   dir = joinInside(BUILDS, id);
  else if (channel === 'root:open')     dir = APP_ROOT;
  else throw new Error('Неизвестный канал: ' + channel);

  if (!fs.existsSync(dir)) throw new Error('Папка не найдена: ' + dir);
  const err = await shell.openPath(dir);
  if (err) throw new Error(err);
  return true;
});

// ---------- Поиск .exe ----------
function findExe(dir) {
  if (!fs.existsSync(dir)) return null;
  const stack = [dir];
  while (stack.length) {
    const cur = stack.pop();
    let entries;
    try { entries = fs.readdirSync(cur, { withFileTypes: true }); }
    catch { continue; }
    for (const e of entries) {
      const p = path.join(cur, e.name);
      if (e.isFile() && e.name.toLowerCase() === GAME_EXE) return p;
      if (e.isDirectory() && e.name !== 'node_modules') stack.push(p);
    }
  }
  return null;
}

function exeDir(root) {
  const exe = findExe(root);
  return exe ? path.dirname(exe) : null;
}

// ---------- Цели ----------
function resolveTarget(target) {
  if (typeof target !== 'string') throw new Error('Некорректная цель');
  const idx = target.indexOf(':');
  if (idx === -1) throw new Error('Некорректная цель: ' + target);
  const type = target.slice(0, idx);
  const id = target.slice(idx + 1);

  if (type === 'version') {
    const dir = joinInside(VERSIONS, id);
    if (!fs.existsSync(dir)) throw new Error('Версия не установлена: ' + id);
    return { gameDir: dir };
  }
  if (type === 'build') {
    const dir = joinInside(BUILDS, id);
    if (!fs.existsSync(dir)) throw new Error('Сборка не найдена: ' + id);
    return { gameDir: dir };
  }
  throw new Error('Неизвестный тип цели: ' + type);
}

// ---------- Моды / скины ----------
const ASSET_FOLDER = { mods: 'mods', skin: 'skin' };
const ASSET_FILTERS = {
  mods:  [{ name: 'Мод (JAR)', extensions: ['jar'] }],
  skin: [{ name: 'Скин (PNG)', extensions: ['png'] }],
};

function assetDir(gameDir, kind) {
  if (!ASSET_FOLDER[kind]) throw new Error('Неизвестный тип файлов: ' + kind);
  const base = exeDir(gameDir) || gameDir;
  return path.join(base, ASSET_FOLDER[kind]);
}

ipcMain.handle('assets:list', async (_e, kind, target) => {
  const { gameDir } = resolveTarget(target);
  const dir = assetDir(gameDir, kind);
  try {
    const entries = await fsp.readdir(dir, { withFileTypes: true });
    return entries.filter((e) => e.isFile()).map((e) => e.name).sort();
  } catch {
    return [];
  }
});

ipcMain.handle('assets:install', async (_e, kind, target) => {
  const { gameDir } = resolveTarget(target);
  if (!ASSET_FILTERS[kind]) throw new Error('Неизвестный тип файлов: ' + kind);

  const res = await dialog.showOpenDialog(win, {
    title: 'Выберите файлы',
    properties: ['openFile', 'multiSelections'],
    filters: ASSET_FILTERS[kind],
  });
  if (res.canceled || !res.filePaths.length) return [];

  const dir = assetDir(gameDir, kind);
  await fsp.mkdir(dir, { recursive: true });

  const installed = [];
  for (const f of res.filePaths) {
    const base = path.basename(f);
    await fsp.copyFile(f, path.join(dir, base));
    installed.push(base);
  }
  return installed;
});

ipcMain.handle('assets:delete', async (_e, kind, target, name) => {
  assertSafeName(name, 'имя файла');
  const { gameDir } = resolveTarget(target);
  const file = joinInside(assetDir(gameDir, kind), name);
  if (!fs.existsSync(file)) throw new Error('Файл не найден: ' + name);
  await fsp.rm(file, { force: true });
  return true;
});

// ---------- Запуск игры ----------
function killTree(pid) {
  return new Promise((resolve) => {
    if (!pid) return resolve();
    const p = spawn('taskkill', ['/pid', String(pid), '/T', '/F'], {
      windowsHide: true,
      stdio: 'ignore',
    });
    p.on('exit', resolve);
    p.on('error', resolve);
  });
}

ipcMain.handle('game:play', async (_e, target) => {
  if (gameProc) throw new Error('Игра уже запущена');

  const { gameDir } = resolveTarget(target);
  const exe = findExe(gameDir);
  if (!exe) {
    throw new Error(
      `
G
A
M
E
E
X
E
ненайденвпапке
:
\n
GAME 
E
​
 XEненайденвпапке:\n{gameDir}\n\n` +
      'Похоже, архив распакован неправильно — удали версию и установи заново.'
    );
  }

  let child;
  try {
    child = spawn(exe, [], {
      cwd: path.dirname(exe),
      stdio: ['ignore', 'pipe', 'pipe'],
      windowsHide: false,
    });
  } catch (e) {
    throw new Error('Не удалось запустить игру: ' + e.message);
  }

  gameProc = child;
  let finished = false;
  const finish = (code) => {
    if (finished) return;
    finished = true;
    if (gameProc === child) gameProc = null;
    send('game:exit', code === null ? -1 : code);
  };

  child.on('error', (err) => {
    send('game:output', '[ошибка запуска] ' + err.message + '\n');
    finish(-1);
  });
  child.stdout?.on('data', (c) => send('game:output', c.toString('utf8')));
  child.stderr?.on('data', (c) => send('game:output', c.toString('utf8')));
  child.on('exit', (code) => {
    console.log('[game] exit =', code);
    finish(code);
  });

  send('game:started', { target, pid: child.pid });
  return { target, pid: child.pid };
});

ipcMain.handle('game:stop', async () => {
  if (!gameProc) throw new Error('Игра не запущена');
  const pid = gameProc.pid;
  await killTree(pid);
  return true;
});

// ---------- Обновление ----------
ipcMain.handle('update:check', async () => {
  const cfg = await getConfig(true).catch((e) => {
    throw new Error('Не удалось проверить обновления: ' + (e.message || e));
  });
  const remote = cfg?.last?.version || cfg?.launcher?.version;
  const fileUrl = cfg?.last?.exe || cfg?.launcher?.file;
  if (!remote || !fileUrl) return null;
  if (compareVersions(remote, app.getVersion()) > 0) {
    return { remoteVersion: remote, fileUrl };
  }
  return null;
});

ipcMain.handle('update:apply', async (_e, info) => {
  if (!info?.fileUrl) throw new Error('Нет ссылки на обновление');
  await runUpdate(info, (p) => send('update:progress', Math.round(p * 100)));
  return true;
});