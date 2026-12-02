import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';

type Tab = 'main' | 'versions' | 'builds' | 'mods' | 'skin' | 'console' | 'update';

interface LauncherInfo {
  version: string;
  installed: string[];
  available: string[];
  latest: string;
  gameRunning: boolean;
  error?: string | null;
  appRoot?: string;
}

interface BuildInfo {
  name: string;
  version: string;
}

interface UpdateInfo {
  remoteVersion: string;
  fileUrl: string;
}

interface OutLine {
  text: string;
  color?: string;
  bold?: boolean;
}

interface PlayItem {
  id: string;
  label: string;
  version: string;
  isBuild: boolean;
}

const TABS: { id: Tab; label: string }[] = [
  { id: 'main', label: 'ИГРА' },
  { id: 'versions', label: 'ВЕРСИИ' },
  { id: 'builds', label: 'СБОРКИ' },
  { id: 'mods', label: 'МОДЫ' },
  { id: 'skin', label: 'СКИНЫ' },
  { id: 'console', label: 'КОНСОЛЬ' },
  { id: 'update', label: 'ОБНОВЛЕНИЯ' },
];

const MAX_LINES = 4000;

function getErr(e: unknown) {
  if (e && typeof e === 'object' && 'message' in e) return String((e as Error).message);
  return String(e);
}

const api = () => {
  const a = (window as any).launcherAPI;
  if (!a) {
    throw new Error('window.launcherAPI не найден. Проверь preload.js и webPreferences.preload.');
  }
  return a;
};

