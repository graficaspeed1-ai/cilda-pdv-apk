package com.cilda.pdv;

import android.app.Activity;
import android.Manifest;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.CookieSyncManager;
import android.webkit.SslErrorHandler;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.PermissionRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceResponse;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;

import org.conscrypt.Conscrypt;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URL;
import java.security.KeyManagementException;
import java.security.KeyStore;
import java.security.NoSuchAlgorithmException;
import java.security.Provider;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/**
 * WebView simples para o PDV CILDA.
 * Compatível com Android 4.4.4 (API 19) - Samsung Galaxy Tab E SM-T561M.
 * Suporta upload de arquivo e foto pela câmera (input type=file).
 */
public class MainActivity extends Activity {
    private static final String TAG = "CildaPDV";
    private WebView webView;
    private static final String HOME_URL = "https://cildabijueacessorios.netlify.app/";
    private static final String HOME_HOST = "cildabijueacessorios.netlify.app";
    // Único destino permitido para a ponte HTTP nativa (Supabase do PDV).
    private static final String SUPABASE_HOST = "cxawkwfrvdvrnxpofadr.supabase.co";
    private static final int REQ_FILE = 1001;
    private static final int REQ_SCAN = 1002;
    private static final int REQ_CAMERA_PERMISSION = 1003;

    // Injetado em toda página: guarda o último campo focado, define __fillBarcode
    // e captura leitura de leitor físico (USB/Bluetooth) quando nenhum campo está focado.
    private static final String TRACK_JS =
            "(function(){if(window.__trk)return;window.__trk=1;"
            + "document.addEventListener('focus',function(e){var t=e.target;"
            + "if(t&&t.tagName&&/^(INPUT|TEXTAREA)$/.test(t.tagName))window.__lastInput=t;},true);"
            + "window.__fillBarcode=function(c){try{"
            + "if(typeof window.onBarcodeScanned==='function'){window.onBarcodeScanned(c);return 'cb';}"
            + "var el=window.__lastInput;"
            + "if(!el||!document.body.contains(el)||el.offsetWidth===0){el=null;"
            + "var l=document.querySelectorAll('input[type=search],input[type=text],input:not([type])');"
            + "for(var i=0;i<l.length;i++){if(l[i].offsetWidth>0){el=l[i];break;}}}"
            + "if(!el)return 'noinput';"
            + "el.focus();"
            + "var ds=Object.getOwnPropertyDescriptor(Object.getPrototypeOf(el),'value');"
            + "if(ds&&ds.set){ds.set.call(el,c);}else{el.value=c;}"
            + "var f=function(t,k){var e=document.createEvent('Event');e.initEvent(t,true,true);"
            + "if(k){e.keyCode=k;e.which=k;e.key='Enter';}el.dispatchEvent(e);};"
            + "f('input');f('change');f('keydown',13);f('keypress',13);f('keyup',13);"
            + "return 'ok';}catch(x){return 'err:'+x;}};"
            + "var buf='',last=0;"
            + "document.addEventListener('keypress',function(e){"
            + "var t=e.target;if(t&&t.tagName&&/^(INPUT|TEXTAREA|SELECT)$/.test(t.tagName))return;"
            + "var now=new Date().getTime();if(now-last>100)buf='';last=now;"
            + "var ch=e.charCode||e.which||e.keyCode;"
            + "if(ch===13){if(buf.length>=3){window.__fillBarcode(buf);}buf='';return;}"
            + "if(ch>=32)buf+=String.fromCharCode(ch);},true);"
            + "})();";

    // Faz window.print() do site imprimir na térmica (texto do recibo)
    private static final String PRINT_JS =
            "(function(){if(window.__prn)return;window.__prn=1;var orig=window.print;"
            + "window.print=function(){try{if(!window.AndroidPrinter){if(orig)orig.call(window);return;}"
            + "var sels=['#recibo','#cupom','#receipt','#comprovante','#print-area','#area-impressao',"
            + "'.recibo','.cupom','.receipt','.comprovante','.print-area'];var txt='';"
            + "for(var i=0;i<sels.length;i++){var c=document.querySelector(sels[i]);"
            + "if(c){var t=(c.innerText||c.textContent||'').trim();if(t){txt=t;break;}}}"
            + "if(!txt)txt=document.body.innerText||'';"
            + "txt=txt.replace(/\\r/g,'').replace(/\\t+/g,'  ');"
            + "window.AndroidPrinter.printText(txt);}catch(e){}};"
            + "})();";

