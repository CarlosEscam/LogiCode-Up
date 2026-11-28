import { fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import AiPublicationPanel from './AiPublicationPanel.jsx'

function respond(status, body) {
  return { ok: status < 400, status, headers: new Headers({ 'Content-Type': 'application/problem+json' }), json: async () => body }
}

const VIEW = { threshold: 80, minimum: 80, maximum: 100, updatedAt: null, canChange: true }

beforeEach(() => {
  document.cookie = 'XSRF-TOKEN=t; path=/'
})

afterEach(() => {
  vi.unstubAllGlobals()
})

function change(value) {
  fireEvent.change(screen.getByLabelText('Confianza mínima (%)'), { target: { value } })
  fireEvent.click(screen.getByRole('button', { name: 'Guardar' }))
}

describe('Confianza para publicar sola', () => {
  it('no envía un valor fuera del rango y lo explica junto al campo', async () => {
    const fetchMock = vi.fn(async () => respond(200, VIEW))
    vi.stubGlobal('fetch', fetchMock)
    render(<AiPublicationPanel courseId="c1" />)
    await screen.findByLabelText('Confianza mínima (%)')
    change('75')
    expect(await screen.findByText('Escribe un número entero entre 80 y 100.')).toBeInTheDocument()
    expect(screen.getByLabelText('Confianza mínima (%)')).toHaveAttribute('aria-invalid', 'true')
    expect(fetchMock.mock.calls.some(([, o]) => o?.method === 'PUT')).toBe(false)
  })

  it('guarda el nuevo umbral y lo muestra', async () => {
    let state = VIEW
    vi.stubGlobal('fetch', vi.fn(async (url, options = {}) => {
      if (options.method === 'PUT') state = { ...state, threshold: JSON.parse(options.body).threshold, updatedAt: '2026-11-27T15:00:00Z' }
      return respond(200, state)
    }))
    render(<AiPublicationPanel courseId="c1" />)
    await screen.findByLabelText('Confianza mínima (%)')
    change('90')
    expect(await screen.findByText('Listo: la IA publica sola desde 90 %.')).toBeInTheDocument()
    expect(await screen.findByText('90 %')).toBeInTheDocument()
  })

  it('muestra un mensaje recuperable si el servidor no está disponible', async () => {
    vi.stubGlobal('fetch', vi.fn(async (url, options = {}) =>
      options.method === 'PUT'
        ? respond(503, { status: 503, title: 'Servicio no disponible', detail: 'El servicio no está disponible por ahora. Intenta de nuevo en unos minutos.' })
        : respond(200, VIEW)))
    render(<AiPublicationPanel courseId="c1" />)
    await screen.findByLabelText('Confianza mínima (%)')
    change('90')
    expect(await screen.findByRole('alert')).toHaveTextContent('Intenta de nuevo en unos minutos.')
    expect(screen.getByRole('button', { name: 'Guardar' })).toBeEnabled()
  })

  it('quien solo consulta ve el umbral sin formulario', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => respond(200, { ...VIEW, threshold: 85, canChange: false })))
    render(<AiPublicationPanel courseId="c1" />)
    expect(await screen.findByText('85 %')).toBeInTheDocument()
    expect(screen.queryByRole('button')).not.toBeInTheDocument()
  })
})