function App() {
  const [tab, setTab] = useState<Tab>('main');
  const [info, setInfo] = useState<LauncherInfo | null>(null);
  const [builds, setBuilds] = useState<BuildInfo[]>([]);
  const [selected, setSelected] = useState('');
  const [assetTarget, setAssetTarget] = useState('');
  const [newBuildName, setNewBuildName] = useState('');
  const [newBuildVersion, setNewBuildVersion] = useState('');
  const [running, setRunning] = useState(false);
  const [busy, setBusy] = useState('');
  const [installPct, setInstallPct] = useState<number | null>(null);
  const [error, setError] = useState('');
  const [lines, setLines] = useState<OutLine[]>([]);
  const [updateInfo, setUpdateInfo] = useState<UpdateInfo | null>(null);
  const [checking, setChecking] = useState(false);
  const [updatePct, setUpdatePct] = useState<number | null>(null);
  const [statusMsg, setStatusMsg] = useState('');
  const outRef = useRef<HTMLDivElement>(null);

  const playItems = useMemo<PlayItem[]>(() => {
    const versions: PlayItem[] = (info?.installed || []).map((v) => ({
      id: 'version:' + v,
      label: 'Версия ' + v,
      version: v,
      isBuild: false,
    }));
    const bs: PlayItem[] = builds.map((b) => ({
      id: 'build:' + b.name,
      label: `
b
.
n
a
m
e
(
версия
b.name(версия{b.version})`,
      version: b.version,
      isBuild: true,
    }));
    return [...versions, ...bs];
  }, [info, builds]);

  const refresh = useCallback(async () => {
    try {
      const inf: LauncherInfo = await api().getInfo();
      const bl: BuildInfo[] = await api().listBuilds();

      setInfo(inf);
      setBuilds(bl);
      setRunning(inf.gameRunning);

      setNewBuildVersion((cur) => (inf.installed.includes(cur) ? cur : inf.installed[0] || ''));

      const ids = [
        ...inf.installed.map((v) => 'version:' + v),
        ...bl.map((b) => 'build:' + b.name),
      ];
      setSelected((cur) => (ids.includes(cur) ? cur : ids[0] || ''));
      setAssetTarget((cur) => (ids.includes(cur) ? cur : ids[0] || ''));
    } catch (e) {
      setError('Ошибка загрузки данных: ' + getErr(e));
    }
  }, []);

  const appendLines = useCallback((add: OutLine[]) => {
    setLines((prev) => {
      const next = prev.concat(add);
      return next.length > MAX_LINES ? next.slice(next.length - MAX_LINES) : next;
    });
  }, []);

  useEffect(() => {
    if (!(window as any).launcherAPI) {
      setError('preload.js не загружен. Проверь main.js → webPreferences.preload.');
      return;
    }

    refresh();

    let buffer = '';
    const offOutput = api().onGameOutput((chunk: string) => {
      buffer += chunk;
      const parts = buffer.split('\n');
      buffer = parts.pop() || '';
      if (parts.length) appendLines(parts.map((text) => ({ text })));
    });

    const offProgress = api().onGameProgress((pct: number) => setInstallPct(pct));

    const offStarted = api().onGameStarted((data: { target: string }) => {
      setRunning(true);
      setLines([
        {
          text: '--- запуск: ' + data.target.replace(':', ' ') + ' ---',
          color: '#51cf66',
          bold: true,
        },
      ]);
    });

    const offExit = api().onGameExit((code: number) => {
      setRunning(false);
      appendLines([{ text: `[игра завершилась, код ${code}]`, color: '#ff7676', bold: true }]);
      refresh();
    });

    const offUpd = api().onUpdateProgress((pct: number) => setUpdatePct(pct));

    return () => {
      offOutput();
      offProgress();
      offStarted();
      offExit();
      offUpd();
    };
  }, [refresh, appendLines]);

  useEffect(() => {
    if (outRef.current) outRef.current.scrollTop = outRef.current.scrollHeight;
  }, [lines]);

  // статус сам гаснет через 6 секунд
  useEffect(() => {
    if (!statusMsg) return;
    const t = setTimeout(() => setStatusMsg(''), 6000);
    return () => clearTimeout(t);
  }, [statusMsg]);

  const install = async (v: string) => {
    if (!v || busy) return;
    setBusy('install:' + v);
    setInstallPct(0);
    setError('');
    try {
      await api().installVersion(v);
      setStatusMsg(`Версия ${v} установлена`);
      await refresh();
      setSelected('version:' + v);
    } catch (e) {
      setError(getErr(e));
    } finally {
      setBusy('');
      setInstallPct(null);
    }
  };

  const play = async () => {
    if (!selected || running) return;
    setError('');
    try {
      await api().play(selected);
      setRunning(true);
      setStatusMsg('Игра запущена: ' + selected.replace(':', ' '));
    } catch (e) {
      setError(getErr(e));
    }
  };

  const stop = async () => {
    try {
      await api().stopGame();
      setStatusMsg('Игра остановлена');
    } catch (e) {
      setError(getErr(e));
    }
  };

  const deleteVersion = async (v: string) => {
    if (!window.confirm(`Удалить версию ${v}?`)) return;
    setError('');
    try {
      const res = await api().deleteVersion(v);
      if (res && res.ok === false) {
        setError(getErr(res.error));
        return;
      }
      setStatusMsg(`Версия ${v} удалена`);
      await refresh();
    } catch (e) {
      setError(getErr(e));
    }
  };

  const createBuild = async () => {
    const name = newBuildName.trim();
    if (!name || !newBuildVersion) return;
    setError('');
    try {
      await api().createBuild(name, newBuildVersion);
      setStatusMsg(`Сборка «${name}» создана`);
      setNewBuildName('');
      await refresh();
    } catch (e) {
      setError(getErr(e));
    }
  };

  const deleteBuild = async (name: string) => {
    if (!window.confirm(`Удалить сборку «${name}» со всеми модами и скинами?`)) return;
    setError('');
    try {
      await api().deleteBuild(name);
      setStatusMsg(`Сборка «${name}» удалена`);
      await refresh();
    } catch (e) {
      setError(getErr(e));
    }
  };

  const openFolder = async (channel: string, id: string) => {
    try {
      await api().openFolder(channel, id);
    } catch (e) {
      setError(getErr(e));
    }
  };

  const checkUpdate = async () => {
    setChecking(true);
    setError('');
    try {
      const res: UpdateInfo | null = await api().checkUpdate();
      setUpdateInfo(res);
      setStatusMsg(res ? 'Доступно обновление: v' + res.remoteVersion : 'Обновлений нет');
    } catch (e) {
      setError(getErr(e));
    } finally {
      setChecking(false);
    }
  };

  const runUpdate = async () => {
    if (!updateInfo) return;
    setError('');
    setUpdatePct(0);
    try {
      await api().runUpdate(updateInfo);
    } catch (e) {
      setError(getErr(e));
      setUpdatePct(null);
    }
  };

  const isInstalled = (v: string) => !!info && info.installed.includes(v);

  return (
    <div className="app">
      <div className="titlebar">
        <div className="title">TERRARIAMINI LAUNCHER</div>
        <div className="winbtns">
          <button title="Свернуть" onClick={() => api().minimize()}>–</button>
          <button className="close" title="Закрыть" onClick={() => api().close()}>×</button>
        </div>
      </div>

      <div className="tabs">
        {TABS.map((t) => (
          <button
            key={t.id}
            className={tab === t.id ? 'active' : ''}
            onClick={() => setTab(t.id)}
          >
            {t.label}
            {t.id === 'console' && lines.length > 0 && <span className="dot" />}
          </button>
        ))}
      </div>

      <div className="content">
        {info?.error && (
          <div className="warnbox">
            ⚠ {info.error}
            <button className="linkbtn" onClick={() => refresh()}>повторить</button>
          </div>
        )}

        {tab === 'main' && (
          <div className="panel main">
            <div className="bigtitle">TERRARIAMINI</div>
            <div className="dim">
              Лаунчер v{info ? info.version : '...'} ·{' '}
              {running ? <span className="ok">игра запущена</span> : 'игра не запущена'}
            </div>

            <select
              className="vselect"
              value={selected}
              onChange={(e) => setSelected(e.target.value)}
              disabled={running}
            >
              {playItems.length > 0 ? (
                playItems.map((p) => (
                  <option key={p.id} value={p.id}>{p.label}</option>
                ))
              ) : (
                <option value="">Нечего запускать</option>
              )}
            </select>

            {running ? (
              <button className="pix red bigplay" onClick={stop}>ОСТАНОВИТЬ ИГРУ</button>
            ) : (
              <button
                className="pix green bigplay"
                disabled={!selected || busy !== ''}
                onClick={play}
              >
                ИГРАТЬ
              </button>
            )}

            {playItems.length === 0 && (
              <div className="dim center">
                Установи версию на вкладке «ВЕРСИИ» — играть можно сразу после установки
              </div>
            )}
          </div>
        )}

        {tab === 'versions' && (
          <div className="panel">
            <h2>ДОСТУПНЫЕ ВЕРСИИ</h2>
            {info && !info.error && info.available.length === 0 && (
              <div className="dim">Список версий пуст. Проверь launcher.json в репозитории.</div>
            )}
            {info && !info.error && info.available.map((v) => (
              <div key={v} className="card">
                <div className="verrow">
                  <div>
                    <span className="vname">Версия {v}</span>
                    {v === info.latest && <span className="vtag">последняя</span>}
                    {isInstalled(v) && <span className="vtag">установлена</span>}
                  </div>
                  <div className="rowbtns">
                    {isInstalled(v) ? (
                      <>
                        <button className="pix gray" onClick={() => openFolder('versions:open', v)}>
                          ПАПКА
                        </button>
                        <button
                          className="pix red"
                          disabled={running || busy !== ''}
                          onClick={() => deleteVersion(v)}
                        >
                          УДАЛИТЬ
                        </button>
                      </>
                    ) : (
                      <button
                        className="pix yellow"
                        disabled={busy !== '' || running}
                        onClick={() => install(v)}
                      >
                        {busy === 'install:' + v ? 'СКАЧИВАНИЕ...' : 'УСТАНОВИТЬ'}
                      </button>
                    )}
                  </div>
                </div>
                {busy === 'install:' + v && (
                  <div className="progresswrap">
                    <div style={{ width: (installPct ?? 0) + '%' }} />
                  </div>
                )}
              </div>
            ))}
          </div>
        )}

        {tab === 'builds' && (
          <div className="panel">
            <h2>СБОРКИ</h2>
            <div className="dim">Сборка — копия версии со своими модами и скинами.</div>

            <div className="toolbar">
              <input
                className="vselect"
                placeholder="Имя сборки"
                maxLength={40}
                value={newBuildName}
                onChange={(e) => setNewBuildName(e.target.value)}
              />
              <select
                className="vselect"
                value={newBuildVersion}
                onChange={(e) => setNewBuildVersion(e.target.value)}
              >
                {info && info.installed.length > 0 ? (
                  info.installed.map((v) => <option key={v} value={v}>Версия {v}</option>)
                ) : (
                  <option value="">Нет установленных версий</option>
                )}
              </select>
              <button
                className="pix green"
                disabled={!newBuildName.trim() || !newBuildVersion || running}
                onClick={createBuild}
              >
                СОЗДАТЬ
              </button>
            </div>

            {builds.length === 0 ? (
              <div className="dim">Сборок пока нет.</div>
            ) : (
              builds.map((b) => (
                <div key={b.name} className="verrow">
                  <div>
                    <span className="vname">{b.name}</span>
                    <span className="vtag">версия {b.version}</span>
                  </div>
                  <div className="rowbtns">
                    <button className="pix gray" onClick={() => openFolder('builds:open', b.name)}>
                      ПАПКА
                    </button>
                    <button
                      className="pix red"
                      disabled={running}
                      onClick={() => deleteBuild(b.name)}
                    >
                      УДАЛИТЬ
                    </button>
                  </div>
                </div>
              ))
            )}
          </div>
        )}

        {(tab === 'mods' || tab === 'skin') && (
          <AssetManager
            kind={tab}
            title={tab === 'mods' ? 'МОДЫ' : 'СКИНЫ'}
            description={
              tab === 'mods'
                ? 'Выбери .jar моды — они попадут в папку mods рядом с игрой.'
                : 'Выбери .png скины — они попадут в папку skin рядом с игрой.'
            }
            emptyText={tab === 'mods' ? 'Моды не установлены.' : 'Скины не установлены.'}
            items={playItems}
            target={assetTarget}
            onTargetChange={setAssetTarget}
            running={running}
            onStatus={setStatusMsg}
            onError={setError}
          />
        )}

        {tab === 'console' && (
          <div className="consolewrap">
            <div className="consolebar">
              <span className="dim">{lines.length} строк</span>
              <button onClick={() => setLines([])}>Очистить</button>
            </div>
            <div className="consoleout" ref={outRef}>
              {lines.length === 0 ? (
                <div className="dim">Консоль пуста. Вывод игры появится здесь после запуска.</div>
              ) : (
                lines.map((l, i) => (
                  <div key={i} style={{ color: l.color, fontWeight: l.bold ? 'bold' : 'normal' }}>
                    {l.text}
                  </div>
                ))
              )}
            </div>
          </div>
        )}

        {tab === 'update' && (
          <div className="panel">
            <h2>ОБНОВЛЕНИЯ ЛАУНЧЕРА</h2>
            <div className="dim">Текущая версия: {info ? 'v' + info.version : '...'}</div>
            <div className="dim" style={{ marginTop: 8 }}>
              Папка данных:{' '}
              <code>{info?.appRoot || '%APPDATA%\\terrariamini-launcher'}</code>{' '}
              <button className="linkbtn" onClick={() => openFolder('root:open', '')}>
                открыть
              </button>
            </div>

            <div className="toolbar">
              <button className="pix blue" disabled={checking} onClick={checkUpdate}>
                {checking ? 'ПРОВЕРКА...' : 'ПРОВЕРИТЬ ОБНОВЛЕНИЯ'}
              </button>
              {updateInfo && updatePct === null && (
                <button className="pix green" onClick={runUpdate}>
                  СКАЧАТЬ И УСТАНОВИТЬ v{updateInfo.remoteVersion}
                </button>
              )}
            </div>

            {updatePct !== null && (
              <div style={{ maxWidth: 420 }}>
                <div className="dim">Загрузка обновления... {updatePct}%</div>
                <div className="progresswrap">
                  <div style={{ width: updatePct + '%' }} />
                </div>
              </div>
            )}
          </div>
        )}
      </div>

      {error && (
        <div className="errbox">
          <span>{error}</span>
          <button className="linkbtn" onClick={() => setError('')}>закрыть</button>
        </div>
      )}

      <div className="status">
        {statusMsg || (info ? 'Готово' : 'Загрузка...')}
      </div>
    </div>
  );
}

