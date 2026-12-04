// Graba el recorrido de LogiCode con Playwright (video sin audio) y anota cuándo empieza cada escena.
// Uso: node grabar.mjs [url] (por defecto http://localhost:3100). Lee audio/duraciones.json si existe.
// Salida: salida/recorrido.webm y salida/marcadores.json (escenas y tramos a recortar).
import { chromium } from 'playwright'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const DIR = path.dirname(fileURLToPath(import.meta.url))
const B = process.argv[2] || 'http://localhost:3100'
const OUT = path.join(DIR, 'salida')
const FOTO = path.join(DIR, '..', 'datos-demo', 'muestras', 'cuaderno-legible.jpg')
const W = 1280, H = 720
const CLAVE = 'Demo#2026' // contraseña de las cuentas ficticias de datos-demo
const sleep = (ms) => new Promise((r) => setTimeout(r, ms))

const textos = Object.fromEntries(JSON.parse(fs.readFileSync(path.join(DIR, 'narracion.json'), 'utf8')).map((s) => [s.id, s.texto]))
let duraciones = {}
try { duraciones = JSON.parse(fs.readFileSync(path.join(DIR, 'audio', 'duraciones.json'), 'utf8')) } catch { console.log('Sin audio/duraciones.json: duración estimada por palabras.') }
const dur = (id) => duraciones[id] ?? textos[id].split(/\s+/).length / 2.6

