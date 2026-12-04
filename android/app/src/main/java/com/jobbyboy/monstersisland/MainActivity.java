package com.jobbyboy.monstersisland;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {
    // Versione del "guscio" Android: va aumentata solo quando cambia questo file Java.
    static final int SHELL = 5;
    // APK di prova (debug): annunci di PROVA di Google. Versione Google Play (release): annunci veri.
    static final String AD_INTER = BuildConfig.PLAY_STORE ? "ca-app-pub-7619205583660579/2504489698" : "ca-app-pub-3940256099942544/1033173712";
    static final String AD_REWARD = BuildConfig.PLAY_STORE ? "ca-app-pub-7619205583660579/1860270679" : "ca-app-pub-3940256099942544/5224354917";
    private com.google.android.gms.ads.interstitial.InterstitialAd inter;
    private com.google.android.gms.ads.rewarded.RewardedAd reward;
    static final String BASE = "https://github.com/rottenspace/monsters-island/releases/download/ultima/";

    private WebView web;
    private LinearLayout splash;
    private TextView status;
    private ProgressBar bar;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = getSharedPreferences("gioco", MODE_PRIVATE);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new AdsBridge(), "NativeAds");
        try { com.google.android.gms.ads.MobileAds.initialize(this, st -> { runOnUiThread(() -> { loadInter(); loadReward(); }); }); } catch (Throwable t) {}
        web.setVisibility(View.INVISIBLE);
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));

        splash = new LinearLayout(this);
        splash.setOrientation(LinearLayout.VERTICAL);
        splash.setGravity(Gravity.CENTER);
        splash.setBackgroundColor(Color.rgb(26, 16, 8));
        android.widget.ImageView title = new android.widget.ImageView(this);
        title.setImageResource(R.drawable.splash_logo);
        title.setAdjustViewBounds(true);
        int lsz = Math.min(getResources().getDisplayMetrics().heightPixels, getResources().getDisplayMetrics().widthPixels) * 55 / 100;
        status = new TextView(this);
        status.setText(T("chk"));
        status.setTextColor(Color.rgb(240, 225, 195));
        status.setTextSize(16);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, dp(14), 0, dp(10));
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setIndeterminate(true);
        splash.addView(title, new LinearLayout.LayoutParams(lsz, lsz));
        splash.addView(status);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(280), dp(12));
        splash.addView(bar, lp);
        root.addView(splash, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        immersive();

        new Thread(this::updateThenStart).start();
    }

    private static final java.util.Map<String,String[]> TXT=new java.util.HashMap<>();
    static {
        // ordine: it, en, es, fr, de
        TXT.put("chk",new String[]{"Controllo aggiornamenti…","Checking for updates…","Buscando actualizaciones…","Recherche de mises à jour…","Suche nach Updates…","Procurando atualizações…","アップデートを確認中…","업데이트 확인 중…","正在检查更新…"});
        TXT.put("newv",new String[]{"Scarico la nuova versione del gioco…","Downloading the new game version…","Descargando la nueva versión del juego…","Téléchargement de la nouvelle version du jeu…","Neue Spielversion wird geladen…","Baixando a nova versão do jogo…","新しいバージョンをダウンロード中…","새 버전을 다운로드하는 중…","正在下载新版本游戏…"});
        TXT.put("eng",new String[]{"Preparo il motore 3D…","Preparing the 3D engine…","Preparando el motor 3D…","Préparation du moteur 3D…","3D-Engine wird vorbereitet…","Preparando o motor 3D…","3Dエンジンを準備中…","3D 엔진 준비 중…","正在准备3D引擎…"});
        TXT.put("dl",new String[]{"Scarico l'aggiornamento…","Downloading update…","Descargando actualización…","Téléchargement de la mise à jour…","Update wird geladen…","Baixando a atualização…","アップデートをダウンロード中…","업데이트 다운로드 중…","正在下载更新…"});
        TXT.put("done",new String[]{"Aggiornamento completato!","Update complete!","¡Actualización completada!","Mise à jour terminée !","Update abgeschlossen!","Atualização concluída!","アップデート完了！","업데이트 완료!","更新完成！"});
        TXT.put("latest",new String[]{"Hai già l'ultima versione","You already have the latest version","Ya tienes la última versión","Vous avez déjà la dernière version","Du hast bereits die neueste Version","Você já tem a versão mais recente","すでに最新バージョンです","이미 최신 버전입니다","已是最新版本"});
        TXT.put("offline",new String[]{"Nessuna connessione: avvio la versione salvata","No connection: starting the saved version","Sin conexión: iniciando la versión guardada","Pas de connexion : lancement de la version enregistrée","Keine Verbindung: gespeicherte Version wird gestartet","Sem conexão: iniciando a versão salva","オフライン：保存済みのバージョンで起動します","연결 없음: 저장된 버전으로 시작합니다","无网络连接：启动已保存的版本"});
        TXT.put("nt",new String[]{"Nuova app disponibile","New app available","Nueva app disponible","Nouvelle application disponible","Neue App verfügbar","Novo app disponível","新しいアプリがあります","새 앱이 있습니다","有新版应用"});
        TXT.put("nm",new String[]{"Questa volta serve reinstallare l'app di Monsters Island. Vuoi scaricarla adesso? I salvataggi restano.","This time Monsters Island needs to be reinstalled. Download it now? Your saves will be kept.","Esta vez hay que reinstalar Monsters Island. ¿Quieres descargarla ahora? Tus partidas se conservan.","Cette fois, il faut réinstaller Monsters Island. La télécharger maintenant ? Vos sauvegardes sont conservées.","Diesmal muss Monsters Island neu installiert werden. Jetzt herunterladen? Deine Spielstände bleiben erhalten.","Desta vez é preciso reinstalar o Monsters Island. Baixar agora? Seus jogos salvos serão mantidos.","今回はモンスターズ・アイランドの再インストールが必要です。今すぐダウンロードしますか？セーブデータは残ります。","이번에는 몬스터즈 아일랜드를 다시 설치해야 합니다. 지금 다운로드할까요? 저장 데이터는 유지됩니다.","这次需要重新安装怪兽岛。现在下载吗？你的存档会保留。"});
        TXT.put("upd",new String[]{"Aggiorna all'ultima versione","Update to the latest version","Actualizar a la última versión","Mettre à jour","Auf neueste Version aktualisieren","Atualizar para a versão mais recente","最新バージョンに更新","최신 버전으로 업데이트","更新到最新版本"});
        TXT.put("later",new String[]{"Più tardi","Later","Más tarde","Plus tard","Später","Mais tarde","あとで","나중에","稍后"});
    }
    private static String T(String k) {
        String l = java.util.Locale.getDefault().getLanguage();
        int i = l.equals("it") ? 0 : l.equals("es") ? 2 : l.equals("fr") ? 3 : l.equals("de") ? 4 : l.equals("pt") ? 5 : l.equals("ja") ? 6 : l.equals("ko") ? 7 : l.equals("zh") ? 8 : 1;
        String[] a = TXT.get(k); return a == null ? k : a[i];
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private File gameDir() { File d = new File(getFilesDir(), "gioco"); d.mkdirs(); return d; }

    private void say(String t, int pct) {
        runOnUiThread(() -> {
            status.setText(t);
            if (pct < 0) bar.setIndeterminate(true); else { bar.setIndeterminate(false); bar.setProgress(pct); }
        });
    }

    private String fetchText(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(6000); c.setReadTimeout(8000); c.setInstanceFollowRedirects(true);
        if (c.getResponseCode() != 200) throw new Exception("http " + c.getResponseCode());
        BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()));
        StringBuilder sb = new StringBuilder(); String l; while ((l = r.readLine()) != null) sb.append(l); r.close();
        return sb.toString();
    }

    private int num(String json, String key) {
        int i = json.indexOf("\"" + key + "\"");
        if (i < 0) return -1;
        String t = json.substring(json.indexOf(':', i) + 1).replaceAll("^[^0-9]*", "");
        StringBuilder n = new StringBuilder();
        for (char ch : t.toCharArray()) { if (Character.isDigit(ch)) n.append(ch); else break; }
        return n.length() == 0 ? -1 : Integer.parseInt(n.toString());
    }

    private void download(String url, File out, String label) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000); c.setReadTimeout(20000); c.setInstanceFollowRedirects(true);
        if (c.getResponseCode() != 200) throw new Exception("http " + c.getResponseCode());
        long total = c.getContentLengthLong(), got = 0;
        File tmp = new File(out.getPath() + ".tmp");
        try (InputStream in = c.getInputStream(); FileOutputStream fo = new FileOutputStream(tmp)) {
            byte[] buf = new byte[65536]; int n; int last = -1;
            while ((n = in.read(buf)) > 0) {
                fo.write(buf, 0, n); got += n;
                if (total > 0) { int p = (int) (got * 100 / total); if (p != last) { last = p; say(label + " " + p + "%", p); } }
            }
        }
        if (total > 0 && got != total) { tmp.delete(); throw new Exception("incompleto"); }
        if (!tmp.renameTo(out)) throw new Exception("rinomina");
    }

    private void updateThenStart() {
        boolean shellUpdate = false;
        try {
            String js = fetchText(BASE + "version.json");
            int remoteGame = num(js, "game");
            int remoteShell = num(js, "shell");
            shellUpdate = remoteShell > SHELL;
            File html = new File(gameDir(), "index.html");
            int bundled = bundledVersion();
            int localGame = Math.max(bundled, html.exists() ? prefs.getInt("gameV", 0) : 0);
            if (remoteGame > localGame) {
                say(T("newv"), 0);
                File three = new File(gameDir(), "three.min.js");
                if (!three.exists()) download(BASE + "three.min.js", three, T("eng"));
                download(BASE + "index.html", html, T("dl"));
                prefs.edit().putInt("gameV", remoteGame).apply();
                say(T("done"), 100);
            } else {
                say(T("latest"), 100);
            }
        } catch (Exception e) {
            say(T("offline"), -1);
        }
        final boolean askShell = shellUpdate;
        runOnUiThread(() -> startGame(askShell));
    }

    private int bundledVersion() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode; } catch (Exception e) { return 1; }
    }

    private void startGame(boolean askShell) {
        File html = new File(gameDir(), "index.html");
        boolean useDownloaded = html.exists() && new File(gameDir(), "three.min.js").exists()
                && prefs.getInt("gameV", 0) > bundledVersion();
        String url = useDownloaded ? Uri.fromFile(html).toString() : "file:///android_asset/index.html";
        web.loadUrl(url);
        web.postDelayed(() -> { splash.setVisibility(View.GONE); web.setVisibility(View.VISIBLE); }, 900);
        if (askShell && !BuildConfig.PLAY_STORE) web.postDelayed(this::askApkUpdate, 2500); // la versione Google Play si aggiorna solo tramite lo Store
    }

    private void askApkUpdate() {
        if (isFinishing()) return;
        new AlertDialog.Builder(this)
            .setTitle(T("nt"))
            .setMessage(T("nm"))
            .setPositiveButton(T("upd"), (d, w) ->
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(BASE + "MonstersIsland.apk"))))
            .setNegativeButton(T("later"), null)
            .show();
    }


    private com.google.android.gms.ads.AdRequest req() { return new com.google.android.gms.ads.AdRequest.Builder().build(); }
    private void loadInter() {
        try { com.google.android.gms.ads.interstitial.InterstitialAd.load(this, AD_INTER, req(), new com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback() {
            @Override public void onAdLoaded(com.google.android.gms.ads.interstitial.InterstitialAd a) { inter = a; }
            @Override public void onAdFailedToLoad(com.google.android.gms.ads.LoadAdError e) { inter = null; web.postDelayed(MainActivity.this::loadInter, 60000); }
        }); } catch (Throwable t) {}
    }
    private void loadReward() {
        try { com.google.android.gms.ads.rewarded.RewardedAd.load(this, AD_REWARD, req(), new com.google.android.gms.ads.rewarded.RewardedAdLoadCallback() {
            @Override public void onAdLoaded(com.google.android.gms.ads.rewarded.RewardedAd a) { reward = a; }
            @Override public void onAdFailedToLoad(com.google.android.gms.ads.LoadAdError e) { reward = null; web.postDelayed(MainActivity.this::loadReward, 30000); }
        }); } catch (Throwable t) {}
    }
    private void js(String code) { runOnUiThread(() -> web.evaluateJavascript("(function(){try{" + code + "}catch(e){}})()", null)); }
    class AdsBridge {
        @android.webkit.JavascriptInterface public boolean available() { return true; }
        @android.webkit.JavascriptInterface public boolean rewardReady() { return reward != null; }
        @android.webkit.JavascriptInterface public void showInterstitial() {
            runOnUiThread(() -> {
                if (inter == null) { js("adDone('inter',false)"); loadInter(); return; }
                inter.setFullScreenContentCallback(new com.google.android.gms.ads.FullScreenContentCallback() {
                    @Override public void onAdDismissedFullScreenContent() { inter = null; loadInter(); immersive(); js("adDone('inter',true)"); }
                    @Override public void onAdFailedToShowFullScreenContent(com.google.android.gms.ads.AdError e) { inter = null; loadInter(); js("adDone('inter',false)"); }
                });
                inter.show(MainActivity.this);
            });
        }
        @android.webkit.JavascriptInterface public void showRewarded(final String tag) {
            runOnUiThread(() -> {
                if (reward == null) { js("adDone('" + tag + "',false)"); loadReward(); return; }
                final boolean[] got = {false};
                reward.setFullScreenContentCallback(new com.google.android.gms.ads.FullScreenContentCallback() {
                    @Override public void onAdDismissedFullScreenContent() { reward = null; loadReward(); immersive(); js("adDone('" + tag + "'," + got[0] + ")"); }
                    @Override public void onAdFailedToShowFullScreenContent(com.google.android.gms.ads.AdError e) { reward = null; loadReward(); js("adDone('" + tag + "',false)"); }
                });
                reward.show(MainActivity.this, r -> got[0] = true);
            });
        }
    }

    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }

    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) immersive(); }
    @Override protected void onPause() { super.onPause(); web.onPause(); }
    @Override protected void onResume() { super.onResume(); web.onResume(); immersive(); }
    @Override public void onBackPressed() { web.evaluateJavascript("(function(){try{pressB()}catch(e){}})()", null); }
}
