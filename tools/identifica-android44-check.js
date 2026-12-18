/* Static checks for the Android 4.4 product-identification page. */
const fs = require('fs');
const vm = require('vm');
const html = fs.readFileSync(__dirname + '/../app/src/main/assets/cilda/identifica.html', 'utf8');
const start = html.indexOf('<script>');
const end = html.indexOf('</script>', start);
if (start < 0 || end < 0) throw new Error('Inline application script not found');
const script = html.substring(start + 8, end);
new vm.Script(script);
['const ', 'let ', 'class ', 'async ', 'await ', '=>', 'fetch(', 'Promise', 'BarcodeDetector'].forEach(function (token) {
  if (script.indexOf(token) >= 0) throw new Error('Modern JavaScript/API found: ' + token);
});
['onBarcodeScanned', 'snapshots?store_id=eq.', 'profiles?select=store_id', 'return=representation'].forEach(function (s) {
  if (html.indexOf(s) < 0) throw new Error('Missing expected integration: ' + s);
});
console.log('Android 4.4 identification page checks passed.');
