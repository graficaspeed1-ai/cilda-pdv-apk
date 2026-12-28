/* Login inicial igual web + autosync seguro. node tools/login-autosync-test.js */
const fs=require('fs'),path=require('path'),vm=require('vm'),crypto=require('crypto');
const base=path.join(__dirname,'..');
const html=fs.readFileSync(path.join(base,'index.html'),'utf8');
let n=0;const ok=(c,m)=>{n++;if(!c)throw new Error(m)};
// PIN inicial: hash confere com o pinInicial da web antiga (valor nao impresso)
const web=fs.readFileSync(path.join(base,'../cilda-pdv-web-antiga/app.js'),'utf8');
const pinWeb=web.match(/pinInicial='([^']+)'/)[1];
const hash=html.match(/PIN_HASH_INICIAL='([^']+)'/)[1].split('$');
ok(hash.length===3&&hash[0]==='s2','hash PIN formato');
ok(crypto.createHash('sha256').update(hash[1]+':'+pinWeb).digest('hex')===hash[2],'PIN inicial difere da web');
ok(html.indexOf("pinInicial")<0,'pin inicial em texto no tablet');
// sha256Hex ES5 do tablet confere
const shaSrc=html.slice(html.indexOf('function sha256Hex'),html.indexOf('var PIN_HASH_INICIAL'));
const sbx={};vm.runInNewContext(shaSrc+';this.sha256Hex=sha256Hex;',sbx);
['abc','','çãõé'].forEach(t=>ok(sbx.sha256Hex(t)===crypto.createHash('sha256').update(t,'utf8').digest('hex'),'sha256 '+t));
// fluxo gate/autosync
['id="g_pin"','id="g_acct"','function gateLogin','sess.refresh_token','function autoSync','function startAutoSync','function scheduleAutoSync','cfg.syncRev','cfg.syncHash','markSynced','data-a="setpin"','pinLock'].forEach(k=>ok(html.indexOf(k)>=0,'ausente '+k));
ok(html.indexOf('Manual e com confirmação: nada é enviado')<0,'texto manual antigo');
// autosync nao sobrescreve divergencia: guardas presentes
ok(/localHash==baseHash&&snap\.rev>baseRev/.test(html),'pull auto sem guarda de base');
ok(/snap\.rev==baseRev&&localHash!=baseHash/.test(html),'push auto sem guarda de base');
ok(html.indexOf('formato do PDV web')>=0,'formato web sem protecao');
// Fase 2: indicador no cabecalho deriva do mesmo texto da aba Conta (sbStatus)
const syncSrc=html.slice(html.indexOf('var syncText'),html.indexOf('function sbStatus'));
const s3={esc:s=>String(s).replace(/"/g,'&quot;'),$ :()=>null};
vm.runInNewContext(syncSrc+';this.syncKindFromText=syncKindFromText;this.syncLabel=syncLabel;this.syncIndHtml=syncIndHtml;',s3);
[['Sincronizado (revisão 3).','sincronizado','Sincronizado'],
 ['Sincronização pendente…','pendente','Pendente'],
 ['Sincronizando…','pendente','Pendente'],
 ['Sem conexão para sincronizar agora. Os dados ficam neste aparelho.','offline','Sem conexão'],
 ['Há dados diferentes neste aparelho e na nuvem (revisão 4).','conferir','Conferir'],
 ['Envio pausado: aparelho sem produtos/vendas. Nada foi enviado nem apagado.','conferir','Conferir'],
 ['Sincronização automática pausada: a nuvem foi alterada em outro aparelho.','conferir','Conferir']
].forEach(([t,k,l])=>{ok(s3.syncKindFromText(t)===k,'indicador kind: '+t);ok(s3.syncLabel(k)===l,'indicador label: '+k)});
ok(s3.syncIndHtml().indexOf('data-a="syncind"')>=0&&s3.syncIndHtml().indexOf('syncdot')>=0,'indicador sem botao/ponto');
ok(html.indexOf('syncIndHtml()')>=0&&html.indexOf("a=='syncind')setView('ac')")>=0,'indicador nao abre aba Conta');
ok(html.indexOf("esc(syncText||(sb.token?")>=0,'aba Conta nao reaproveita syncText');
// Fase 2: eventos retomam na hora, sem duplicada simultanea
ok(html.indexOf("window.addEventListener('online'")>=0,'sem evento online');
ok(html.indexOf("addEventListener('visibilitychange'")>=0,'sem evento visibilitychange');
ok(html.indexOf('if(autoBusy){autoAgain=true;return}')>=0,'autoSync duplicada sem protecao');
// Fase 2: guarda de vazio no autoPush (dados ficticios, xhr espiado)
const pushSrc=html.slice(html.indexOf('function autoPush'),html.indexOf('function autoSync'));
function pushSandbox(P,S){
 const calls={xhr:0,finish:0,status:'',synced:null};
 const box={P,S,sb:{store:'loja-teste',email:'teste@exemplo'},
  backupObj:()=>({v:1,p:P,s:S,c:null,h:[],fees:[],users:[],cfg:{}}),
  localStorage:{setItem:()=>{}},
  autoFinish:()=>{calls.finish++},
  sbStatus:t=>{calls.status=t},
  markSynced:r=>{calls.synced=r},
  xhr:(m,path,body,cb)=>{calls.xhr++;cb(null,[{rev:6}])}};
 vm.runInNewContext(pushSrc+';this.autoPush=autoPush;',box);
 return {box,calls};
}
let g=pushSandbox([],[]);g.box.autoPush({rev:5});
ok(g.calls.xhr===0,'guarda vazio: enviou mesmo sem produtos/vendas');
ok(g.calls.status.indexOf('Envio pausado: aparelho sem produtos/vendas')===0,'guarda vazio: aviso ausente');
ok(g.calls.finish===1,'guarda vazio: nao liberou autoBusy');
g=pushSandbox([{c:'TST001',n:'Produto ficticio',p:1}],[]);g.box.autoPush({rev:5});
ok(g.calls.xhr===1&&g.calls.synced===6,'autoPush com produto deveria enviar e marcar revisao 6');
g=pushSandbox([], [{n:1,tt:10,it:[]}]);g.box.autoPush({rev:5});
ok(g.calls.xhr===1&&g.calls.synced===6,'autoPush so com venda deveria enviar');
console.log('Login/autosync: '+n+' checks passed.');
