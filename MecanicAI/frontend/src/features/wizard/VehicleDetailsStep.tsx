import { useState, type FormEvent } from 'react'

import { KilometersField } from '../garage/KilometersField.tsx'
import { parseKm } from '../report/health.ts'
import { Wheel } from '../../components/Wheel.tsx'
import { normalizePlate, PLATE_MAX_LENGTH } from '../../lib/vehicle.ts'
import { StepHead } from './parts.tsx'

interface VehicleDetailsStepProps {
  /** "SEAT León de 2016" */
  carName: string
  saving: boolean
  /** `plate`: ya normalizada ("1234BCD"), o null si no se quiere indicar. */
  onSubmit(plate: string | null, currentKm: number): void
  onBack(): void
}

/** Último paso del asistente. */
export function VehicleDetailsStep({ carName, saving, onSubmit, onBack }: VehicleDetailsStepProps) {
  const [value, setValue] = useState('')
  const [reading, setReading] = useState('')
  const km = parseKm(reading)
  const plate = normalizePlate(value)

  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (!saving && km !== null) onSubmit(plate, km)
  }

  return (
    <div className="step">
      <StepHead title="Matrícula y kilómetros actuales" subtitle={carName} onBack={saving ? undefined : onBack} />

      {saving ? (
        <div className="loading-row" aria-busy="true">
          <Wheel size={32} spinning />
          <span className="muted">Guardando en tu garaje…</span>
        </div>
      ) : (
        <form className="manual-form" onSubmit={submit}>
          <label className="field">
            <span className="field__label">Matrícula (opcional)</span>
            <input
              className="plate-input"
              value={value}
              onChange={(e) => setValue(e.target.value.replace(/[^A-Za-z0-9 -]/g, ''))}
              placeholder="1234 BCD"
              maxLength={PLATE_MAX_LENGTH}
              autoCapitalize="characters"
              autoComplete="off"
              autoCorrect="off"
              spellCheck={false}
              enterKeyHint="next"
            />
          </label>
          <p className="muted small">
            Sirve para distinguir tus coches y aparece en el PDF del historial de reparaciones. No se envía a la IA.
          </p>
          <KilometersField value={reading} onChange={setReading} />
          <p className="muted small">El mecánico IA usará estos kilómetros para adaptar sus consejos a tu coche.</p>
          <button type="submit" className="btn btn--primary btn--block" disabled={km === null}>
            Guardar y continuar
          </button>
        </form>
      )}
    </div>
  )
}