    // Tablet UI is injected only inside this APK WebView; public website remains unchanged.
    private static final String TABLET_MODE_JS =
            "(function(){try{document.body.className+=' cilda-apk-tablet';var s=document.getElementById('cilda-apk-tablet-style');if(!s){s=document.createElement('style');s.id='cilda-apk-tablet-style';s.type='text/css';s.appendChild(document.createTextNode(\"body.cilda-apk-tablet{background:#f7f3f8;color:#221622;font-family:Arial,sans-serif}\\nbody.cilda-apk-tablet header{background:#ed008c;color:#fff;border-bottom:0;padding:6px 10px;min-height:64px}\\nbody.cilda-apk-tablet header h1.logo img{height:48px}\\nbody.cilda-apk-tablet header .nav{display:flex;flex-wrap:wrap}\\nbody.cilda-apk-tablet header .tab,body.cilda-apk-tablet header .chip{background:rgba(255,255,255,.14);border:1px solid rgba(255,255,255,.25);color:#fff;border-radius:8px;padding:5px 8px;font-size:12px;margin:2px}\\nbody.cilda-apk-tablet header .tab[aria-current=page]{background:#fff;color:#ed008c}\\nbody.cilda-apk-tablet #stat{color:#fff;font-size:11px}\\nbody.cilda-apk-tablet main{display:flex!important;flex-direction:row!important;align-items:stretch;padding:8px!important;max-width:none!important;margin:0!important;height:calc(100vh - 64px);overflow:hidden}\\nbody.cilda-apk-tablet main>section{display:flex;flex-direction:column;flex:1 1 58%;width:58%;min-width:0;overflow:hidden}\\nbody.cilda-apk-tablet .tools{margin-bottom:5px;flex-wrap:nowrap}\\nbody.cilda-apk-tablet #q{flex:1;min-width:0;padding:8px 10px;border:2px solid #e4d8e8;border-radius:8px;font-size:16px}\\nbody.cilda-apk-tablet #mic{display:none}\\nbody.cilda-apk-tablet #cats{display:flex;flex-wrap:nowrap;overflow-x:auto;padding-bottom:2px;white-space:nowrap}\\nbody.cilda-apk-tablet #cats .chip{padding:8px 11px;margin:3px;flex:none;font-size:14px}\\nbody.cilda-apk-tablet #cats .chip[aria-pressed=true]{background:#ed008c;color:#fff;border-color:#ed008c}\\nbody.cilda-apk-tablet #grid{display:flex!important;flex-wrap:wrap;align-content:flex-start;overflow:auto;padding:2px}\\nbody.cilda-apk-tablet .card{width:30%;min-width:105px;min-height:128px;padding:9px;margin:4px;border-radius:9px;background:#fff;border:1px solid #e5dce8}\\nbody.cilda-apk-tablet .card .pimg{width:100%;max-height:90px;object-fit:contain;aspect-ratio:1;margin:0}\\nbody.cilda-apk-tablet .nm{font-size:15px;line-height:1.25}\\nbody.cilda-apk-tablet .sku{font-size:12px}\\nbody.cilda-apk-tablet .pr{font-size:20px;color:#ed008c;margin-top:auto}\\nbody.cilda-apk-tablet aside#cart{position:static!important;transform:none!important;transition:none!important;flex:0 0 42%;width:42%;max-width:42%;max-height:100%;overflow:auto;align-self:stretch;border:2px solid #f2b3dc;border-radius:12px;padding:8px;background:#fff}\\nbody.cilda-apk-tablet aside h2{font-size:16px;color:#ed008c}\\nbody.cilda-apk-tablet aside .it{padding:6px 0}\\nbody.cilda-apk-tablet aside .qty button{width:42px;height:42px;border-radius:8px;background:#fff;border-color:#ed008c;color:#ed008c;font-size:18px}\\nbody.cilda-apk-tablet aside .tot{font-size:22px;color:#ed008c}\\nbody.cilda-apk-tablet aside .pays{display:flex;flex-wrap:wrap}\\nbody.cilda-apk-tablet aside .pays .chip{width:48%;padding:7px 4px;margin:2px;min-height:36px;font-size:12px}\\nbody.cilda-apk-tablet aside .go{background:#ed008c;border-radius:9px;padding:10px;font-size:16px}\\nbody.cilda-apk-tablet #bar{display:none!important}\\nbody.cilda-apk-tablet #modal{z-index:100}\\nbody.cilda-apk-tablet #modal .box{max-height:88vh;overflow:auto}\n\n\\n@media(max-width:900px){body.cilda-apk-tablet main{display:flex!important;flex-direction:row!important;padding:6px!important;height:calc(100vh - 64px)}body.cilda-apk-tablet main>section{width:58%!important;flex:1 1 58%!important}body.cilda-apk-tablet aside#cart{position:static!important;transform:none!important;width:42%!important;flex:0 0 42%!important;max-width:42%!important;max-height:100%!important}body.cilda-apk-tablet .card{width:32%;min-width:100px}}\\n@media(max-width:620px){body.cilda-apk-tablet .card{width:31%}body.cilda-apk-tablet header .nav .chip,body.cilda-apk-tablet header .tab{padding:4px 6px;font-size:10px}}\"));document.head.appendChild(s);}if(typeof window.go==='function'){window.go('sell');}}catch(e){}})();";

    // Smartphone portrait layout: switch POS into stacked, touch-friendly view.
    private static final String MOBILE_MODE_JS =
            "(function(){try{var s=document.getElementById('cilda-apk-mobile-style');if(!s){s=document.createElement('style');s.id='cilda-apk-mobile-style';"
            + "s.type='text/css';s.appendChild(document.createTextNode('"
            + "@media(max-width:700px) and (orientation:portrait){"
            + "body.cilda-apk-tablet header{padding:4px 6px;min-height:44px}body.cilda-apk-tablet header h1.logo img{height:34px}"
            + "body.cilda-apk-tablet header .nav{display:flex;flex-wrap:nowrap;overflow-x:auto;white-space:nowrap}body.cilda-apk-tablet header .nav>*{flex:none}"
            + "body.cilda-apk-tablet main{flex-direction:column!important;height:calc(100vh - 48px)!important;overflow:auto!important;padding:5px!important}"
            + "body.cilda-apk-tablet main>section{width:100%!important;flex:0 0 auto!important;max-height:56vh;overflow:auto}"
            + "body.cilda-apk-tablet .tools{flex-wrap:wrap}body.cilda-apk-tablet #q{font-size:16px;min-height:42px}"
            + "body.cilda-apk-tablet #cats{max-height:48px}body.cilda-apk-tablet #grid{max-height:40vh;overflow:auto}"
            + "body.cilda-apk-tablet .card{width:47%!important;min-width:0!important;min-height:108px!important;margin:2px!important;padding:5px!important}"
            + "body.cilda-apk-tablet .card .pimg{max-height:68px!important}body.cilda-apk-tablet .nm{font-size:12px!important}body.cilda-apk-tablet .pr{font-size:15px!important}"
            + "body.cilda-apk-tablet aside#cart{width:100%!important;max-width:none!important;flex:0 0 auto!important;max-height:42vh!important;overflow:auto!important;margin-top:6px!important;padding:7px!important}"
            + "body.cilda-apk-tablet aside .pays .chip{width:48%!important;min-height:42px!important}body.cilda-apk-tablet aside .qty button{min-width:38px!important;min-height:38px!important}"
            + "body.cilda-apk-tablet #modal .box{width:96%!important;max-width:96vw!important;max-height:90vh!important;overflow:auto!important}}"
            + "@media(max-width:700px) and (orientation:landscape){body.cilda-apk-tablet main{height:calc(100vh - 52px)!important;padding:4px!important}body.cilda-apk-tablet .card{width:32%!important;min-width:95px!important}body.cilda-apk-tablet aside#cart{max-height:100%!important}}"
            + "'));document.head.appendChild(s);} }catch(e){}})();";

