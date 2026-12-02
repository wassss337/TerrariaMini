const https = require('https');
const http = require('http');
const fs = require('fs');
const path = require('path');

const UA = 'TerrariaMiniLauncher/1.0.2';
const TIMEOUT = 30_000;
const MAX_JSON = 5 * 1024 * 1024;

function modFor(url) {
  return url.startsWith('http:') ? http : https;
}

function openStream(url, { maxRedirects = 5, headers = {}, timeout = TIMEOUT } = {}) {
  return new Promise((resolve, reject) => {
    let req;
    try {
      req = modFor(url).get(url, { headers: { 'user-agent': UA, ...headers } }, (res) => {
        const status = res.statusCode || 0;

        if (status >= 300 && status < 400 && res.headers.location) {
          res.resume();
          if (maxRedirects <= 0) return reject(new Error('Слишком много редиректов'));
          const next = new URL(res.headers.location, url).toString();
          return resolve(openStream(next, { maxRedirects: maxRedirects - 1, headers, timeout }));
        }
        if (status !== 200) {
          res.resume();
          return reject(new Error(`HTTP ${status}: ${url}`));
        }
        resolve(res);
      });
    } catch (e) {
      return reject(e);
    }
    req.on('error', reject);
    req.setTimeout(timeout, () => req.destroy(new Error('Таймаут соединения: ' + url)));
  });
}

async function httpsGet(url, options) {
  const res = await openStream(url, options);
  const chunks = [];
  let size = 0;
  for await (const chunk of res) {
    size += chunk.length;
    if (size > MAX_JSON) {
      res.destroy();
      throw new Error('Ответ слишком большой: ' + url);
    }
    chunks.push(chunk);
  }
  return Buffer.concat(chunks);
}

async function downloadOnce(url, dest, onProgress) {
  await fs.promises.mkdir(path.dirname(dest), { recursive: true });
  const res = await openStream(url);
  const total = Number(res.headers['content-length']) || 0;
  let received = 0;

  return new Promise((resolve, reject) => {
    const out = fs.createWriteStream(dest);

    const fail = (e) => {
      out.destroy();
      res.destroy();
      fs.promises.rm(dest, { force: true }).catch(() => {});
      reject(e);
    };

    res.on('data', (chunk) => {
      received += chunk.length;
      if (onProgress) {
        try { onProgress(total ? received / total : 0, received, total); } catch { /* ignore */ }
      }
    });
    res.on('error', fail);
    out.on('error', fail);
    out.on('finish', () => {
      if (total && received !== total) {
        return fail(new Error('Файл скачан не полностью'));
      }
      resolve(dest);
    });

    res.pipe(out);
  });
}

async function downloadFile(url, dest, onProgress, { retries = 2 } = {}) {
  let lastErr;
  for (let attempt = 0; attempt <= retries; attempt++) {
    try {
      return await downloadOnce(url, dest, onProgress);
    } catch (e) {
      lastErr = e;
      await fs.promises.rm(dest, { force: true }).catch(() => {});
      if (attempt < retries) {
        await new Promise((r) => setTimeout(r, 1000 * (attempt + 1)));
      }
    }
  }
  throw new Error('Скачивание не удалось: ' + (lastErr?.message || lastErr));
}

async function fetchJson(url) {
  const buf = await httpsGet(url, { headers: { 'cache-control': 'no-cache' } });
  return JSON.parse(buf.toString('utf8'));
}

function compareVersions(a, b) {
  const norm = (v) => String(v ?? '').trim().replace(/^v/i, '').split(/[.\-+]/);
  const pa = norm(a);
  const pb = norm(b);
  const len = Math.max(pa.length, pb.length);

  for (let i = 0; i < len; i++) {
    const x = pa[i];
    const y = pb[i];
    if (x === undefined) return -1;
    if (y === undefined) return 1;

    const nx = Number(x);
    const ny = Number(y);
    const ax = x !== '' && Number.isFinite(nx);
    const ay = y !== '' && Number.isFinite(ny);

    if (ax && ay) {
      if (nx !== ny) return nx - ny;
    } else if (ax !== ay) {
      return ax ? 1 : -1; // 1.0.0 > 1.0.0-beta
    } else if (x !== y) {
      return x < y ? -1 : 1;
    }
  }
  return 0;
}

module.exports = { httpsGet, openStream, downloadFile, fetchJson, compareVersions };
