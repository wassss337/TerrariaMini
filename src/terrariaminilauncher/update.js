const { app } = require('electron');
const path = require('path');
const fs = require('fs');
const os = require('os');
const { spawn } = require('child_process');
const { downloadFile } = require('./net');

async function runUpdate(info, onProgress) {
  if (!info?.fileUrl) throw new Error('Нет ссылки на файл обновления');

  const currentExe = process.execPath;
  if (!currentExe.toLowerCase().endsWith('.exe')) {
    throw new Error('Автообновление доступно только для собранного .exe');
  }

  const tmpExe = path.join(os.tmpdir(), `TerrariaMini.Launcher.Setup.${Date.now()}.exe`);
  const batPath = path.join(os.tmpdir(), `tm_update_${Date.now()}.bat`);

  await downloadFile(info.fileUrl, tmpExe, onProgress);

  const st = await fs.promises.stat(tmpExe);
  if (st.size < 64 * 1024) throw new Error('Файл обновления подозрительно мал');

  const fh = await fs.promises.open(tmpExe, 'r');
  try {
    const buf = Buffer.alloc(2);
    await fh.read(buf, 0, 2, 0);
    if (buf.toString() !== 'MZ') throw new Error('Скачанный файл не является .exe');
  } finally {
    await fh.close();
  }

  const bat = `@echo off
setlocal
set "SRC=%~1"
set "DST=%~2"
for /L %%i in (1,1,120) do (
  copy /Y "%SRC%" "%DST%" >nul 2>&1
  if not errorlevel 1 goto ok
  timeout /t 1 /nobreak >nul
)
exit /b 1
:ok
del "%SRC%" >nul 2>&1
start "" "%DST%"
del "%~f0"
`;
  fs.writeFileSync(batPath, bat, 'latin1');

  const child = spawn('cmd.exe', ['/c', batPath, tmpExe, currentExe], {
    detached: true,
    stdio: 'ignore',
    windowsHide: true,
  });
  child.on('error', (e) => console.error('[update]', e));
  child.unref();

  setTimeout(() => app.quit(), 600);
  return true;
}

module.exports = { runUpdate };