    private ThermalPrinter printer;

    // Segurança das pontes JS (AndroidPrinter/AndroidHttp/AndroidTools):
    // addJavascriptInterface NÃO é escopável por origem (nem no Android novo;
    // a interface entra em toda página/frame carregado no WebView e só sai no
    // próximo carregamento após removeJavascriptInterface). Por isso:
    //  1) navegação do WebView só aceita os documentos confiáveis embutidos
    //     (isTrustedDocumentUrl); link externo abre fora do app, sem pontes;
    //  2) ao sair para página não confiável (redirect, voltar, erro), as
    //     pontes são removidas e trustedPageActive=false bloqueia qualquer
    //     chamada residual da página já carregada;
    //  3) cada método de ponte confere trustedPageActive antes de agir.
    // Começa false: só vira true no onPageStarted de documento confiável.
    private volatile boolean trustedPageActive = false;
    private volatile boolean bridgesInstalled = false;
    private boolean sslErrorPageShown = false;
    private final PrintBridge printBridge = new PrintBridge();
    private final HttpBridge httpBridge = new HttpBridge();
    private final ToolsBridge toolsBridge = new ToolsBridge();

    private void installBridges() {
        if (webView == null || bridgesInstalled) return;
        webView.addJavascriptInterface(printBridge, "AndroidPrinter");
        webView.addJavascriptInterface(httpBridge, "AndroidHttp");
        webView.addJavascriptInterface(toolsBridge, "AndroidTools");
        bridgesInstalled = true;
    }

    private void removeBridges() {
        if (webView == null || !bridgesInstalled) return;
        // removeJavascriptInterface existe desde a API 11 (tablet é API 19).
        webView.removeJavascriptInterface("AndroidPrinter");
        webView.removeJavascriptInterface("AndroidHttp");
        webView.removeJavascriptInterface("AndroidTools");
        bridgesInstalled = false;
    }

    /**
     * Único conteúdo que pode rodar dentro do WebView com as pontes: os
     * documentos embutidos no APK, servidos na origem histórica do PDV
     * (preserva o localStorage). Qualquer outra URL é externa/não confiável.
     */
    private boolean isTrustedDocumentUrl(String url) {
        if (url == null) return false;
        try {
            Uri uri = Uri.parse(url);
            if (!"https".equalsIgnoreCase(uri.getScheme())) return false;
            if (!HOME_HOST.equalsIgnoreCase(uri.getHost())) return false;
            if (uri.getUserInfo() != null) return false;
            int port = uri.getPort();
            if (port != -1 && port != 443) return false;
            String path = uri.getPath();
            return path == null || path.length() == 0 || "/".equals(path)
                    || "/index.html".equals(path)
                    || "/identifica.html".equals(path)
                    || "/leitor.html".equals(path);
        } catch (Exception ignored) {
            return false;
        }
    }

    /** Abre link fora do WebView (navegador/app externo), sem as pontes JS. */
    private void openExternal(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Log.w(TAG, "Sem aplicativo para abrir link externo");
            Toast.makeText(this, "Nenhum aplicativo para abrir este link",
                    Toast.LENGTH_LONG).show();
        }
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private ValueCallback<Uri> uploadMsg;
    private ValueCallback<Uri[]> uploadMsgArray;
    private Uri cameraUri;
    private PermissionRequest pendingWebCameraRequest;

    // Serve a versão tablet atualizada (assets/cilda) na MESMA origem Netlify de sempre:
    // trocar o domínio mudaria o localStorage e os dados locais do tablet sumiriam da tela.
    private WebResourceResponse getBundledResource(String requestUrl) {
        try {
            Uri uri = Uri.parse(requestUrl);
            if (!"https".equalsIgnoreCase(uri.getScheme())) return null;
            if (!HOME_HOST.equalsIgnoreCase(uri.getHost())) return null;
            if (uri.getUserInfo() != null) return null;
            int port = uri.getPort();
            if (port != -1 && port != 443) return null;
            String path = uri.getPath();
            String asset = null;
            String mime = "text/javascript";
            if (path == null || path.length() == 0 || "/".equals(path) || "/index.html".equals(path)) {
                asset = "cilda/index.html";
                mime = "text/html";
            } else if ("/identifica.html".equals(path)) { asset = "cilda/identifica.html"; mime = "text/html"; }
            else if ("/leitor.html".equals(path)) { asset = "cilda/leitor.html"; mime = "text/html"; }
            if (asset == null) return null;
            return new WebResourceResponse(mime, "UTF-8", getAssets().open(asset));
        } catch (IOException e) {
            return null;
        }
    }

