/* Regressão de segurança do APK do PDV (SSL, cleartext, pontes JS, navegação).
   node tools/security-bridges-test.js
   Estático de propósito: roda sem Android SDK e trava a volta dos furos
   corrigidos em 01/01/2027 (handler.proceed, cleartext, ponte em qualquer página). */
const fs = require('fs');
const path = require('path');
const base = path.join(__dirname, '..');
let n = 0;
function ok(cond, msg) { n++; if (!cond) throw new Error(msg); }

const java = fs.readFileSync(
  path.join(base, 'app/src/main/java/com/cilda/pdv/MainActivity.java'), 'utf8');
const manifest = fs.readFileSync(
  path.join(base, 'app/src/main/AndroidManifest.xml'), 'utf8');
const gradle = fs.readFileSync(path.join(base, 'app/build.gradle'), 'utf8');

// 1) SSL: nunca prosseguir com certificado inválido, nem p/ o host do PDV.
ok(java.indexOf('.proceed()') < 0, 'handler.proceed() voltou');
const ssl = java.slice(java.indexOf('public void onReceivedSslError'),
  java.indexOf('public void onReceivedError'));
ok(ssl.indexOf('handler.cancel()') >= 0, 'onReceivedSslError sem handler.cancel()');
ok(ssl.indexOf('Toast.makeText') >= 0, 'erro SSL sem aviso visível ao usuário');
ok(ssl.indexOf('Log.w') >= 0, 'erro SSL sem log');

// 2) Cleartext desligado no manifesto e no WebView (Android 4.4 ignora o atributo).
ok(manifest.indexOf('usesCleartextTraffic="false"') >= 0, 'cleartext não está false');
ok(manifest.indexOf('usesCleartextTraffic="true"') < 0, 'cleartext true voltou');
ok(java.indexOf('MIXED_CONTENT_NEVER_ALLOW') >= 0, 'mixed content não é NEVER_ALLOW');
ok(java.indexOf('MIXED_CONTENT_COMPATIBILITY_MODE') < 0, 'mixed content compatível voltou');
ok(java.indexOf('"http".equalsIgnoreCase(scheme)') >= 0,
  'shouldInterceptRequest não bloqueia http:// no Android 4.4');

// 3) Nenhum destino http:// no código/assets do PDV (só https://).
['index.html', 'identifica.html', 'leitor.html'].forEach(function (f) {
  const html = fs.readFileSync(path.join(base, 'app/src/main/assets/cilda', f), 'utf8');
  ok(html.indexOf('http://') < 0, f + ' ganhou destino http://');
});

// 4) Pontes JS só nascem em installBridges() e são removidas ao sair do PDV.
['AndroidPrinter', 'AndroidHttp', 'AndroidTools'].forEach(function (name) {
  ok(java.split('addJavascriptInterface(').length - 1 === 3,
    'addJavascriptInterface fora de installBridges()');
  ok(java.indexOf('removeJavascriptInterface("' + name + '")') >= 0,
    name + ' sem removeJavascriptInterface');
});
const install = java.slice(java.indexOf('private void installBridges()'),
  java.indexOf('private void removeBridges()'));
ok(install.indexOf('addJavascriptInterface') >= 0, 'installBridges sem pontes');
ok(java.indexOf('removeBridges();') >= 0, 'removeBridges nunca é chamado');

// 5) Confiança começa desligada e cada ponte confere antes de agir.
ok(/trustedPageActive = false/.test(java), 'trustedPageActive não começa false');
ok(java.indexOf('currentHost') < 0, 'currentHost (confiança por host solto) voltou');
ok((java.match(/!trustedPageActive/g) || []).length >= 8,
  'pontes/callbacks sem conferir trustedPageActive');

// 6) Navegação: só documento embutido dentro do WebView; externo fora, sem pontes;
//    intent://file://javascript: bloqueados; rawbt: (impressão) preservado.
const nav = java.slice(java.indexOf('public boolean shouldOverrideUrlLoading'),
  java.indexOf('public void onPageFinished'));
ok(nav.indexOf('isTrustedDocumentUrl(url)') >= 0, 'navegação sem lista de documentos confiáveis');
ok(nav.indexOf('openExternal(url)') >= 0, 'link externo não abre fora do WebView');
ok(nav.indexOf('view.loadUrl(url)') >= 0, 'documento confiável não carrega no WebView');
ok(nav.indexOf('"rawbt"') >= 0, 'impressão RawBT quebraria (rawbt: bloqueado)');
ok(nav.indexOf('Link bloqueado por segurança') >= 0, 'esquema perigoso sem bloqueio/aviso');
['/index.html', '/identifica.html', '/leitor.html'].forEach(function (p) {
  ok(java.indexOf('"' + p + '"') >= 0, 'documento confiável sumiu: ' + p);
});

// 7) AndroidHttp continua só p/ o Supabase do PDV, https, caminhos usados.
ok(java.indexOf('cxawkwfrvdvrnxpofadr.supabase.co') >= 0, 'host Supabase mudou');
ok(java.indexOf('path.startsWith("/auth/v1/")') >= 0, 'AndroidHttp sem limite /auth/v1/');
ok(java.indexOf('path.startsWith("/rest/v1/")') >= 0, 'AndroidHttp sem limite /rest/v1/');
ok(java.indexOf('setInstanceFollowRedirects(false)') >= 0, 'AndroidHttp seguindo redirect');

// 8) WebView sem leitura local a partir da página; injeções só no PDV.
ok(java.indexOf('setAllowFileAccess(false)') >= 0, 'file access liberado');
ok(java.indexOf('setAllowUniversalAccessFromFileURLs(false)') >= 0, 'universal access liberado');
const finished = java.slice(java.indexOf('public void onPageFinished'),
  java.indexOf('public void onPageStarted'));
ok(finished.indexOf('isTrustedDocumentUrl(url)') >= 0,
  'TRACK_JS/PRINT_JS injetados em qualquer página');

// 9) Versão/dados preservados: sem bump, minSdk do tablet intacto.
ok(/versionName '1\.1\.0'/.test(gradle), 'versionName mudou (era p/ preservar 1.1.0)');
ok(/minSdk 19/.test(gradle), 'minSdk não é 19 (tablet Android 4.4)');

console.log('Segurança PDV APK: ' + n + ' checks passed.');
