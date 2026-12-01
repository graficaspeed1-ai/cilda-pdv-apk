/* Static checks for the Android 4.4 product-identification page. */
const fs = require('fs');
const vm = require('vm');
const html = fs.readFileSync(__dirname + '/../app/src/main/assets/cilda/identifica.html', 'utf8');
const scripts = html.match(/<script>([\\s\\S]*?)<\\/script>/i);
if (!scripts) throw new Error('Inline application script not found');
new vm.Script(scripts[1]);
if (/\\b(const|let|class|async|await)\\b|=>|\\b(fetch|Promise|BarcodeDetector)\\b/.test(scripts[1])) {
  throw new Error('Modern JavaScript/API found in Android 4.4 page');
}
['onBarcodeScanned', 'snapshots?store_id=eq.', 'profiles?select=store_id', 'return=representation'].forEach(function (s) {
  if (html.indexOf(s) < 0) throw new Error('Missing expected integration: ' + s);
});
console.log('Android 4.4 identification page checks passed.');