    private boolean isHomeDocumentUrl(String url) {
        try {
            Uri uri = Uri.parse(url);
            String path = uri.getPath();
            return "https".equalsIgnoreCase(uri.getScheme())
                    && HOME_HOST.equalsIgnoreCase(uri.getHost()) &&
                    (path == null || path.length() == 0 || "/".equals(path) || "/index.html".equals(path));
        } catch (Exception ignored) {
            return false;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }

        if (Build.VERSION.SDK_INT >= 19
                && (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            WebView.setWebContentsDebuggingEnabled(true);
        }

        webView = new WebView(this);
        printer = new ThermalPrinter(this);
        // Pontes só para a primeira página, que é o documento confiável
        // embutido; navegação posterior passa por shouldOverrideUrlLoading.
        installBridges();
        FrameLayout root = new FrameLayout(this);
        root.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        setContentView(root);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        // A página confiável é servida dos assets na origem HTTPS histórica;
        // nada do PDV precisa ler file:// ou content:// de dentro da página
        // (foto de produto entra pelo seletor de arquivos/câmera do Android).
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        if (Build.VERSION.SDK_INT >= 16) {
            settings.setAllowFileAccessFromFileURLs(false);
            settings.setAllowUniversalAccessFromFileURLs(false);
        }
        settings.setGeolocationEnabled(false);
        settings.setSaveFormData(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setLoadsImagesAutomatically(true);
        settings.setDefaultTextEncodingName("UTF-8");
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        if (Build.VERSION.SDK_INT >= 21) {
            // Página HTTPS não carrega recurso HTTP (sem conteúdo misto).
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        }
        if (Build.VERSION.SDK_INT >= 26) {
            settings.setSafeBrowsingEnabled(true);
        }

        CookieSyncManager.createInstance(this);
        CookieManager.getInstance().setAcceptCookie(true);

        webView.setWebChromeClient(new WebChromeClient() {
            // Autoriza a câmera solicitada pela página HTTPS dentro do WebView.
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                if (Build.VERSION.SDK_INT < 21) {
                    request.deny();
                    return;
                }
                Uri origin = Uri.parse(request.getOrigin().toString());
                if (!trustedPageActive
                        || !"https".equalsIgnoreCase(origin.getScheme())
                        || !HOME_HOST.equalsIgnoreCase(origin.getHost())) {
                    request.deny();
                    return;
                }
                boolean videoRequested = false;
                for (String resource : request.getResources()) {
                    if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)) {
                        videoRequested = true;
                    } else {
                        request.deny();
                        return;
                    }
                }
                if (!videoRequested) {
                    request.deny();
                    return;
                }
                if (Build.VERSION.SDK_INT >= 23
                        && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                    pendingWebCameraRequest = request;
                    requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA_PERMISSION);
                } else {
                    request.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
                }
            }

            @Override
            public void onPermissionRequestCanceled(PermissionRequest request) {
                if (pendingWebCameraRequest == request) pendingWebCameraRequest = null;
            }

            // Android 4.4 e anteriores (métodos ocultos chamados pelo WebView)
            public void openFileChooser(ValueCallback<Uri> callback) {
                openFileChooser(callback, "", null);
            }

            public void openFileChooser(ValueCallback<Uri> callback, String acceptType) {
                openFileChooser(callback, acceptType, null);
            }

            public void openFileChooser(ValueCallback<Uri> callback, String acceptType, String capture) {
                cancelPending();
                uploadMsg = callback;
                launchChooser();
            }

            // Android 5.0+
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                cancelPending();
                uploadMsgArray = callback;
                launchChooser();
                return true;
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, String url) {
                // Sem cleartext nem leitura local de dentro da página, também
                // no Android 4.4 (onde usesCleartextTraffic é ignorado):
                // recurso http://, file:// ou content:// é bloqueado aqui.
                // Imagem de produto precisa ser https:// (ex.: Supabase).
                String scheme = null;
                try {
                    scheme = Uri.parse(url).getScheme();
                } catch (Exception ignored) {
                }
                if ("http".equalsIgnoreCase(scheme)
                        || "file".equalsIgnoreCase(scheme)
                        || "content".equalsIgnoreCase(scheme)) {
                    Log.w(TAG, "Recurso bloqueado por esquema inseguro: " + scheme);
                    return new WebResourceResponse("text/plain", "UTF-8",
                            new ByteArrayInputStream(new byte[0]));
                }
                WebResourceResponse bundled = getBundledResource(url);
                if (bundled != null) return bundled;
                return super.shouldInterceptRequest(view, url);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                if (url == null) return true;
                // Só os documentos embutidos rodam dentro do WebView (com pontes).
                if (isTrustedDocumentUrl(url)) {
                    installBridges();
                    view.loadUrl(url);
                    return true;
                }
                Uri uri = Uri.parse(url);
                String scheme = uri.getScheme() == null ? ""
                        : uri.getScheme().toLowerCase(java.util.Locale.US);
                // http:// do próprio PDV sobe para o documento HTTPS embutido.
                if ("http".equals(scheme) && HOME_HOST.equalsIgnoreCase(uri.getHost())) {
                    String path = uri.getPath();
                    if (path == null || path.length() == 0 || "/".equals(path)
                            || "/index.html".equals(path)
                            || "/identifica.html".equals(path)
                            || "/leitor.html".equals(path)) {
                        installBridges();
                        view.loadUrl("https://" + HOME_HOST
                                + (path == null || path.length() == 0 ? "/" : path)
                                + (uri.getEncodedQuery() == null ? ""
                                        : "?" + uri.getEncodedQuery())
                                + (uri.getEncodedFragment() == null ? ""
                                        : "#" + uri.getEncodedFragment()));
                        return true;
                    }
                }
                // Link HTTPS externo: abre no navegador, fora do WebView e
                // sem as pontes; o PDV continua aberto atrás, intacto.
                if ("https".equals(scheme)) {
                    openExternal(url);
                    return true;
                }
                // Esquemas de ação conhecidos (rawbt: é a impressão RawBT).
                if ("tel".equals(scheme) || "mailto".equals(scheme)
                        || "sms".equals(scheme) || "smsto".equals(scheme)
                        || "geo".equals(scheme) || "rawbt".equals(scheme)) {
                    openExternal(url);
                    return true;
                }
                // http:// externo, intent://, file://, javascript:, data: etc.:
                // bloqueados. intent:// em especial lançaria componentes de
                // outros apps a partir de um link.
                Log.w(TAG, "Navegação bloqueada por esquema: " + scheme);
                Toast.makeText(MainActivity.this,
                        "Link bloqueado por segurança", Toast.LENGTH_LONG).show();
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (!isTrustedDocumentUrl(url)) return;
                if (!bridgesInstalled) {
                    // Chegou ao PDV por redirect/voltar sem passar por
                    // shouldOverrideUrlLoading e as pontes tinham sido
                    // removidas: reinstala e recarrega uma vez para a página
                    // nascer com AndroidHttp/AndroidPrinter/AndroidTools.
                    installBridges();
                    view.reload();
                    return;
                }
                runJs(view, TRACK_JS);
                runJs(view, PRINT_JS);
                // Sem injeção de layout: TABLET_MODE_JS/MOBILE_MODE_JS eram para o DOM do
                // site anterior e quebrariam o PDV atualizado, que já nasce para o tablet.
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                // Redirect do servidor e voltar/avançar NÃO passam por
                // shouldOverrideUrlLoading; é aqui que a confiança é refeita.
                boolean trusted = isTrustedDocumentUrl(url);
                trustedPageActive = trusted;
                if (trusted) {
                    sslErrorPageShown = false;
                } else {
                    removeBridges();
                    Log.w(TAG, "Página não confiável no WebView; pontes removidas");
                }
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                // NUNCA prosseguir com erro de certificado, nem para o host
                // do PDV: era isso que permitia a uma rede maliciosa servir
                // uma página falsa na origem confiável e usar as pontes e o
                // localStorage. O documento do PDV é embutido no APK e nem
                // precisa de rede; erro aqui é bloqueio, com aviso na tela.
                handler.cancel();
                String failingUrl = error == null ? null : error.getUrl();
                String host = null;
                try {
                    host = Uri.parse(failingUrl).getHost();
                } catch (Exception ignored) {
                }
                Log.w(TAG, "Erro SSL bloqueado (código "
                        + (error == null ? -1 : error.getPrimaryError())
                        + ") host=" + host);
                if (!isTrustedDocumentUrl(failingUrl) || sslErrorPageShown) return;
                sslErrorPageShown = true;
                trustedPageActive = false;
                removeBridges();
                final WebView v = view;
                v.post(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(MainActivity.this,
                                "Conexão segura falhou: certificado não confirmado",
                                Toast.LENGTH_LONG).show();
                        String html = "<html><body style='font-family:sans-serif;text-align:center;padding:60px'>"
                                + "<h2>Conexão segura falhou</h2>"
                                + "<p>O certificado do servidor não pôde ser confirmado. "
                                + "Por segurança, a página não foi aberta.</p>"
                                + "<p>Confira a rede Wi-Fi (evite rede desconhecida) e toque abaixo.</p>"
                                + "<p><a href='" + HOME_URL + "' style='font-size:24px'>Tentar novamente</a></p>"
                                + "</body></html>";
                        v.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
                    }
                });
            }

            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                // On Android 4.4 this callback also fires for subresources (fonts/images); do not replace the whole PDV for those.
                if (!isHomeDocumentUrl(failingUrl)) return;
                trustedPageActive = false;
                removeBridges();
                String html = "<html><body style='font-family:sans-serif;text-align:center;padding:60px'>"
                        + "<h2>Sem conexão com o PDV</h2>"
                        + "<p>" + escapeHtml(description) + "</p>"
                        + "<p>Verifique o Wi-Fi e toque abaixo.</p>"
                        + "<p><a href='" + HOME_URL + "' style='font-size:24px'>Tentar novamente</a></p>"
                        + "</body></html>";
                view.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
            }
        });
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);

        if (savedInstanceState != null) webView.restoreState(savedInstanceState);
        else webView.loadUrl(HOME_URL);
    }

    private void startCameraScanner() {
        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA_PERMISSION);
            return;
        }
        try {
            IntentIntegrator integrator = new IntentIntegrator(MainActivity.this);
            integrator.setDesiredBarcodeFormats(IntentIntegrator.ONE_D_CODE_TYPES);
            integrator.setPrompt("Aponte a câmera para o código de barras");
            integrator.setCameraId(0);
            integrator.setBeepEnabled(false);
            integrator.setBarcodeImageEnabled(false);
            integrator.setOrientationLocked(false);
            integrator.initiateScan();
        } catch (Exception e) {
            Toast.makeText(MainActivity.this, "Não foi possível abrir o leitor da câmera: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_CAMERA_PERMISSION) {
            boolean granted = grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            boolean webRequest = pendingWebCameraRequest != null;
            if (webRequest) {
                PermissionRequest request = pendingWebCameraRequest;
                pendingWebCameraRequest = null;
                if (granted && Build.VERSION.SDK_INT >= 21) {
                    request.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
                } else {
                    request.deny();
                }
            } else if (granted) {
                startCameraScanner();
            } else {
                Toast.makeText(this, "Permita o acesso à câmera para ler códigos de barras.", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void cancelPending() {
        if (uploadMsg != null) {
            uploadMsg.onReceiveValue(null);
            uploadMsg = null;
        }
        if (uploadMsgArray != null) {
            uploadMsgArray.onReceiveValue(null);
            uploadMsgArray = null;
        }
    }

    /** Abre um seletor com "Câmera" + arquivos/galeria. */
    private void launchChooser() {
        Intent contentIntent = new Intent(Intent.ACTION_GET_CONTENT);
        contentIntent.addCategory(Intent.CATEGORY_OPENABLE);
        contentIntent.setType("*/*");

        Intent chooser = Intent.createChooser(contentIntent, "Escolher arquivo ou foto");

        cameraUri = null;
        try {
            File dir = getExternalCacheDir();
            if (dir != null) {
                File photo = File.createTempFile("pdv_", ".jpg", dir);
                cameraUri = Uri.fromFile(photo);
                Intent cameraIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                cameraIntent.putExtra(MediaStore.EXTRA_OUTPUT, cameraUri);
                chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{cameraIntent});
            }
        } catch (Exception e) {
            cameraUri = null;
        }

        try {
            startActivityForResult(chooser, REQ_FILE);
        } catch (Exception e) {
            cancelPending();
            Toast.makeText(this, "Não foi possível abrir câmera/arquivos", Toast.LENGTH_LONG).show();
        }
    }

    private void fillBarcode(String code) {
        if (!trustedPageActive) return;
        runJs(webView, TRACK_JS);
        runJs(webView, "window.__fillBarcode(" + JSONObject.quote(code) + ");");
    }

    /** evaluateJavascript só existe da API 19; abaixo disso, javascript: URL. */
    private static void runJs(WebView view, String js) {
        if (view == null) return;
        if (Build.VERSION.SDK_INT >= 19) view.evaluateJavascript(js, null);
        else view.loadUrl("javascript:" + js);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == IntentIntegrator.REQUEST_CODE) {
            IntentResult scanResult = IntentIntegrator.parseActivityResult(requestCode, resultCode, data);
            if (scanResult != null && scanResult.getContents() != null) {
                String code = scanResult.getContents();
                Toast.makeText(this, "Código: " + code, Toast.LENGTH_SHORT).show();
                fillBarcode(code);
            }
            return;
        }
        if (requestCode == REQ_SCAN) {
            if (resultCode == RESULT_OK && data != null) {
                String code = data.getStringExtra(ScannerActivity.EXTRA_CODE);
                if (code != null && code.length() > 0) {
                    Toast.makeText(this, "Código: " + code, Toast.LENGTH_SHORT).show();
                    fillBarcode(code);
                }
            }
            return;
        }
        if (requestCode != REQ_FILE) {
            super.onActivityResult(requestCode, resultCode, data);
            return;
        }

        Uri result = null;
        if (resultCode == RESULT_OK) {
            if (data != null && data.getData() != null) {
                result = data.getData();
            } else if (cameraUri != null) {
                File f = new File(cameraUri.getPath());
                if (f.exists() && f.length() > 0) result = cameraUri;
            }
        }

        if (uploadMsg != null) {
            uploadMsg.onReceiveValue(result);
            uploadMsg = null;
        }
        if (uploadMsgArray != null) {
            uploadMsgArray.onReceiveValue(result != null ? new Uri[]{result} : null);
            uploadMsgArray = null;
        }
    }


    /**
     * Ponte HTTP nativa para o Supabase.
     *
     * O WebView do Android 4.4 não habilita TLS 1.2 por padrão e não fecha
     * HTTPS com o Supabase (login/sync falhavam como "sem conexão", mesmo com
     * e-mail e senha certos). Aqui a requisição sai pelo Java, com TLS 1.2
     * forçado, e o resultado volta ao JS em window.__androidHttpCb(id, status, texto).
     * Status 0 = falha de rede/TLS. Só aceita https para o host do Supabase do PDV,
     * nos caminhos /auth/v1/ e /rest/v1/ que o PDV usa, e só a partir do
     * documento confiável embutido (trustedPageActive).
     */
    private class HttpBridge {
        @JavascriptInterface
        public void request(final String id, final String method, final String url,
                            final String headersJson, final String body) {
            if (id == null || !id.matches("[A-Za-z0-9_-]{1,32}")) return;
            if (!trustedPageActive) {
                Log.w(TAG, "AndroidHttp recusado: página não confiável");
                httpCallback(id, 0, "origem não reconhecida");
                return;
            }
            if (body != null && body.length() > 32 * 1024 * 1024) {
                httpCallback(id, 0, "corpo grande demais");
                return;
            }
            Thread t = new Thread(new Runnable() {
                @Override
                public void run() {
                    int status = 0;
                    String text = "";
                    HttpURLConnection conn = null;
                    try {
                        URL u = new URL(url);
                        String path = u.getPath() == null ? "" : u.getPath();
                        if (!"https".equalsIgnoreCase(u.getProtocol())
                                || !SUPABASE_HOST.equalsIgnoreCase(u.getHost())
                                || u.getUserInfo() != null
                                || (u.getPort() != -1 && u.getPort() != 443)
                                || !(path.startsWith("/auth/v1/")
                                        || path.startsWith("/rest/v1/"))) {
                            throw new IOException("destino não permitido");
                        }
                        String m = method == null ? "GET" : method.toUpperCase();
                        if (!("GET".equals(m) || "POST".equals(m) || "PATCH".equals(m)
                                || "PUT".equals(m) || "DELETE".equals(m))) {
                            throw new IOException("método não permitido");
                        }
                        conn = (HttpURLConnection) u.openConnection();
                        if (conn instanceof HttpsURLConnection) {
                            ((HttpsURLConnection) conn).setSSLSocketFactory(tls12Factory());
                        }
                        conn.setConnectTimeout(15000);
                        conn.setReadTimeout(15000);
                        conn.setInstanceFollowRedirects(false);
                        boolean methodOverride = setRequestMethodCompat(conn, m);
                        if (headersJson != null && headersJson.length() > 0) {
                            JSONObject headers = new JSONObject(headersJson);
                            Iterator<String> keys = headers.keys();
                            while (keys.hasNext()) {
                                String k = keys.next();
                                // Só os cabeçalhos que o PDV usa; nada de ponte genérica.
                                if ("apikey".equalsIgnoreCase(k)
                                        || "Authorization".equalsIgnoreCase(k)
                                        || "Content-Type".equalsIgnoreCase(k)
                                        || "Prefer".equalsIgnoreCase(k)) {
                                    String value = headers.optString(k, "");
                                    if (value.length() <= 8192) {
                                        conn.setRequestProperty(k, value);
                                    }
                                }
                            }
                        }
                        if (methodOverride) {
                            // Fallback só se a reflexão do PATCH falhar (ver abaixo).
                            conn.setRequestProperty("X-HTTP-Method-Override", "PATCH");
                        }
                        if (body != null && body.length() > 0 && !"GET".equals(m)) {
                            byte[] data = body.getBytes("UTF-8");
                            conn.setDoOutput(true);
                            conn.setFixedLengthStreamingMode(data.length);
                            OutputStream out = conn.getOutputStream();
                            out.write(data);
                            out.flush();
                            out.close();
                        }
                        status = conn.getResponseCode();
                        InputStream in = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
                        text = readAll(in);
                    } catch (Exception e) {
                        status = 0;
                        // Diagnóstico visível na tela (sem dados sensíveis):
                        // classe + mensagem da falha de rede/TLS.
                        String detail = e.getClass().getSimpleName();
                        if (e.getMessage() != null && e.getMessage().length() > 0) {
                            detail += ": " + e.getMessage();
                        }
                        text = detail.replace('\n', ' ').replace('\r', ' ');
                        if (text.length() > 300) text = text.substring(0, 300);
                    } finally {
                        if (conn != null) conn.disconnect();
                    }
                    httpCallback(id, status, text);
                }
            }, "cilda-http");
            t.setDaemon(true);
            t.start();
        }

        /**
         * Define o método HTTP contornando a validação do Android antigo.
         *
         * O HttpURLConnection do Android 4.4 rejeita PATCH em
         * setRequestMethod (ProtocolException: Unknown method 'PATCH'),
         * e o PDV usa PATCH para salvar no Supabase (snapshot/Identifica).
         * Workaround clássico: gravar "PATCH" direto no campo method da
         * classe pai via reflexão, antes de conectar — corpo e headers
         * seguem normais. Se a reflexão falhar, cai para POST e o chamador
         * manda X-HTTP-Method-Override: PATCH.
         *
         * @return true se precisou do fallback POST + override.
         */
        private boolean setRequestMethodCompat(HttpURLConnection conn, String m)
                throws IOException {
            try {
                conn.setRequestMethod(m);
                return false;
            } catch (IOException e) {
                if (!"PATCH".equals(m)) throw e;
            }
            Class<?> cls = conn.getClass();
            while (cls != null) {
                try {
                    java.lang.reflect.Field f = cls.getDeclaredField("method");
                    f.setAccessible(true);
                    f.set(conn, "PATCH");
                    return false;
                } catch (NoSuchFieldException e) {
                    cls = cls.getSuperclass();
                } catch (Exception e) {
                    break;
                }
            }
            conn.setRequestMethod("POST");
            return true;
        }

        private String readAll(InputStream in) throws IOException {
            if (in == null) return "";
            try {
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                int n;
                while ((n = in.read(chunk)) != -1) {
                    buf.write(chunk, 0, n);
                    if (buf.size() > 32 * 1024 * 1024) throw new IOException("resposta grande demais");
                }
                return new String(buf.toByteArray(), "UTF-8");
            } finally {
                in.close();
            }
        }
    }

    private void httpCallback(final String id, final int status, final String text) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                // Não injeta JS (nem a resposta do Supabase) em página que
                // deixou de ser o documento confiável.
                if (webView == null || !trustedPageActive) return;
                String js = "window.__androidHttpCb&&window.__androidHttpCb("
                        + jsQuote(id) + "," + status + "," + jsQuote(text == null ? "" : text) + ");";
                if (Build.VERSION.SDK_INT >= 19) {
                    webView.evaluateJavascript(js, null);
                } else {
                    webView.loadUrl("javascript:" + js);
                }
            }
        });
    }

    private static String jsQuote(String value) {
        // JSONObject.quote escapa aspas/barras/quebras; U+2028/U+2029 quebram
        // literais de string no WebView antigo, então escapamos também.
        return JSONObject.quote(value).replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
    }

    private static SSLSocketFactory tls12FactoryCache;

    private synchronized SSLSocketFactory tls12Factory()
            throws NoSuchAlgorithmException, KeyManagementException {
        if (tls12FactoryCache == null) {
            // Conscrypt embutido (BoringSSL moderno): o provider TLS do Android
            // 4.4 é recusado pelo Supabase mesmo forçando TLS 1.2
            // ("SSL23_GET_SERVER_HELLO:unsupported protocol" no tablet).
            // Só este SSLContext usa o Conscrypt; o resto do app não muda.
            // Se a biblioteca nativa não carregar, cai para o provider do sistema.
            SSLContext ctx = null;
            try {
                if (Conscrypt.isAvailable()) {
                    Provider provider = Conscrypt.newProvider();
                    ctx = SSLContext.getInstance("TLS", provider);
                }
            } catch (Throwable ignored) {
                ctx = null;
            }
            if (ctx == null) {
                ctx = SSLContext.getInstance("TLSv1.2");
            }
            ctx.init(null, new TrustManager[]{combinedTrustManager()}, null);
            tls12FactoryCache = new Tls12SocketFactory(ctx.getSocketFactory());
        }
        return tls12FactoryCache;
    }

    /**
     * Raízes modernas embutidas (assets/certs): o Android 4.4 não confia na
     * ISRG Root X1 (Let's Encrypt) nem nas raízes GTS, que são as CAs que a
     * Cloudflare/Supabase usam hoje — sem isto, mesmo com TLS 1.2 a validação
     * do certificado falharia no tablet. A validação continua completa
     * (cadeia + nome do host pelo HttpsURLConnection); só somamos âncoras.
     */
    private X509TrustManager combinedTrustManager() {
        X509TrustManager system = null;
        X509TrustManager embedded = null;
        try {
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(
                    TrustManagerFactory.getDefaultAlgorithm());
            tmf.init((KeyStore) null);
            system = firstX509(tmf);
        } catch (Exception ignored) {
        }
        try {
            String[] files = {"certs/isrg_root_x1.pem", "certs/isrg_root_x2.pem",
                    "certs/gts_root_r1.pem", "certs/gts_root_r3.pem", "certs/gts_root_r4.pem"};
            KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
            ks.load(null, null);
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            for (int i = 0; i < files.length; i++) {
                InputStream in = getAssets().open(files[i]);
                try {
                    ks.setCertificateEntry("root" + i, cf.generateCertificate(in));
                } finally {
                    in.close();
                }
            }
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(
                    TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(ks);
            embedded = firstX509(tmf);
        } catch (Exception ignored) {
        }
        final X509TrustManager sys = system;
        final X509TrustManager emb = embedded;
        return new X509TrustManager() {
            @Override
            public void checkClientTrusted(X509Certificate[] chain, String authType)
                    throws CertificateException {
                if (sys != null) sys.checkClientTrusted(chain, authType);
                else if (emb != null) emb.checkClientTrusted(chain, authType);
                else throw new CertificateException("sem âncoras de confiança");
            }

            @Override
            public void checkServerTrusted(X509Certificate[] chain, String authType)
                    throws CertificateException {
                CertificateException failure = null;
                if (sys != null) {
                    try {
                        sys.checkServerTrusted(chain, authType);
                        return;
                    } catch (CertificateException e) {
                        failure = e;
                    }
                }
                if (emb != null) {
                    emb.checkServerTrusted(chain, authType);
                    return;
                }
                throw failure != null ? failure
                        : new CertificateException("sem âncoras de confiança");
            }

            @Override
            public X509Certificate[] getAcceptedIssuers() {
                List<X509Certificate> all = new ArrayList<X509Certificate>();
                if (sys != null) {
                    for (X509Certificate c : sys.getAcceptedIssuers()) all.add(c);
                }
                if (emb != null) {
                    for (X509Certificate c : emb.getAcceptedIssuers()) all.add(c);
                }
                return all.toArray(new X509Certificate[all.size()]);
            }
        };
    }

    private static X509TrustManager firstX509(TrustManagerFactory tmf) {
        for (TrustManager tm : tmf.getTrustManagers()) {
            if (tm instanceof X509TrustManager) return (X509TrustManager) tm;
        }
        return null;
    }

    /** Força TLS 1.2 (e 1.1) em todo socket: no Android 4.4 o TLS 1.2 existe, mas vem desligado. */
    private static class Tls12SocketFactory extends SSLSocketFactory {
        private final SSLSocketFactory delegate;

        Tls12SocketFactory(SSLSocketFactory delegate) {
            this.delegate = delegate;
        }

        private Socket enableTls(Socket socket) {
            return enableTls(socket, null);
        }

        private Socket enableTls(Socket socket, String host) {
            if (socket instanceof SSLSocket) {
                SSLSocket ssl = (SSLSocket) socket;
                // SNI: com factory customizada, o HttpsURLConnection do Android
                // 4.4 não manda o nome do host no handshake e o Supabase/
                // Cloudflare derruba a conexão. setHostname é método do
                // SSLSocket do Android (não existe no Java padrão): reflexão,
                // antes do handshake, sem quebrar se não existir.
                if (host != null && host.length() > 0) {
                    try {
                        java.lang.reflect.Method setHostname = ssl.getClass()
                                .getMethod("setHostname", String.class);
                        setHostname.invoke(ssl, host);
                    } catch (Exception ignored) {
                    }
                }
                List<String> wanted = new ArrayList<String>();
                for (String p : ssl.getSupportedProtocols()) {
                    // Conscrypt oferece TLS 1.3; provider antigo, só até 1.2.
                    if ("TLSv1.3".equals(p) || "TLSv1.2".equals(p)
                            || "TLSv1.1".equals(p)) wanted.add(p);
                }
                if (!wanted.isEmpty()) {
                    ssl.setEnabledProtocols(wanted.toArray(new String[wanted.size()]));
                }
            }
            return socket;
        }

        @Override
        public String[] getDefaultCipherSuites() {
            return delegate.getDefaultCipherSuites();
        }

        @Override
        public String[] getSupportedCipherSuites() {
            return delegate.getSupportedCipherSuites();
        }

        @Override
        public Socket createSocket(Socket s, String host, int port, boolean autoClose)
                throws IOException {
            return enableTls(delegate.createSocket(s, host, port, autoClose), host);
        }

        @Override
        public Socket createSocket(String host, int port) throws IOException {
            return enableTls(delegate.createSocket(host, port), host);
        }

        @Override
        public Socket createSocket(String host, int port, InetAddress localHost, int localPort)
                throws IOException {
            return enableTls(delegate.createSocket(host, port, localHost, localPort), host);
        }

        @Override
        public Socket createSocket(InetAddress host, int port) throws IOException {
            return enableTls(delegate.createSocket(host, port),
                    host == null ? null : host.getHostName());
        }

        @Override
        public Socket createSocket(InetAddress address, int port,
                                   InetAddress localAddress, int localPort) throws IOException {
            return enableTls(delegate.createSocket(address, port, localAddress, localPort),
                    address == null ? null : address.getHostName());
        }
    }

    /** Aba Ferramentas do PDV: mesmas ações dos antigos botões sobrepostos.
     *  Só a partir do documento confiável; confere de novo na thread da UI. */
    private class ToolsBridge {
        @JavascriptInterface
        public void print() {
            if (!trustedPageActive) return;
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (trustedPageActive) printer.choose(null);
                }
            });
        }

        @JavascriptInterface
        public void scan() {
            if (!trustedPageActive) return;
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (trustedPageActive) {
                        startActivityForResult(new Intent(MainActivity.this, ScannerActivity.class), REQ_SCAN);
                    }
                }
            });
        }

        @JavascriptInterface
        public void camera() {
            if (!trustedPageActive) return;
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (trustedPageActive) startCameraScanner();
                }
            });
        }

        @JavascriptInterface
        public void identify() {
            if (!trustedPageActive) return;
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (!trustedPageActive) return;
                    installBridges();
                    webView.loadUrl(HOME_URL + "identifica.html");
                }
            });
        }
    }

    /** Funções chamáveis pelo PDV: AndroidPrinter.printText(texto) e AndroidPrinter.selectPrinter() */
    private class PrintBridge {
        @JavascriptInterface
        public void printText(String text) {
            if (!trustedPageActive || text == null || text.length() == 0) return;
            // Recibo real tem poucos KB; teto generoso só barra abuso/loop.
            if (text.length() > 262144) {
                Log.w(TAG, "AndroidPrinter recusado: texto grande demais");
                return;
            }
            printer.print(text);
        }

        @JavascriptInterface
        public void selectPrinter() {
            if (!trustedPageActive) return;
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (trustedPageActive) printer.choose(null);
                }
            });
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
    }

    @Override
    protected void onPause() {
        // Android 4.4: sem sync, cookies/sessão podem se perder se o app for morto.
        try { CookieSyncManager.getInstance().sync(); } catch (Exception ignored) { }
        if (webView != null) webView.onPause();
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else Toast.makeText(this, "Use o menu do PDV para navegar", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (webView != null) webView.saveState(outState);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
        }
        super.onDestroy();
    }
}