function AssetManager(props: {
  kind: string;
  items: PlayItem[];
  target: string;
  onTargetChange: (t: string) => void;
  title: string;
  description: string;
  emptyText: string;
  running: boolean;
  onStatus: (s: string) => void;
  onError: (s: string) => void;
}) {
  const [files, setFiles] = useState<string[]>([]);
  const [loading, setLoading] = useState(false);
  const [busy, setBusy] = useState(false);

  const { kind, target, onError } = props;

  useEffect(() => {
    let cancelled = false;
    if (!target) {
      setFiles([]);
      return;
    }
    setLoading(true);
    setFiles([]); // не показываем чужой список
    api()
      .listAssets(kind, target)
      .then((list: string[]) => { if (!cancelled) setFiles(list); })
      .catch(() => { if (!cancelled) setFiles([]); })
      .finally(() => { if (!cancelled) setLoading(false); });

    return () => { cancelled = true; };
  }, [kind, target]);

  const install = async () => {
    setBusy(true);
    onError('');
    try {
      const res: string[] = await api().installAssets(kind, target);
      if (res.length) {
        props.onStatus('Добавлено: ' + res.join(', '));
        setFiles((prev) => Array.from(new Set([...prev, ...res])).sort());
      }
    } catch (e) {
      onError(getErr(e));
    } finally {
      setBusy(false);
    }
  };

  const remove = async (name: string) => {
    if (!window.confirm(`Удалить «${name}»?`)) return;
    try {
      await api().deleteAsset(kind, target, name);
      setFiles((prev) => prev.filter((i) => i !== name));
      props.onStatus('Удалено: ' + name);
    } catch (e) {
      onError(getErr(e));
    }
  };

  return (
    <div className="panel">
      <h2>{props.title}</h2>
      <div className="dim">{props.description}</div>

      <div className="toolbar">
        <select
          className="vselect"
          value={props.target}
          onChange={(e) => props.onTargetChange(e.target.value)}
        >
          {props.items.length > 0 ? (
            props.items.map((p) => (
              <option key={p.id} value={p.id}>{p.label}</option>
            ))
          ) : (
            <option value="">Нечего выбрать</option>
          )}
        </select>
        <button
          className="pix green"
          disabled={!props.target || busy || props.running}
          onClick={install}
        >
          {busy ? 'УСТАНОВКА...' : 'ВЫБРАТЬ ФАЙЛЫ'}
        </button>
      </div>

      {loading ? (
        <div className="dim">Загрузка...</div>
      ) : files.length === 0 ? (
        <div className="dim">{props.emptyText}</div>
      ) : (
        files.map((name) => (
          <div key={name} className="verrow">
            <div><span className="vname small">{name}</span></div>
            <button className="pix red" onClick={() => remove(name)}>УДАЛИТЬ</button>
          </div>
        ))
      )}
    </div>
  );
}

export default App;