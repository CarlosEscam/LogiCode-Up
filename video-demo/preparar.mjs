// Preparación de la copia de demostración. Uso:
//   node preparar.mjs admin   -> confirma el correo de la cuenta inicial ficticia y le pone contraseña (lee .local/mail-outbox)
//   node preparar.mjs ia      -> con la IA encendida, manda a la IA las fotos de Bruno y David del Taller 3 y espera el resultado
// Variable LOGICODE_URL (por defecto http://localhost:3100).
import { chromium } from 'playwright'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const DIR = path.dirname(fileURLToPath(import.meta.url))
const B = process.env.LOGICODE_URL || 'http://localhost:3100'
const OUTBOX = path.join(DIR, '..', '.local', 'mail-outbox')
export const ADMIN = { cedula: '1000000001', clave: 'Video#2026x' } // cuenta inicial ficticia, solo de esta copia
const sleep = (ms) => new Promise((r) => setTimeout(r, ms))
const ultimoToken = () => fs.readdirSync(OUTBOX).sort().map((f) => fs.readFileSync(path.join(OUTBOX, f), 'utf8')).pop().match(/token=([\w-]+)/)[1]

const browser = await chromium.launch()
const p = await browser.newPage()
const post = (ruta, body) => p.evaluate(async ([ruta, body]) => {
  await fetch('/api/v1/auth/csrf')
  const t = decodeURIComponent(document.cookie.match(/XSRF-TOKEN=([^;]+)/)[1])
  const r = await fetch('/api/v1' + ruta, { method: 'POST', headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': t }, body: JSON.stringify(body) })
  return r.status + ' ' + (await r.text())
}, [ruta, body])

if (process.argv[2] === 'admin') {
  await p.goto(`${B}/verificar-correo?token=${ultimoToken()}`); await sleep(2500)
  console.log('recuperación:', await post('/auth/password-recovery', { email: 'admin@demo.logicode.test' }))
  await sleep(2000)
  console.log('nueva contraseña:', await post('/auth/password-reset', { token: ultimoToken(), newPassword: ADMIN.clave }))
} else if (process.argv[2] === 'ia') {
  await p.goto(`${B}/ingresar`); await p.fill('input[name=cedula]', '1000000101'); await p.fill('input[type=password]', 'Demo#2026'); await p.keyboard.press('Enter'); await sleep(2500)
  await p.goto(`${B}/cursos`); await p.getByRole('link', { name: /Grupo A/ }).click(); await sleep(1500)
  await p.getByRole('tab', { name: 'Actividades' }).click(); await sleep(1000)
  await p.getByRole('link', { name: /Taller 3: mayor de dos números/ }).click(); await sleep(2000)
  const urls = {}
  for (const nombre of ['Bruno Díaz León', 'David Suárez Mora']) {
    urls[nombre] = new URL(await p.locator('tr', { hasText: nombre }).getByRole('link', { name: 'Ver entrega' }).getAttribute('href'), B).href
  }
  for (const [nombre, url] of Object.entries(urls)) {
    await p.goto(url); await sleep(2000)
    const boton = p.getByRole('button', { name: 'Reintentar con IA' })
    if (await boton.count()) { await boton.click(); await sleep(1500); console.log(`${nombre}: enviada a la IA`) } else console.log(`${nombre}: sin botón "Reintentar con IA" (¿ya tiene resultado o la IA está apagada?)`)
  }
  for (const [nombre, url] of Object.entries(urls)) {
    for (let i = 0; i < 120; i++) {
      await p.goto(url); await sleep(1500)
      const texto = await p.locator('main').innerText()
      if (!/La IA está calificando/.test(texto)) { console.log(`${nombre}: listo.\n${texto.split('Resultado de la IA')[1]?.slice(0, 400) ?? texto.slice(0, 300)}\n`); break }
      await sleep(15000)
    }
  }
} else {
  console.log('Uso: node preparar.mjs admin | ia')
}
await browser.close()
