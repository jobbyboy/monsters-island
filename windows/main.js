// Monsters Island per Windows: all'avvio controlla GitHub, scarica la nuova versione del gioco se c'è, poi parte.
const { app, BrowserWindow, shell } = require('electron');
const path = require('path');
const fs = require('fs');
const https = require('https');

const BASE = 'https://github.com/rottenspace/monsters-island/releases/download/ultima/';
const SHELL = 1; // versione del programma Windows: aumentarla solo quando cambia questo file
// Versione Steam: il gioco è dentro il programma e lo aggiorna Steam (niente download da GitHub)
const STEAM = fs.existsSync(path.join(__dirname, 'steam.txt'));

function get(url, onProgress, redirects = 0) {
  return new Promise((resolve, reject) => {
    https.get(url, { headers: { 'User-Agent': 'MonstersIsland' } }, res => {
      if ([301, 302, 303, 307, 308].includes(res.statusCode) && res.headers.location && redirects < 6) {
        res.resume(); return resolve(get(res.headers.location, onProgress, redirects + 1));
      }
      if (res.statusCode !== 200) { res.resume(); return reject(new Error('http ' + res.statusCode)); }
      const total = +res.headers['content-length'] || 0; let got = 0; const parts = [];
      res.on('data', c => { parts.push(c); got += c.length; if (onProgress && total) onProgress(Math.round(got * 100 / total)); });
      res.on('end', () => { const b = Buffer.concat(parts); if (total && b.length !== total) reject(new Error('incompleto')); else resolve(b); });
      res.on('error', reject);
    }).on('error', reject).setTimeout(20000, function () { this.destroy(new Error('timeout')); });
  });
}

let win;
const TXT = { // it, en, es, fr, de, pt, ja, ko, zh
  chk: ['Controllo aggiornamenti…', 'Checking for updates…', 'Buscando actualizaciones…', 'Recherche de mises à jour…', 'Suche nach Updates…', 'Procurando atualizações…', 'アップデートを確認中…', '업데이트 확인 중…', '正在检查更新…'],
  newv: ['Scarico la nuova versione del gioco…', 'Downloading the new game version…', 'Descargando la nueva versión del juego…', 'Téléchargement de la nouvelle version du jeu…', 'Neue Spielversion wird geladen…', 'Baixando a nova versão do jogo…', '新しいバージョンをダウンロード中…', '새 버전을 다운로드하는 중…', '正在下载新版本游戏…'],
  dl: ['Scarico l\'aggiornamento…', 'Downloading update…', 'Descargando actualización…', 'Téléchargement de la mise à jour…', 'Update wird geladen…', 'Baixando a atualização…', 'アップデートをダウンロード中…', '업데이트 다운로드 중…', '正在下载更新…'],
  done: ['Aggiornamento completato!', 'Update complete!', '¡Actualización completada!', 'Mise à jour terminée !', 'Update abgeschlossen!', 'Atualização concluída!', 'アップデート完了！', '업데이트 완료!', '更新完成！'],
  latest: ['Hai già l\'ultima versione', 'You already have the latest version', 'Ya tienes la última versión', 'Vous avez déjà la dernière version', 'Du hast bereits die neueste Version', 'Você já tem a versão mais recente', 'すでに最新バージョンです', '이미 최신 버전입니다', '已是最新版本'],
  offline: ['Nessuna connessione: avvio la versione salvata', 'No connection: starting the saved version', 'Sin conexión: iniciando la versión guardada', 'Pas de connexion : lancement de la version enregistrée', 'Keine Verbindung: gespeicherte Version wird gestartet', 'Sem conexão: iniciando a versão salva', 'オフライン：保存済みのバージョンで起動します', '연결 없음: 저장된 버전으로 시작합니다', '无网络连接：启动已保存的版本'],
  nt: ['Nuova versione', 'New version', 'Nueva versión', 'Nouvelle version', 'Neue Version', 'Nova versão', '新しいバージョン', '새 버전', '新版本'],
  nm: ['È disponibile un nuovo programma di installazione di Monsters Island. Vuoi scaricarlo? I salvataggi restano.', 'A new Monsters Island installer is available. Download it? Your saves will be kept.', 'Hay un nuevo instalador de Monsters Island. ¿Descargarlo? Tus partidas se conservan.', 'Un nouvel installateur de Monsters Island est disponible. Le télécharger ? Vos sauvegardes sont conservées.', 'Ein neues Installationsprogramm für Monsters Island ist verfügbar. Herunterladen? Deine Spielstände bleiben erhalten.', 'Há um novo instalador do Monsters Island. Baixar? Seus jogos salvos serão mantidos.', 'モンスターズ・アイランドの新しいインストーラーがあります。ダウンロードしますか？セーブデータは残ります。', '몬스터즈 아일랜드의 새 설치 프로그램이 있습니다. 다운로드할까요? 저장 데이터는 유지됩니다.', '有新的怪兽岛安装程序。要下载吗？你的存档会保留。'],
  upd: ['Aggiorna all\'ultima versione', 'Update to the latest version', 'Actualizar a la última versión', 'Mettre à jour', 'Auf neueste Version aktualisieren', 'Atualizar para a versão mais recente', '最新バージョンに更新', '최신 버전으로 업데이트', '更新到最新版本'],
  later: ['Più tardi', 'Later', 'Más tarde', 'Plus tard', 'Später', 'Mais tarde', 'あとで', '나중에', '稍后']
};
function T(k) { let l = 'en'; try { l = (require('electron').app.getLocale() || 'en').slice(0, 2); } catch (e) {} const i = { it: 0, es: 2, fr: 3, de: 4, pt: 5, ja: 6, ko: 7, zh: 8 }[l] ?? 1; return (TXT[k] || [k])[i] || k; }
function say(t, p) { if (win) win.webContents.executeJavaScript(`window.postMessage(${JSON.stringify({ t, p })},'*')`).catch(() => {}); }