const INIT = () => {
  const css = `
  #__cur{position:fixed;width:22px;height:22px;margin:-11px 0 0 -11px;border-radius:50%;background:rgba(176,30,40,.35);border:2px solid #b01e28;
    z-index:2147483647;pointer-events:none;transition:transform .12s;left:-50px;top:-50px}
  #__cur.down{transform:scale(.7);background:rgba(176,30,40,.7)}
  #__card{position:fixed;inset:0;z-index:2147483645;display:flex;flex-direction:column;align-items:center;justify-content:center;
    background:linear-gradient(135deg,#9e1b24,#c8323b);color:#fff;text-align:center;font-family:'Fraunces',Georgia,serif;transition:opacity .5s}
  #__card h1{color:#fff!important;font-size:64px;margin:0 0 14px;font-weight:600}
  #__card p{color:#fff!important;font:400 26px/1.45 'DM Sans',system-ui,sans-serif;margin:4px 0;max-width:980px}
  #__card small{color:#fff!important;font:500 17px 'DM Sans',system-ui,sans-serif;margin-top:28px;letter-spacing:2px;text-transform:uppercase}`
  const mount = () => {
    if (document.getElementById('__cur')) return
    const st = document.createElement('style'); st.textContent = css; document.head.appendChild(st)
    const cur = document.createElement('div'); cur.id = '__cur'; document.body.appendChild(cur)
    const pos = sessionStorage.getItem('__pos'); if (pos) { const [x, y] = pos.split(','); cur.style.left = x + 'px'; cur.style.top = y + 'px' }
    addEventListener('mousemove', (e) => { cur.style.left = e.clientX + 'px'; cur.style.top = e.clientY + 'px'; sessionStorage.setItem('__pos', e.clientX + ',' + e.clientY) }, true)
    addEventListener('mousedown', () => cur.classList.add('down'), true)
    addEventListener('mouseup', () => cur.classList.remove('down'), true)
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', mount); else mount()
}

fs.mkdirSync(OUT, { recursive: true })
// channel 'chromium' = Chromium completo sin ventana: muestra la vista previa de PDF (el modo headless básico la deja en blanco).
// NAVEGADOR=msedge usa el Edge de Windows (sirve donde el Chromium de Playwright no arranca).
const browser = await chromium.launch({ channel: process.env.NAVEGADOR || 'chromium' })
const ctx = await browser.newContext({ viewport: { width: W, height: H }, bypassCSP: true, recordVideo: { dir: OUT, size: { width: W, height: H } }, locale: 'es-CO', timezoneId: 'America/Bogota' })
await ctx.addInitScript(INIT)
const p = await ctx.newPage()
const t0 = Date.now()
const marcas = { escenas: [], recortes: [], fallas: [] }
p.on('dialog', (d) => d.accept())

const ahora = () => (Date.now() - t0) / 1000
const moveTo = async (x, y) => { await p.mouse.move(x, y, { steps: 18 }); await sleep(150) }
const click = async (loc, wait = 1500) => {
  loc = typeof loc === 'string' ? p.locator(loc).first() : loc.first()
  await loc.scrollIntoViewIfNeeded({ timeout: 8000 }); await sleep(250)
  const b = await loc.boundingBox()
  await moveTo(b.x + b.width / 2, b.y + b.height / 2)
  await p.mouse.down(); await sleep(90); await p.mouse.up()
  await sleep(wait)
}
const type = async (loc, text, delay = 85) => { await click(loc, 300); await p.keyboard.type(text, { delay }); await sleep(300) }
const scroll = async (dy, ms = 1600) => { const n = 30; for (let i = 0; i < n; i++) { await p.mouse.wheel(0, dy / n); await sleep(ms / n) } await sleep(300) }
const go = async (url, wait = 1500) => { await p.goto(B + url); await p.waitForLoadState('networkidle', { timeout: 15000 }).catch(() => {}); await sleep(wait) }
const nav = (name) => click(p.locator('nav').getByRole('link', { name, exact: true }), 2000)
const tab = (name) => click(p.getByRole('tab', { name }), 1500)
const card = async (title, lines, small) => {
  await p.evaluate(([title, lines, small]) => {
    document.getElementById('__card')?.remove()
    const c = document.createElement('div'); c.id = '__card'
    c.innerHTML = `<h1></h1>${lines.map(() => '<p></p>').join('')}${small ? '<small></small>' : ''}`
    c.querySelector('h1').textContent = title; c.querySelectorAll('p').forEach((el, i) => (el.textContent = lines[i]))
    if (small) c.querySelector('small').textContent = small
    document.body.appendChild(c)
  }, [title, lines, small])
}
const uncard = async () => { await p.evaluate(() => { const c = document.getElementById('__card'); if (c) { c.style.opacity = 0; setTimeout(() => c.remove(), 600) } }); await sleep(700) }

// Una escena: la narración (por su duración) y las acciones corren a la vez; la escena dura lo que dure lo más largo.
async function escena(id, acciones = async () => {}) {
  marcas.escenas.push({ id, t: ahora() })
  console.log(`[${ahora().toFixed(1)} s] ${id}`)
  await Promise.all([
    acciones().catch((e) => { marcas.fallas.push({ id, error: String(e.message).split('\n')[0] }); console.log(`  ! ${id}: ${e.message.split('\n')[0]}`) }),
    sleep(dur(id) * 1000),
  ])
  await sleep(500)
}
async function login(cedula) {
  await go('/ingresar', 600)
  await type(p.locator('input[name=cedula]'), cedula)
  await type(p.locator('input[type=password]'), CLAVE, 60)
  await click(p.getByRole('button', { name: 'Ingresar' }), 2000)
}
const logout = () => click(p.getByRole('button', { name: 'Cerrar sesión' }), 1200).catch(() => {})
const curso = () => click(p.getByRole('link', { name: /Pensamiento Computacional · Grupo A/ }), 2000)
let urlAna = null
const actividad = async (re) => { await tab('Actividades'); await click(p.getByRole('link', { name: re }), 2000) }

// ---------- Portada ----------
await go('/', 300)
await card('LogiCode', ['Plataforma de pensamiento computacional', 'Contenidos, práctica, entregas, notas y foro'], 'Universidad de Pamplona')
await sleep(1500)
await escena('intro')
await card('Vista pública', ['Sin iniciar sesión'])
await escena('pub-card')
await uncard()

// ---------- Vista pública ----------
await escena('pub-home', async () => { await moveTo(700, 400); await sleep(1500); await scroll(650, 2500); await sleep(1500); await scroll(650, 2500) })
await escena('pub-registro', async () => { await go('/', 300); await click(p.getByRole('link', { name: 'Registrarme como estudiante' }).first(), 1500); await moveTo(640, 420) })
await escena('pub-biblioteca', async () => { await nav('Biblioteca'); await sleep(1500); await click(p.getByRole('link', { name: 'Ver' }), 2500); await moveTo(1240, 300); await p.keyboard.press('End').catch(() => {}); await sleep(3000) })
await escena('pub-juegos', async () => { await nav('Juegos'); await scroll(450, 2000); await sleep(1500); await scroll(-450, 1000) })
await escena('pub-bloques', async () => {
  await click(p.getByRole('link', { name: 'Jugar' }), 2000)
  for (let i = 0; i < 4; i++) await click(p.locator('.block-button--avanzar'), 450)
  await click(p.getByRole('button', { name: 'Ejecutar', exact: true }), 3500)
  await scroll(250, 800)
})
await escena('pub-imprimira', async () => { await go('/juegos?juego=salida&nivel=salida-1', 1000); await scroll(420, 1500); await sleep(2500); await go('/juegos?juego=error&nivel=error-1', 1000); await scroll(420, 1500) })
await escena('pub-foro', async () => { await nav('Foro'); await sleep(1200); await click(p.getByRole('link', { name: /Por qué mi ciclo Mientras/ }), 2500); await scroll(400, 1500) })

// ---------- Estudiante ----------
await card('Vista del estudiante', ['Ana Sofía Torres · Grupo A (cuenta de demostración)'])
await escena('est-card')
await uncard()
await escena('est-login', () => login('1000000201'))
await escena('est-curso', async () => { await curso(); await scroll(500, 2000); await sleep(1200); await scroll(-500, 800) })
await escena('est-actividades', async () => { await tab('Actividades'); await sleep(1000); await scroll(350, 1500); await sleep(800); await scroll(-350, 800) })
await escena('est-foto', async () => {
  await click(p.getByRole('link', { name: /Taller 3: mayor de dos números/ }), 2000)
  await p.locator('input[type=file]').first().scrollIntoViewIfNeeded(); await sleep(600)
  await p.locator('input[type=file]').first().setInputFiles(FOTO); await sleep(1200)
  await click(p.getByRole('button', { name: 'Enviar entrega' }), 3000)
  urlAna = await p.getByRole('link', { name: /Intento 2/ }).first().getAttribute('href')
})
await escena('est-foto-ia', async () => { await scroll(-300, 1000); await sleep(1500); await scroll(500, 1500) })
await escena('est-pseint', async () => {
  await click(p.getByRole('link', { name: 'Volver a las actividades del curso' }), 1500); await click(p.getByRole('link', { name: /Taller 4: suma de 1 a n/ }), 1800)
  await scroll(450, 1200)
  const codigo = 'Algoritmo Suma\nDefinir n, i, s Como Entero\nLeer n\ns <- 0\nPara i <- 1 Hasta n Hacer\ns <- s + i\nFinPara\nEscribir s\nFinAlgoritmo'
  await type(p.locator('main textarea').first(), codigo, 12)
  await type(p.locator('main textarea').nth(1), '5', 120)
  await click(p.getByRole('button', { name: 'Ejecutar', exact: true }), 2500)
})
await escena('est-pseint-envio', async () => { await click(p.getByRole('button', { name: 'Enviar entrega' }), 3000); await scroll(-250, 1000) })
await escena('est-quiz', async () => { await go('/cursos', 500); await curso(); await actividad(/Repaso: tipos de datos/); await scroll(350, 1500) })
await escena('est-reto', async () => { await go('/cursos', 500); await curso(); await actividad(/Reto 1: la escalera del robot/); await scroll(450, 1800) })
await escena('est-notas', async () => { await go('/cursos', 500); await curso(); await tab('Mis notas'); await sleep(1500); await scroll(450, 2000) })
await escena('est-nota-detalle', async () => { await scroll(-450, 600); await click(p.getByRole('link', { name: '4,2' }), 2500); await scroll(450, 2000) })
await escena('est-emulador', async () => {
  await nav('Emulador')
  await click(p.getByRole('button', { name: /Ejecutar/ }), 1500)
  await p.keyboard.type('Ana', { delay: 160 }); await sleep(300); await p.keyboard.press('Enter'); await sleep(1500)
})
await escena('est-emu-otros', async () => {
  await click(p.getByRole('tab', { name: 'DFD' }), 2500)
  await click(p.getByRole('tab', { name: 'Scratch' }), 2500)
  await click(p.getByRole('tab', { name: 'Arduino' }), 1500)
  await p.locator('main select').first().selectOption({ label: 'Parpadeo del LED' }).catch(() => {}); await sleep(800)
  await click(p.getByRole('button', { name: '✓ Verificar' }), 1500)
  await click(p.getByRole('button', { name: '→ Ejecutar' }), 4000)
})
await escena('est-cuenta', async () => { await click(p.locator('.topbar__who'), 2000); await scroll(400, 1500) })
await logout()

// ---------- Docente ----------
await card('Vista del docente', ['Laura Méndez Ríos · docente del Grupo A (cuenta de demostración)'])
await escena('doc-card')
await uncard()
await escena('doc-login', () => login('1000000101'))
await escena('doc-temas', async () => { await curso(); await scroll(450, 1800); await click(p.getByText('Agregar material a este tema').first(), 1500); await scroll(250, 1000) })
await escena('doc-crear', async () => { await go('/cursos', 400); await curso(); await tab('Actividades'); await scroll(1800, 3000); await sleep(1000); await scroll(500, 1500) })
await escena('doc-rubrica', async () => { await scroll(-2600, 1200); await click(p.getByRole('link', { name: /Taller 4: suma de 1 a n/ }), 2000); await scroll(500, 1800); await sleep(1000); await scroll(400, 1500) })
await escena('doc-control', async () => { await go('/cursos', 400); await curso(); await tab('Control'); await sleep(1500); await scroll(400, 1500) })

// La foto de Ana: si la IA aún no termina, se espera aquí y ese tramo se recorta en el montaje.
if (urlAna) await go(urlAna, 1500)
else { await go('/cursos', 400); await curso(); await actividad(/Taller 3: mayor de dos números/).catch(() => {}); await scroll(900, 1500)
  await click(p.locator('tr', { hasText: 'Ana Sofía Torres' }).getByRole('link', { name: 'Ver entrega' }), 2000).catch((e) => marcas.fallas.push({ id: 'abrir-ana', error: e.message })) }
const inicioEspera = ahora()
for (let i = 0; i < Number(process.env.ESPERA_IA_MIN ?? 30) * 4; i++) { // por defecto hasta 30 minutos
  const texto = await p.locator('main').innerText().catch(() => '')
  if (!/La IA está calificando|en cola/i.test(texto) && /Resultado de la IA/.test(texto)) break
  await sleep(15000); await p.reload(); await sleep(1500)
}
if (ahora() - inicioEspera > 6) marcas.recortes.push([inicioEspera + 1, ahora() - 1])
const auto = /Calificada automáticamente por la IA/.test(await p.locator('main').innerText().catch(() => ''))
marcas.iaAnaPublicadaSola = auto
await escena('doc-ia-ana', async () => { await sleep(500); await scroll(350, 1500) })
await escena(auto ? 'doc-ia-auto' : 'doc-ia-docente', async () => {
  await click(p.getByRole('heading', { name: 'Resultado de la IA' }), 1500).catch(() => {})
  await scroll(450, 2500); await sleep(1500); await scroll(450, 2500)
})
await escena('doc-ia-borrosa', async () => {
  await click(p.getByRole('link', { name: /Taller 3: mayor de dos números/ }), 1500); await scroll(900, 1000)
  await click(p.locator('tr', { hasText: 'David Suárez Mora' }).getByRole('link', { name: 'Ver entrega' }), 1800)
  await scroll(500, 1500); await sleep(800); await scroll(500, 1500)
})
await escena('doc-revisar', async () => { await go('/cursos', 400); await curso(); await tab('Por revisar'); await sleep(1500); await moveTo(240, 420) })
await escena('doc-planilla', async () => { await tab('Planilla'); await sleep(1500); await scroll(350, 1500) })
await escena('doc-banco', async () => { await scroll(-350, 600); await tab('Banco de preguntas') })
await escena('doc-estudiantes', async () => { await tab('Estudiantes'); await sleep(1000); await scroll(300, 1200) })
await logout()

// ---------- Administración ----------
await card('Vista de administración', ['Diana Rojas Castro · administradora (cuenta de demostración)'])
await escena('adm-card')
await uncard()
await escena('adm-panel', async () => { await login('1000000103'); await scroll(500, 2000); await sleep(1500); await scroll(500, 2000); await scroll(-1000, 800) })
await escena('adm-usuarios', async () => {
  await click(p.locator('main').getByRole('link', { name: 'Usuarios y docentes' }), 2000)
  await go('/admin/usuarios?rol=TEACHER&estado=PENDING_APPROVAL', 1500)
  await click(p.getByRole('button', { name: 'Aprobar' }), 2500)
})
await escena('adm-habilitar', async () => { await go('/admin', 500); await click(p.locator('main').getByRole('link', { name: 'Habilitar estudiantes' }), 2000) })
await escena('adm-auditoria', async () => { await go('/admin', 500); await click(p.locator('main').getByRole('link', { name: 'Auditoría' }), 2000) })
await logout()

// ---------- Cierre ----------
await card('LogiCode', ['React · Spring Boot · PostgreSQL · Docker', 'IA local con Ollama y Qwen2.5-VL'], 'Universidad de Pamplona · Pensamiento computacional')
await escena('cierre')
await sleep(1500)
marcas.fin = ahora()

const video = p.video()
await ctx.close()
fs.renameSync(await video.path(), path.join(OUT, 'recorrido.webm'))
fs.writeFileSync(path.join(OUT, 'marcadores.json'), JSON.stringify(marcas, null, 2))
await browser.close()
console.log(`Listo: ${marcas.fin.toFixed(0)} s grabados, ${marcas.recortes.length} tramo(s) de espera a recortar, ${marcas.fallas.length} falla(s).`)
if (marcas.fallas.length) console.log(marcas.fallas)
