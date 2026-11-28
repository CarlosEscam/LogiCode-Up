import { useState } from 'react'
import { apiPut } from '../../shared/api/httpClient.js'
import { useQuery } from '../../shared/api/usePagedQuery.js'
import { Field, FormStatus } from '../../shared/ui/forms.jsx'
import { useSubmit } from '../../shared/ui/useSubmit.js'
import { formatDateTime } from './labels.js'

// Confianza mínima para que la IA publique sola en el curso (CR-01): el docente puede pedir más que el 80 %.
export default function AiPublicationPanel({ courseId }) {
  const status = useQuery(`/courses/${courseId}/ai-publication`)
  const [fieldError, setFieldError] = useState(null)
  const save = useSubmit(async (event) => {
    const value = Number(new FormData(event.currentTarget).get('threshold'))
    const { minimum, maximum } = status.data
    if (!Number.isInteger(value) || value < minimum || value > maximum) {
      setFieldError(`Escribe un número entero entre ${minimum} y ${maximum}.`)
      return undefined
    }
    setFieldError(null)
    const result = await apiPut(`/courses/${courseId}/ai-publication`, { threshold: value })
    status.reload()
    return result
  })
  const p = status.data
  if (!p) return <FormStatus error={status.error} />
  return (
    <section className="card card--wide" aria-labelledby="publicacion-titulo">
      <h2 id="publicacion-titulo">Confianza para publicar sola</h2>
      <p>
        Fuera de la calibración, la IA publica sola las notas legibles con confianza de <strong>{p.threshold} %</strong> o
        más; las demás llegan a Por revisar.
        {p.updatedAt && ` Último cambio: ${formatDateTime(p.updatedAt)}.`}
      </p>
      {p.canChange && (
        <form onSubmit={save.submit} noValidate>
          <Field
            label="Confianza mínima (%)"
            name="threshold"
            type="number"
            min={p.minimum}
            max={p.maximum}
            step="1"
            defaultValue={p.threshold}
            hint={`Entre ${p.minimum} y ${p.maximum}. Un número más alto manda más notas a Por revisar.`}
            error={fieldError ?? save.fieldErrors.threshold}
          />
          <button type="submit" className="button" disabled={save.pending}>
            Guardar
          </button>
        </form>
      )}
      <FormStatus error={save.error} success={save.result && `Listo: la IA publica sola desde ${save.result.threshold} %.`} />
    </section>
  )
}
