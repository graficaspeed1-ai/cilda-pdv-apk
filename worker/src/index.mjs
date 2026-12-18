import { neon } from '@neondatabase/serverless';

const STORE_ID = '00000000-0000-4000-8000-000000000001';
const SESSION_DAYS = 30;
const ITERATIONS = 310000;
const enc = new TextEncoder();

function b64url(bytes) {
  let s=''; for (const b of bytes) s+=String.fromCharCode(b);
  return btoa(s).replace(/=/g,'').replace(/\+/g,'-').replace(/\//g,'_');
}
function fromB64url(s) {
  s=s.replace(/-/g,'+').replace(/_/g,'/');
  while(s.length%4)s+='=';
  const raw=atob(s);return Uint8Array.from(raw,c=>c.charCodeAt(0));
}
function hex(bytes){return [...bytes].map(x=>x.toString(16).padStart(2,'0')).join('')}
async function sha256(s){return hex(new Uint8Array(await crypto.subtle.digest('SHA-256',enc.encode(s))))}
async function passwordHash(password){
  const salt=crypto.getRandomValues(new Uint8Array(16));
  const key=await crypto.subtle.importKey('raw',enc.encode(password),'PBKDF2',false,['deriveBits']);
  const bits=await crypto.subtle.deriveBits({name:'PBKDF2',salt,iterations:ITERATIONS,hash:'SHA-256'},key,256);
  return `pbkdf2$${ITERATIONS}$${b64url(salt)}$${b64url(new Uint8Array(bits))}`;
}
async function verifyPassword(password,stored){
  try{
    const [scheme,iterations,saltText,hashText]=stored.split('$');if(scheme!=='pbkdf2')return false;
    const key=await crypto.subtle.importKey('raw',enc.encode(password),'PBKDF2',false,['deriveBits']);
    const bits=new Uint8Array(await crypto.subtle.deriveBits({name:'PBKDF2',salt:fromB64url(saltText),iterations:Number(iterations),hash:'SHA-256'},key,256));
    const a=b64url(bits),b=hashText;if(a.length!==b.length)return false;
    let diff=0;for(let i=0;i<a.length;i++)diff|=a.charCodeAt(i)^b.charCodeAt(i);return diff===0;
  }catch{return false}
}
function json(data,status=200,headers={}){return new Response(JSON.stringify(data),{status,headers:{'Content-Type':'application/json; charset=utf-8','Cache-Control':'no-store',...headers}})}
function cors(req,env){
  const origin=req.headers.get('Origin');
  const allowed=(env.ALLOWED_ORIGINS||'').split(',').map(x=>x.trim()).filter(Boolean);
  const headers={'Vary':'Origin','Access-Control-Allow-Headers':'Authorization, Content-Type','Access-Control-Allow-Methods':'GET, POST, PUT, OPTIONS','Access-Control-Max-Age':'86400'};
  if(origin&&allowed.includes(origin))headers['Access-Control-Allow-Origin']=origin;
  return headers;
}
async function body(req){
  const len=Number(req.headers.get('Content-Length')||0);if(len>5000000)throw new Error('Conteúdo muito grande.');
  return await req.json();
}
async function issueSession(sql,user){
  const token=b64url(crypto.getRandomValues(new Uint8Array(32)));
  const tokenHash=await sha256(token);
  const expiresAt=new Date(Date.now()+SESSION_DAYS*86400000).toISOString();
  await sql`INSERT INTO public.app_sessions (user_id,token_hash,expires_at) VALUES (${user.id},${tokenHash},${expiresAt})`;
  return {token,expiresAt,user:{id:user.id,email:user.email,displayName:user.display_name,storeId:user.store_id}};
}
async function authUser(req,sql){
  const h=req.headers.get('Authorization')||'';const token=h.startsWith('Bearer ')?h.slice(7):'';if(!token)return null;
  const hash=await sha256(token);
  const rows=await sql`SELECT u.id,u.store_id,u.email,u.display_name FROM public.app_sessions s JOIN public.app_users u ON u.id=s.user_id WHERE s.token_hash=${hash} AND s.expires_at>now() AND u.active=true LIMIT 1`;
  return rows[0]||null;
}
export default {
  async fetch(req,env){
    const corsHeaders=cors(req,env);
    if(req.method==='OPTIONS')return new Response(null,{status:204,headers:corsHeaders});
    const url=new URL(req.url),path=url.pathname;
    if(req.method==='GET'&&path==='/health'){
      try{const sql=neon(env.DATABASE_URL);await sql`SELECT 1`;return json({ok:true,service:'cilda-biju-api',database:'connected'},200,corsHeaders)}catch{return json({ok:false,error:'Banco indisponível'},503,corsHeaders)}
    }
    if(!corsHeaders['Access-Control-Allow-Origin']&&req.headers.get('Origin'))return json({error:'Origem não autorizada.'},403,corsHeaders);
    if(!env.DATABASE_URL)return json({error:'DATABASE_URL não configurada no Worker.'},503,corsHeaders);
    const sql=neon(env.DATABASE_URL);
    try{
      if(req.method==='GET'&&path==='/api/setup/status'){
        const rows=await sql`SELECT count(*)::int AS count FROM public.app_users WHERE store_id=${STORE_ID}`;
        return json({available:Number(rows[0].count)===0},200,corsHeaders);
      }
      if(req.method==='POST'&&path==='/api/setup/register'){
        const b=await body(req),email=String(b.email||'').trim().toLowerCase(),password=String(b.password||''),displayName=String(b.displayName||'Administrador').trim().slice(0,80)||'Administrador';
        if(!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)||password.length<10||password.length>200)return json({error:'Informe um e-mail válido e senha com pelo menos 10 caracteres.'},400,corsHeaders);
        const hash=await passwordHash(password);let rows;
        try{rows=await sql`INSERT INTO public.app_users (store_id,email,password_hash,display_name,role) SELECT ${STORE_ID},${email},${hash},${displayName},'admin' WHERE NOT EXISTS (SELECT 1 FROM public.app_users WHERE store_id=${STORE_ID}) RETURNING id,store_id,email,display_name`}
        catch(e){return json({error:'A primeira conta já foi criada ou o e-mail já está em uso.'},409,corsHeaders)}
        if(!rows.length)return json({error:'A primeira conta já foi criada. Entre com o e-mail e a senha cadastrados.'},409,corsHeaders);
        return json({session:await issueSession(sql,rows[0])},201,corsHeaders);
      }
      if(req.method==='POST'&&path==='/api/auth/login'){
        const b=await body(req),email=String(b.email||'').trim().toLowerCase(),password=String(b.password||'');
        const rows=await sql`SELECT id,store_id,email,display_name,password_hash,active FROM public.app_users WHERE lower(email)=${email} LIMIT 1`;
        const u=rows[0];if(!u||!u.active||!(await verifyPassword(password,u.password_hash)))return json({error:'E-mail ou senha incorretos.'},401,corsHeaders);
        return json({session:await issueSession(sql,u)},200,corsHeaders);
      }
      if(req.method==='POST'&&path==='/api/auth/logout'){
        const h=req.headers.get('Authorization')||'',token=h.startsWith('Bearer ')?h.slice(7):'';if(token)await sql`DELETE FROM public.app_sessions WHERE token_hash=${await sha256(token)}`;
        return json({ok:true},200,corsHeaders);
      }
      const user=await authUser(req,sql);if(!user)return json({error:'Sessão inválida ou expirada.'},401,corsHeaders);
      if(req.method==='GET'&&path==='/api/state'){
        const rows=await sql`SELECT data,rev FROM public.pdv_snapshots WHERE store_id=${user.store_id} LIMIT 1`;
        return json(rows[0]||{data:{},rev:1},200,corsHeaders);
      }
      if(req.method==='PUT'&&path==='/api/state'){
        const b=await body(req),expected=Number(b.rev);
        if(!Number.isInteger(expected)||expected<1||!b.data||typeof b.data!=='object'||Array.isArray(b.data))return json({error:'Dados inválidos.'},400,corsHeaders);
        const data=JSON.stringify(b.data);if(data.length>4500000)return json({error:'Os dados ultrapassam o limite permitido.'},413,corsHeaders);
        const rows=await sql`UPDATE public.pdv_snapshots SET data=${data}::jsonb,rev=rev+1,updated_at=now() WHERE store_id=${user.store_id} AND rev=${expected} RETURNING rev`;
        if(!rows.length)return json({error:'Os dados foram alterados em outro acesso. Sincronize e tente novamente.'},409,corsHeaders);
        return json({ok:true,rev:rows[0].rev},200,corsHeaders);
      }
      return json({error:'Rota não encontrada.'},404,corsHeaders);
    }catch(e){
      console.error('CILDA API request failed', {path, method:req.method, errorName:e?.name || 'Error', errorCode:e?.code || null});
      return json({error:'Falha ao processar a solicitação.'},500,corsHeaders);
    }
  }
};
