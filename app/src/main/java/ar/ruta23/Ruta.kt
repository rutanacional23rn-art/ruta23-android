package ar.ruta23

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.*
import org.json.JSONArray
import kotlin.coroutines.resume

data class Tramo(val nombre: String, val estado: String, val calzada: String,
                 val km: String, val obs: String, val actualizado: String)

private const val URL = "https://www.argentina.gob.ar/transporte/vialidad-nacional/estado-de-rutas"

// Misma lógica que el script Python: busca la tabla y recorre las páginas.
private const val JS = """
(async()=>{
 const n=t=>(t||'').normalize('NFKD').replace(/[\u0300-\u036f]/g,'').replace(/\s+/g,' ').trim().toLowerCase();
 const sleep=ms=>new Promise(r=>setTimeout(r,ms));
 const cols=['tramo','estado','calzada','km','observaciones','actualizado'];
 const find=()=>{for(const t of document.querySelectorAll('table')){
   let h=[...t.querySelectorAll('thead th')]; if(!h.length)h=[...t.querySelectorAll('tr th')];
   h=h.map(x=>n(x.textContent));
   if(['provincia','ruta',...cols].every(c=>h.includes(c)) && t.querySelectorAll('tbody td').length>5) return {t,h};}};
 for(let i=0;i<80 && !find();i++) await sleep(500);
 const out=[], seen=new Set();
 for(let p=0;p<300;p++){
  const f=find(); if(!f)break;
  const rows=[...f.t.querySelectorAll('tbody tr')];
  const sig=rows.slice(0,3).map(r=>r.textContent).join('|');
  if(seen.has(sig))break; seen.add(sig);
  for(const r of rows){
   const c=[...r.querySelectorAll('td')].map(x=>x.textContent.trim()), g=k=>c[f.h.indexOf(k)]||'';
   if(n(g('provincia'))==='rio negro' && g('ruta').replace(/\D/g,'')==='23') out.push(cols.map(g));
  }
  const next=[...document.querySelectorAll("a[rel=next],a[aria-label*=Next],a[aria-label*=Siguiente],li.next a,a.paginate_button.next,button[aria-label*=Siguiente],a,button")]
   .find(e=>(e.matches("[rel=next],[aria-label*=Next],[aria-label*=Siguiente],li.next a,.next")||['siguiente','next','›','»'].includes(n(e.textContent)))
     && !/disabled/.test(e.className+' '+e.parentElement.className) && e.getAttribute('aria-disabled')!=='true' && e.offsetParent);
  if(!next)break;
  next.click();
  for(let i=0;i<20;i++){await sleep(500); const g=find();
   if(g && [...g.t.querySelectorAll('tbody tr')].slice(0,3).map(r=>r.textContent).join('|')!==sig)break;}
 }
 App.listo(JSON.stringify(out));
})();
"""

@SuppressLint("SetJavaScriptEnabled")
suspend fun leerRuta(ctx: Context): List<Tramo> = withContext(Dispatchers.Main) {
    var web: WebView? = null
    try {
        withTimeout(120_000) {
            suspendCancellableCoroutine { cont ->
                val w = WebView(ctx.applicationContext)
                web = w
                w.settings.javaScriptEnabled = true
                w.settings.domStorageEnabled = true
                w.layout(0, 0, 1920, 1080)
                w.addJavascriptInterface(object {
                    @JavascriptInterface fun listo(json: String) {
                        Handler(Looper.getMainLooper()).post {
                            val a = JSONArray(json)
                            val lista = (0 until a.length()).map { i ->
                                val f = a.getJSONArray(i)
                                Tramo(f.getString(0), f.getString(1), f.getString(2),
                                      f.getString(3), f.getString(4), f.getString(5))
                            }.distinct()
                            if (cont.isActive) cont.resume(lista)
                        }
                    }
                }, "App")
                var iniciado = false
                w.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String) {
                        if (!iniciado) { iniciado = true; view.evaluateJavascript(JS, null) }
                    }
                }
                w.loadUrl(URL)
            }
        }
    } finally { web?.destroy() }
}

/** Guarda la huella de los datos y dice si cambiaron desde la última lectura. */
fun hayCambios(ctx: Context, t: List<Tramo>): Boolean {
    val p = ctx.getSharedPreferences("ruta", Context.MODE_PRIVATE)
    val nuevo = t.toString().hashCode()
    val cambio = p.contains("h") && p.getInt("h", 0) != nuevo
    p.edit().putInt("h", nuevo).apply()
    return cambio
}
