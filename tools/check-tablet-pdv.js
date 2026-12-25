/* Verificações estáticas do PDV tablet embutido no APK (Android 4.4.4 / WebView Chromium ~30).
   Roda no GitHub Actions antes do Gradle e localmente com: node tools/check-tablet-pdv.js */
const fs = require('fs');
const path = require('path');
const vm = require('vm');

const assets = path.join(__dirname, '..', 'app', 'src', 'main', 'assets', 'cilda');

function inlineScripts(file) {
  const html = fs.readFileSync(path.join(assets, file), 'utf8');
  const scripts = [];
  const re = /<script\b([^>]*)>([\s\S]*?)<\/script>/gi;
  let m;
  while ((m = re.exec(html)) !== null) {
    if (/\bsrc\s*=/.test(m[1])) throw new Error(file + ': script externo não permitido no APK: ' + m[0].slice(0, 120));
    if (m[2].trim()) scripts.push(m[2]);
  }
  return { html, scripts };
}

// index.html: PDV atualizado, arquivo único ES5, sem APIs modernas.
const index = inlineScripts('index.html');
if (!index.scripts.length) throw new Error('index.html: nenhum script inline encontrado');
index.scripts.forEach(function (code, i) { new vm.Script(code, { filename: 'index.html#' + i }); });
[/\bconst\s/, /\blet\s/, /\bclass\s/, /\basync\s/, /\bawait\s/, /=>/, /\bfetch\s*\(/, /\bPromise\b/, /\bBarcodeDetector\b/].forEach(function (re) {
  index.scripts.forEach(function (code) {
    if (re.test(code)) throw new Error('index.html: JS/API moderno incompatível com Android 4.4.4: ' + re);
  });
});
// Chaves locais cb_p2/cb_s/cb_c/cb_h/cb_cfg, montadas com o prefixo cb_ em ld()/sv().
['cb_', "ld('p2'", "ld('s'", "ld('c'", "ld('h'", "ld('cfg'"].forEach(function (key) {
  if (index.html.indexOf(key) < 0) throw new Error('index.html: chave de dados locais ausente: ' + key);
});

// identifica.html do APK: versão ES5 do tablet (a da raiz é web e usa fetch/supabase-js).
const identifica = inlineScripts('identifica.html');
identifica.scripts.forEach(function (code, i) { new vm.Script(code, { filename: 'identifica.html#' + i }); });

// leitor.html roda no smartphone (navegador moderno); aqui só sintaxe.
const leitor = inlineScripts('leitor.html');
leitor.scripts.forEach(function (code, i) { new vm.Script(code, { filename: 'leitor.html#' + i }); });

console.log('PDV tablet (APK) checks passed: index/identifica/leitor OK, ES5 no index.');