async function updateThenStart() {
  const dir = path.join(app.getPath('userData'), 'gioco');
  fs.mkdirSync(dir, { recursive: true });
  const verFile = path.join(dir, 'versione.txt');
  const local = fs.existsSync(verFile) ? parseInt(fs.readFileSync(verFile, 'utf8')) || 0 : 0;
  let askShell = false;
  try {
    const v = JSON.parse((await get(BASE + 'version.json')).toString());
    askShell = (v.win || 0) > SHELL;
    if ((v.game || 0) > local || !fs.existsSync(path.join(dir, 'index.html'))) {
      say(T('newv'), 0);
      if (!fs.existsSync(path.join(dir, 'three.min.js'))) fs.writeFileSync(path.join(dir, 'three.min.js'), await get(BASE + 'three.min.js'));
      const html = await get(BASE + 'index.html', p => say(T('dl') + ' ' + p + '%', p));
      fs.writeFileSync(path.join(dir, 'index.html'), html);
      fs.writeFileSync(verFile, String(v.game || 0));
      say(T('done'), 100);
    } else say(T('latest'), 100);
  } catch (e) {
    say(T('offline'), 100);
  }
  const downloaded = path.join(dir, 'index.html');
  const target = fs.existsSync(downloaded) && fs.existsSync(path.join(dir, 'three.min.js')) ? downloaded : path.join(__dirname, 'game', 'index.html');
  setTimeout(() => {
    win.loadFile(target);
    if (askShell) setTimeout(() => {
      const { dialog } = require('electron');
      dialog.showMessageBox(win, { type: 'info', buttons: [T('upd'), T('later')], title: T('nt'), message: T('nm') })
        .then(r => { if (r.response === 0) shell.openExternal(BASE + 'MonstersIsland-Setup.exe'); });
    }, 3000);
  }, 700);
}

function confirmQuit(e) {
  // il gioco chiede conferma se ci sono progressi non salvati
  const { dialog } = require('electron');
  const r = dialog.showMessageBoxSync(win, { type: 'question', buttons: ['Esci senza salvare', 'Annulla'], defaultId: 1, cancelId: 1, title: 'Monsters Island', message: 'Uscire senza salvare?', detail: 'Hai dei progressi non salvati. Per salvare apri il menu Pausa (tasto P) e premi «Salva i tuoi progressi».' });
  if (r === 0) e.preventDefault();
}

app.whenReady().then(() => {
  win = new BrowserWindow({
    width: 1280, height: 720, minWidth: 800, minHeight: 450, backgroundColor: '#1a1008',
    icon: path.join(__dirname, 'icon.ico'), autoHideMenuBar: true, title: 'Monsters Island',
    webPreferences: { contextIsolation: true, webSecurity: false }
  });
  win.setMenuBarVisibility(false);
  win.webContents.setUserAgent(win.webContents.getUserAgent() + ' MonstersIslandDesktop' + (STEAM ? ' Steam' : ''));
  win.webContents.on('will-prevent-unload', confirmQuit);
  if (STEAM) win.setFullScreen(true);
  win.webContents.on('before-input-event', (e, input) => { if (input.type === 'keyDown' && input.key === 'F11') win.setFullScreen(!win.isFullScreen()); });
  if (STEAM) win.loadFile(path.join(__dirname, 'game', 'index.html'));
  else win.loadFile(path.join(__dirname, 'splash.html')).then(() => { say(T('chk'), 0); updateThenStart(); });
});
app.on('window-all-closed', () => app.quit());
